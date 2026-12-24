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
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.Objects;

import org.diylc.components.Abstract3LegSymbol;
import org.diylc.components.semiconductors.SymbolFlipping;
import org.diylc.components.transform.ThreeLegTransformer;
import org.diylc.core.IDIYComponent;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.annotations.PositiveMeasureValidator;
import org.diylc.core.measures.Resistance;

@AiNote("In 'Orientation' DEFAULT point 0 is the wiper, on the left, and points 1 and 2, the ends "
    + "of the track, are 0.2in to the right and 0.2in above and below it. Netlists name them 1 "
    + "(wiper), 2 and 3, unlike a physical pot whose wiper is lug 2")
@AiNote("The track drawn between the two ends does not connect them to each other or to the wiper")
@ComponentDescriptor(name = "Potentiometer", author = "MCbx", category = "Schematic Symbols",
    instanceNamePrefix = "VR", description = "Potentiometer symbol",
    zOrder = IDIYComponent.COMPONENT, transformer = ThreeLegTransformer.class, keywordPolicy = KeywordPolicy.SHOW_TAG, 
    keywordTag = "Schematic")
public class PotentiometerSymbol extends Abstract3LegSymbol<Resistance> {

  private static final long serialVersionUID = 1L;
  private DrawStyle drawStyle = DrawStyle.ANSI;

  // The value used to be free text, often with the taper in it. The text is kept as the label until
  // the value or the taper is edited, so old drawings look the same and text that is not a
  // resistance is not lost.
  private String value;
  private Resistance resistance;
  private Taper taper;

  public PotentiometerSymbol() {
    this.color = Color.blue;
  }

  @EditableProperty(validatorClass = PositiveMeasureValidator.class)
  @Override
  public Resistance getValue() {
    convertLegacyValue();
    return resistance;
  }

  @Override
  public void setValue(Resistance value) {
    if (!Objects.equals(value, getValue())) {
      this.value = null;
    }
    this.resistance = value;
  }

  @EditableProperty
  public Taper getTaper() {
    convertLegacyValue();
    return taper == null ? Taper.LIN : taper;
  }

  public void setTaper(Taper taper) {
    if (taper != getTaper() && resistance != null) {
      this.value = null;
    }
    this.taper = taper;
  }

  /**
   * Sets the value from a file that stores it as text.
   */
  public void setLegacyValue(String value) {
    this.value = value;
    this.resistance = null;
    this.taper = null;
  }

  private void convertLegacyValue() {
    if (resistance != null || value == null) {
      return;
    }
    PotentiometerValue parsed = PotentiometerValue.parse(value);
    if (parsed != null) {
      resistance = parsed.getResistance();
      taper = parsed.getTaper();
    }
  }

  @Override
  public String getValueForDisplay() {
    if (value != null) {
      return value;
    }
    return resistance == null ? "" : resistance + " " + getTaper();
  }

  @EditableProperty(name = "Draw Standard")
  public DrawStyle getDrawStandard() {
    if (drawStyle == null) {
      drawStyle = DrawStyle.ANSI;
    }
    return drawStyle;
  }
  
  public void setDrawStandard(DrawStyle drawStyle) {
    this.drawStyle = drawStyle;
    body = null;
  }

  public Shape[] getBody() {
    Shape[] body = new Shape[3];
    Point2D[] controlPoints = getControlPoints();
    double x = controlPoints[0].getX();
    double y = controlPoints[0].getY();
    int pinSpacing = (int) PIN_SPACING.convertToPixels();
    GeneralPath polyline = new GeneralPath();

    // Draw lead in
    polyline.moveTo(x + pinSpacing * 2, y - pinSpacing * 2);
    polyline.lineTo(x + pinSpacing * 2, y - pinSpacing * 2 + pinSpacing / 2);

    if (getDrawStandard() == DrawStyle.ANSI) {
      // Draw ZigZag and lead out
      polyline.lineTo(x + pinSpacing * 2 - pinSpacing / 4, (y - pinSpacing * 2) + pinSpacing / 2 + pinSpacing / 4);
      polyline.lineTo(x + pinSpacing * 2 + pinSpacing / 4, (y - pinSpacing * 2) + 2 * pinSpacing / 2);
      polyline.lineTo(x + pinSpacing * 2 - pinSpacing / 4, (y - pinSpacing * 2) + 3 * pinSpacing / 2 - pinSpacing / 8);
      polyline.lineTo(x + pinSpacing * 2 + pinSpacing / 4, (y - pinSpacing * 2) + 4 * pinSpacing / 2 - pinSpacing / 4);
      polyline.lineTo(x + pinSpacing * 2 - pinSpacing / 4, (y - pinSpacing * 2) + 5 * pinSpacing / 2 - pinSpacing / 3
          - pinSpacing / 16);
      polyline.lineTo(x + pinSpacing * 2 + pinSpacing / 4, (y - pinSpacing * 2) + 6 * pinSpacing / 2 - pinSpacing / 2
      + pinSpacing / 16);
      polyline.lineTo(x + pinSpacing * 2 - pinSpacing / 4, (y - pinSpacing * 2) + 7 * pinSpacing / 2 - pinSpacing / 2
      - pinSpacing / 16);
      polyline.lineTo(x + pinSpacing * 2 + pinSpacing / 4, (y - pinSpacing * 2) + 7 * pinSpacing / 2 - pinSpacing / 2
      + pinSpacing / 4);
      polyline.lineTo(x + pinSpacing * 2, (y - pinSpacing * 2) + 7 * pinSpacing / 2);
      polyline.lineTo(x + pinSpacing * 2, y + pinSpacing * 2);
    } else {
      // Draw a rect and lead out
      polyline.moveTo(x + pinSpacing * 1.7, y - pinSpacing * 2 + pinSpacing / 2);
      polyline.lineTo(x + pinSpacing * 2.3, y - pinSpacing * 2 + pinSpacing / 2);
      polyline.lineTo(x + pinSpacing * 2.3, y + pinSpacing * 2 - pinSpacing / 2);
      polyline.lineTo(x + pinSpacing * 1.7, y + pinSpacing * 2 - pinSpacing / 2);
      polyline.lineTo(x + pinSpacing * 1.7, y - pinSpacing * 2 + pinSpacing / 2);

      polyline.moveTo(x + pinSpacing * 2, y + pinSpacing * 2 - pinSpacing / 2);
      polyline.lineTo(x + pinSpacing * 2, y + pinSpacing * 2);
    }
    // The control line
    polyline.moveTo(x, y);
    polyline.lineTo(x + pinSpacing * 2 - pinSpacing / 2, y);
    body[1] = polyline;

    polyline = new GeneralPath();
    body[0] = polyline;
    
    // Arrow
    polyline = new GeneralPath();
    polyline.moveTo(x + pinSpacing * 2 - pinSpacing / 3, y);
    polyline.lineTo(x + pinSpacing * 2 - pinSpacing * 2 / 3, y - pinSpacing / 3);
    polyline.lineTo(x + pinSpacing * 2 - pinSpacing * 2 / 3, y + pinSpacing / 3);
    polyline.lineTo(x + pinSpacing * 2 - pinSpacing / 3, y);
    body[2] = polyline;
    return body;
  }

