/*

    DIY Layout Creator (DIYLC).
    Copyright (c) 2009-2025 held jointly by the individual authors.

    This file is part of DIYLC.

    DIYLC is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    DIYLC is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with DIYLC.  If not, see <http://www.gnu.org/licenses/>.

*/
package org.diylc.utils;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.ImageIcon;

import com.kitfox.svg.SVGDiagram;
import com.kitfox.svg.SVGException;
import com.kitfox.svg.SVGUniverse;

/**
 * Icon painted from a single-colour SVG, such as a Lucide icon, so it stays sharp at any display
 * scale. It extends {@link ImageIcon} only because look-and-feels derive the disabled appearance
 * of a label, button or menu item from an {@code ImageIcon}'s image and give any other
 * {@code Icon} none; the image is a 1x/2x rendering used for that and for window icons, while
 * {@link #paintIcon} always paints the vector.
 *
 * @author Branislav Stojkovic
 */
public class SvgIcon extends ImageIcon {

  private static final long serialVersionUID = 1L;

  private static final Pattern PATH_DATA = Pattern.compile("\\sd=\"([^\"]*)\"");
  private static final Pattern NUMBER =
      Pattern.compile("[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?");
  private static final String PATH_COMMANDS = "MmLlHhVvCcSsQqTtAaZz";

  private final transient SVGDiagram diagram;
  private final int size;

  /**
   * @param url SVG resource; {@code currentColor} in it is replaced by {@code color}, since
   *        svgSalamander does not support it
   * @param color colour to draw the icon in
   * @param size width and height in pixels
   */
  public SvgIcon(URL url, Color color, int size) throws IOException, SVGException {
    String svg;
    try (InputStream in = url.openStream()) {
      svg = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    svg = svg.replace("currentColor", String.format("#%06x", color.getRGB() & 0xffffff));
    svg = separateArcFlags(svg);
    SVGUniverse universe = new SVGUniverse();
    this.diagram = universe.getDiagram(universe.loadSVG(new StringReader(svg), url.toString()));
    this.size = size;
    setImage(new BaseMultiResolutionImage(render(1), render(2)));
  }

  @Override
  public int getIconWidth() {
    return size;
  }

  @Override
  public int getIconHeight() {
    return size;
  }

  @Override
  public void paintIcon(Component c, Graphics g, int x, int y) {
    Graphics2D g2d = (Graphics2D) g.create();
    try {
      g2d.translate(x, y);
      paint(g2d, size);
    } catch (SVGException e) {
      // the same diagram already rendered once in the constructor
      throw new IllegalStateException(e);
    } finally {
      g2d.dispose();
    }
  }

  private BufferedImage render(int scale) throws SVGException {
    BufferedImage image =
        new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = image.createGraphics();
    try {
      paint(g2d, size * scale);
    } finally {
      g2d.dispose();
    }
    return image;
  }

  /**
   * svgSalamander cannot parse arc flags written without separators ({@code a3 2.5 0 016 0}, which
   * is {@code a3 2.5 0 0 1 6 0}), and minified SVGs such as Lucide's use them, so path data is
   * rewritten with every argument separated.
   */
  static String separateArcFlags(String svg) {
    Matcher path = PATH_DATA.matcher(svg);
    StringBuilder result = new StringBuilder();
    while (path.find()) {
      path.appendReplacement(result,
          Matcher.quoteReplacement(" d=\"" + separatePathArguments(path.group(1)) + "\""));
    }
    path.appendTail(result);
    return result.toString();
  }

  private static String separatePathArguments(String data) {
    StringBuilder result = new StringBuilder();
    Matcher number = NUMBER.matcher(data);
    char command = 0;
    int argument = 0;
    int i = 0;
    while (i < data.length()) {
      char c = data.charAt(i);
      if (PATH_COMMANDS.indexOf(c) >= 0) {
        command = c;
        argument = 0;
        result.append(c);
        i++;
      } else if (c == ',' || Character.isWhitespace(c)) {
        i++;
      } else if ((command == 'a' || command == 'A') && (argument % 7 == 3 || argument % 7 == 4)) {
        // the large-arc and sweep flags are always a single digit
        result.append(' ').append(c);
        argument++;
        i++;
      } else if (number.find(i) && number.start() == i) {
        result.append(' ').append(number.group());
        argument++;
        i = number.end();
      } else {
        // not valid path data; leave the rest for svgSalamander to report
        result.append(data.substring(i));
        break;
      }
    }
    return result.toString().trim();
  }

  private void paint(Graphics2D g2d, int pixels) throws SVGException {
    g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g2d.scale(pixels / diagram.getWidth(), pixels / diagram.getHeight());
    diagram.render(g2d);
  }
}
