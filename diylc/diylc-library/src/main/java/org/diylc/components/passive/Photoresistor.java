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
package org.diylc.components.passive;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

import org.diylc.common.ObjectCache;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.CreationMethod;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;

@AiNote("'Length' is the diameter of the round face seen from above and 'Width' the distance "
    + "between its two flat sides; the leads are in line with 'Length'")
@AiNote("'Value' is free text, the part number such as GL5528 or the resistance. The part has no "
    + "polarity; netlists name the ends 1 and 2")
@ComponentDescriptor(name = "Photoresistor (LDR)", author = "Branislav Stojkovic",
    category = "Passive", creationMethod = CreationMethod.POINT_BY_POINT,
    instanceNamePrefix = "LDR", description = "Light dependent resistor, also known as a photocell",
    zOrder = IDIYComponent.COMPONENT, transformer = SimpleComponentTransformer.class)
public class Photoresistor extends AbstractRadialComponent<String> {

  private static final long serialVersionUID = 1L;

  // outline of the common 5mm parts, such as the GL55 series
  public static Size DEFAULT_LENGTH = new Size(5.1d, SizeUnit.mm);
  public static Size DEFAULT_WIDTH = new Size(4.3d, SizeUnit.mm);
  public static Size PIN_SPACING = new Size(3d, SizeUnit.mm);
  public static Color BODY_COLOR = Color.decode("#F3E3C3");
  public static Color BORDER_COLOR = BODY_COLOR.darker();
  public static Color TRACK_COLOR = Color.decode("#E08A5B");

  private static final int TRACK_ROWS = 6;

  private String value = "";

  public Photoresistor() {
    super();
    this.bodyColor = BODY_COLOR;
    this.borderColor = BORDER_COLOR;
    this.pinSpacing = PIN_SPACING;
  }

  @EditableProperty
  public String getValue() {
    return value;
  }

  public void setValue(String value) {
    this.value = value;
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.rotate(-Math.PI / 4, width / 2, height / 2);
    g2d.setColor(LEAD_COLOR_ICON);
    g2d.drawLine(0, height / 2, width, height / 2);

    int margin = 4 * width / 32;
    int diameter = width - 2 * margin;
    int flatDistance = 26 * diameter / 32;
    g2d.translate(margin, (height - flatDistance) / 2);
    Shape body = createBody(diameter, flatDistance);
    g2d.setColor(BODY_COLOR);
    g2d.fill(body);
    g2d.setColor(TRACK_COLOR);
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(2f * width / 32));
    g2d.draw(createTrack(diameter, flatDistance, 4));
    g2d.setColor(BORDER_COLOR);
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.draw(body);
  }

  @Override
  protected Size getDefaultWidth() {
    return DEFAULT_WIDTH;
  }

  @Override
  protected Size getDefaultLength() {
    return DEFAULT_LENGTH;
  }

  @Override
  protected Shape getBodyShape() {
    int diameter = getClosestOdd(getLength().convertToPixels());
    int flatDistance = getClosestOdd(getWidth().convertToPixels());
    return createBody(diameter, Math.min(diameter, flatDistance));
  }

  @Override
  protected void decorateComponentBody(Graphics2D g2d, DrawingContext context) {
    if (context.isOutlineMode()) {
      return;
    }
    int diameter = getClosestOdd(getLength().convertToPixels());
    int flatDistance = Math.min(diameter, getClosestOdd(getWidth().convertToPixels()));

    g2d.setColor(TRACK_COLOR);
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(diameter / 18f));
    g2d.draw(createTrack(diameter, flatDistance, TRACK_ROWS));

    double leadSize = getClosestOdd(getLeadThickness());
    double leadOffset = getPinSpacing().convertToPixels() / 2;
    g2d.setColor(getLeadColor());
    for (int side = -1; side <= 1; side += 2) {
      g2d.fill(new Ellipse2D.Double(diameter / 2d + side * leadOffset - leadSize / 2,
          (flatDistance - leadSize) / 2, leadSize, leadSize));
    }
  }

  @Override
  public String getType() {
    // Override to prevent editing.
    return super.getType();
  }

  private static Shape createBody(double diameter, double flatDistance) {
    Area body = new Area(
        new Ellipse2D.Double(0, (flatDistance - diameter) / 2, diameter, diameter));
    body.intersect(new Area(new Rectangle2D.Double(0, 0, diameter, flatDistance)));
    return body;
  }

  /**
   * The light sensitive track snakes between the two leads, from one flat side to the other.
   */
  private static Shape createTrack(double diameter, double flatDistance, int rows) {
    double left = diameter * 0.27;
    double right = diameter - left;
    double rowHeight = flatDistance / rows;
    Path2D track = new Path2D.Double();
    // stay clear of the border
    double inset = rowHeight / 4;
    track.moveTo(left, inset);
    for (int row = 0; row < rows; row++) {
      double y = (row + 0.5) * rowHeight;
      track.lineTo(row % 2 == 0 ? left : right, y);
      track.lineTo(row % 2 == 0 ? right : left, y);
    }
    track.lineTo(rows % 2 == 0 ? left : right, flatDistance - inset);
    return track;
  }
}
