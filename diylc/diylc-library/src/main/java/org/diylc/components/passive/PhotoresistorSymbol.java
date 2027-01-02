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

import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

import org.diylc.common.LabelPosition;
import org.diylc.common.ObjectCache;
import org.diylc.components.AbstractSchematicLeadedSymbol;
import org.diylc.components.passive.ResistorSymbol.DrawStyle;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.CreationMethod;
import org.diylc.core.IDIYComponent;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;

@AiNote("'Value' is free text, the part number such as GL5528 or the resistance. The part has no "
    + "polarity; netlists name the ends 1 and 2, for the first and second control point")
@ComponentDescriptor(name = "Photoresistor (LDR)", author = "Branislav Stojkovic",
    category = "Schematic Symbols", creationMethod = CreationMethod.POINT_BY_POINT,
    instanceNamePrefix = "LDR", description = "Light dependent resistor schematic symbol",
    zOrder = IDIYComponent.COMPONENT, keywordPolicy = KeywordPolicy.SHOW_TAG,
    keywordTag = "Schematic", transformer = SimpleComponentTransformer.class)
public class PhotoresistorSymbol extends AbstractSchematicLeadedSymbol<String> {

  private static final long serialVersionUID = 1L;

  public static Size DEFAULT_LENGTH = new Size(0.3, SizeUnit.in);
  public static Size DEFAULT_WIDTH = new Size(0.08, SizeUnit.in);

  private static final int LABEL_MARGIN = 5;

  private String value = "";
  private DrawStyle drawStandard = DrawStyle.ANSI;

  @EditableProperty
  public String getValue() {
    return value;
  }

  public void setValue(String value) {
    this.value = value;
  }

  @EditableProperty(name = "Draw Standard")
  public DrawStyle getDrawStandard() {
    if (drawStandard == null) {
      drawStandard = DrawStyle.ANSI;
    }
    return drawStandard;
  }

  public void setDrawStandard(DrawStyle drawStandard) {
    this.drawStandard = drawStandard;
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.rotate(-Math.PI / 4, width / 2, height / 2);
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.setColor(LEAD_COLOR);
    int bodyLength = 16 * width / 32;
    int bodyWidth = 5 * width / 32;
    int leadLength = (width - bodyLength) / 2;
    g2d.drawLine(0, height / 2, leadLength, height / 2);
    g2d.drawLine(width - leadLength, height / 2, width, height / 2);
    g2d.setColor(COLOR);
    g2d.translate(leadLength, (height - bodyWidth) / 2d);
    g2d.draw(createSymbol(bodyLength, bodyWidth, DrawStyle.ANSI));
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
    return createSymbol(getLength().convertToPixels(), getWidth().convertToPixels(),
        getDrawStandard());
  }

  // the circle and the arrows reach outside of the resistor, which alone is centered between the
  // ends and meets the leads
  @Override
  protected boolean useShapeRectAsPosition() {
    return false;
  }

  @Override
  protected int calculatePinSpacing(Rectangle shapeRect) {
    return (int) getLength().convertToPixels();
  }

  @Override
  protected int calculateLabelYOffset(Rectangle2D shapeRect, Rectangle2D textRect,
      FontMetrics fontMetrics) {
    double top = shapeRect.getY();
    double bottom = shapeRect.getMaxY();
    if (isLabelFlipped()) {
      // the label is turned around to stay readable, so the arrows are on its other side
      double width = getWidth().convertToPixels();
      top = width - shapeRect.getMaxY();
      bottom = width - shapeRect.getY();
    }
    if (getLabelPosition() == LabelPosition.ABOVE) {
      return (int) top - LABEL_MARGIN;
    }
    return (int) (bottom + textRect.getHeight());
  }

  private boolean isLabelFlipped() {
    double dx = getControlPoint(1).getX() - getControlPoint(0).getX();
    double dy = getControlPoint(1).getY() - getControlPoint(0).getY();
    double theta = Math.atan2(dy, dx);
    return theta >= Math.PI / 2 || (theta < -Math.PI / 2 && theta > -Math.PI);
  }

  private static Shape createSymbol(double length, double width, DrawStyle drawStandard) {
    Path2D symbol = new Path2D.Double();
    double arrowTipY;
    if (drawStandard == DrawStyle.ANSI) {
      symbol.moveTo(0, width / 2);
      for (int i = 0; i < 8; i++) {
        symbol.lineTo((2 * i + 1) * length / 16, i % 2 == 0 ? width : 0);
      }
      symbol.lineTo(length, width / 2);
      double radius = length * 0.6;
      symbol.append(new Ellipse2D.Double(length / 2 - radius, width / 2 - radius, 2 * radius,
          2 * radius), false);
      arrowTipY = width / 2 + radius * 1.05 + 1;
    } else {
      symbol.append(new Rectangle2D.Double(0, 0, length, width), false);
      arrowTipY = width + length * 0.1;
    }
    double arrowLength = length * 0.3;
    appendArrow(symbol, length * 0.45, arrowTipY, arrowLength);
    appendArrow(symbol, length * 0.7, arrowTipY, arrowLength);
    return symbol;
  }

  /**
   * Adds an arrow for the incoming light, which points up and to the left.
   */
  private static void appendArrow(Path2D symbol, double tipX, double tipY, double size) {
    double headSize = size * 0.45;
    symbol.moveTo(tipX + size, tipY + size);
    symbol.lineTo(tipX, tipY);
    symbol.moveTo(tipX + headSize, tipY);
    symbol.lineTo(tipX, tipY);
    symbol.lineTo(tipX, tipY + headSize);
  }
}
