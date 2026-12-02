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
package org.diylc.presenter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

import org.junit.Test;

public class IconContrastTest {

  // FlatDarkLaf button background
  private static final Color DARK = new Color(0x4e5052);
  private static final Color LIGHT = new Color(0xf2f2f2);

  @Test
  public void testThinStrokeLiftedOnDarkBackground() {
    BufferedImage image = icon(g2d -> {
      g2d.setColor(Color.black);
      g2d.drawLine(4, 16, 28, 16);
    });
    BufferedImage adapted = IconContrast.adapt(image, DARK);
    assertContrastAtLeast(5.5, adapted.getRGB(16, 16), DARK);
    assertEquals(0xff, adapted.getRGB(16, 16) >>> 24);
  }

  @Test
  public void testColoredStrokeKeepsHue() {
    BufferedImage image = icon(g2d -> {
      g2d.setColor(Color.blue);
      g2d.drawLine(4, 16, 28, 16);
    });
    int rgb = IconContrast.adapt(image, DARK).getRGB(16, 16);
    assertTrue((rgb & 0xff) > ((rgb >> 16) & 0xff));
  }

  @Test
  public void testFilledBodyLeftAlone() {
    BufferedImage image = icon(g2d -> {
      g2d.setColor(Color.black);
      g2d.fillRect(6, 6, 20, 20);
    });
    assertSame(image, IconContrast.adapt(image, DARK));
  }

  @Test
  public void testBodyOutlineLeftAlone() {
    BufferedImage image = icon(g2d -> {
      g2d.setColor(Color.white);
      g2d.fillRect(6, 6, 20, 20);
      g2d.setColor(Color.black);
      g2d.drawRect(6, 6, 20, 20);
    });
    assertSame(image, IconContrast.adapt(image, DARK));
  }

  @Test
  public void testLightBackgroundLeftAlone() {
    BufferedImage image = icon(g2d -> {
      g2d.setColor(Color.white);
      g2d.drawLine(4, 16, 28, 16);
    });
    assertSame(image, IconContrast.adapt(image, LIGHT));
  }

  private static BufferedImage icon(Consumer<Graphics2D> painter) {
    BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = image.createGraphics();
    painter.accept(g2d);
    g2d.dispose();
    return image;
  }

  private static void assertContrastAtLeast(double expected, int rgb, Color background) {
    double contrast = IconContrast.contrast(IconContrast.luminance(rgb),
        IconContrast.luminance(background.getRGB()));
    assertTrue("contrast " + contrast, contrast >= expected);
  }
}