  @Override
  protected double getLabelX(Rectangle2D shapeRect, Rectangle2D textRect, FontMetrics fontMetrics, boolean outlineMode) {
    double x = super.getLabelX(shapeRect, textRect, fontMetrics, outlineMode);
    if (getFlip() == SymbolFlipping.X)
      return x - (int) (PIN_SPACING.convertToPixels() / 2);
    return x + (int) PIN_SPACING.convertToPixels();
  }

  // @Override
  // protected int getLabelX(Rectangle2D shapeRect, Rectangle2D textRect, FontMetrics fontMetrics,
  // boolean outlineMode) {
  // int pinSpacing = (int) PIN_SPACING.convertToPixels();
  // if (controlPoints[0].x < controlPoints[1].x && controlPoints[0].x < controlPoints[2].x)
  // return controlPoints[1].x + pinSpacing / 3;
  // if (controlPoints[0].y < controlPoints[1].y && controlPoints[0].y < controlPoints[2].y)
  // return controlPoints[0].x - (int) (textRect.getWidth() / 2);
  // if (controlPoints[0].x > controlPoints[1].x && controlPoints[0].x > controlPoints[2].x)
  // return controlPoints[1].x - pinSpacing / 2 - (int) textRect.getWidth();
  // if (controlPoints[0].y > controlPoints[1].y && controlPoints[0].y > controlPoints[2].y)
  // return controlPoints[0].x - (int) (textRect.getWidth() / 2);
  // return 2 * ((int) (shapeRect.getWidth() - textRect.getWidth()) / 2 + (int) Math.round(shapeRect.getX()));
  // }
  //
  // @Override
  // protected int getLabelY(Rectangle2D shapeRect, Rectangle2D textRect, FontMetrics fontMetrics,
  // boolean outlineMode) {
  // int pinSpacing = (int) PIN_SPACING.convertToPixels();
  // if (controlPoints[0].x < controlPoints[1].x && controlPoints[0].x < controlPoints[2].x)
  // return controlPoints[0].y;
  // if (controlPoints[0].y < controlPoints[1].y && controlPoints[0].y < controlPoints[2].y)
  // return controlPoints[1].y + pinSpacing * 2 / 3;
  // if (controlPoints[0].x > controlPoints[1].x && controlPoints[0].x > controlPoints[2].x)
  // return controlPoints[0].y;
  // if (controlPoints[0].y > controlPoints[1].y && controlPoints[0].y > controlPoints[2].y)
  // return controlPoints[1].y - pinSpacing * 2 / 3;
  // return 2 * ((int) (shapeRect.getHeight() - textRect.getHeight()) / 2 + fontMetrics.getAscent()
  // + (int) shapeRect
  // .getY());
  // }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.rotate(-Math.PI / 4, width / 2, height / 2);
    g2d.setColor(Color.blue);
    g2d.drawLine(0, height / 2, 4, height / 2);
    g2d.drawLine(width - 4, height / 2, width, height / 2);
    g2d.drawPolyline(new int[] {4, 6, 10, 14, 18, 22, 26, 28}, new int[] {height / 2, height / 2 + 2, height / 2 - 2,
        height / 2 + 2, height / 2 - 2, height / 2 + 2, height / 2 - 2, height / 2}, 8);

    g2d.drawPolyline(new int[] {width / 2, width / 2 - 2}, new int[] {height, height / 2 + 2}, 2);

    g2d.fill(new Polygon(new int[] {width / 2 - 4, width / 2 + 2, width / 2 - 2}, new int[] {height / 2 + 6,
        height / 2 + 6, height / 2 + 2}, 3));
  }

  public enum DrawStyle {
    ANSI, IEC 
  }
}
