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
import java.awt.Stroke;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.diylc.common.ObjectCache;
import org.diylc.common.PCBLayer;
import org.diylc.common.ResistorColorCode;
import org.diylc.components.AbstractLeadedComponent;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.CreationMethod;
import org.diylc.core.DrawingContext;
import org.diylc.core.IBoardSideComponent;
import org.diylc.core.IDIYComponent;
import org.diylc.core.IDatasheetSupport;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.PositiveMeasureValidator;
import org.diylc.core.gerber.IGerberComponentSimple;
import org.diylc.core.measures.Resistance;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;

@AiNote("The two control points are the holes the leads go into and the body is centred between them; 'Length' is the body length, not the hole spacing")
@AiNote("If the control points are closer together than 'Length' (0.5in by default) the part is drawn standing, its body over the first point; to keep it lying on a tighter footprint, reduce 'Length'")
@AiNote("A datasheet model sets the body size, shape and colors of a resistor family at one power rating but never the resistance; set 'Power Rating' together with the model to pick the matching size")
@ComponentDescriptor(name = "Resistor", author = "Branislav Stojkovic", category = "Passive",
    creationMethod = CreationMethod.POINT_BY_POINT, instanceNamePrefix = "R",
    description = "Axial through-hole resistor with color bands",
    zOrder = IDIYComponent.COMPONENT, transformer = SimpleComponentTransformer.class, enableCache = true,
    enableDatasheet = true, datasheetCreationStepCount = 2)
public class Resistor extends AbstractLeadedComponent<Resistance>
    implements IGerberComponentSimple, IDatasheetSupport, IBoardSideComponent {

  private static final long serialVersionUID = 1L;

  public static Size DEFAULT_WIDTH = new Size(1d / 2, SizeUnit.in);
  public static Size DEFAULT_HEIGHT = new Size(1d / 8, SizeUnit.in);
  public static Color BODY_COLOR = Color.decode("#82CFFD");
  public static Color BORDER_COLOR = BODY_COLOR.darker();
  public static int BAND_SPACING = 5;
  public static int FIRST_BAND = -4;

  private Resistance value = null;
  @Deprecated
  private Power power = Power.HALF;
  private org.diylc.core.measures.Power powerNew = null;
  private ResistorColorCode colorCode = ResistorColorCode._5_BAND;
  private ResistorShape shape = ResistorShape.Standard;
  private PCBLayer boardSide;

  public Resistor() {
    super();
    this.bodyColor = BODY_COLOR;
    this.borderColor = BORDER_COLOR;
  }

  public Resistor(String[] model) {
    this();

    applyModel(model);
  }

  // columns: family, power, body length, body width, shape, color code, body color, border color;
  // the resistance is not part of a row because the body size depends only on family and power
  @Override
  public void applyModel(String[] model) {
    setPowerNew(org.diylc.core.measures.Power.parseCapacitance(model[1]));
    setLength(parseDatasheetSize(model[2]));
    setWidth(parseDatasheetSize(model[3]));
    setShape(parseDatasheetEnum(ResistorShape.values(), model[4]));
    setColorCode(parseDatasheetEnum(ResistorColorCode.values(), model[5]));
    setBodyColor(Color.decode(model[6]));
    setBorderColor(Color.decode(model[7]));
  }

  // sizes are in mm unless a unit follows the number, as some families are specified in inches
  private static Size parseDatasheetSize(String value) {
    String[] parts = value.split(" ");
    SizeUnit unit = parts.length > 1 ? SizeUnit.valueOf(parts[1]) : SizeUnit.mm;
    return new Size(Double.parseDouble(parts[0]), unit);
  }

  private static <E extends Enum<E>> E parseDatasheetEnum(E[] values, String name) {
    for (E value : values) {
      if (value.toString().equalsIgnoreCase(name)) {
        return value;
      }
    }
    throw new IllegalArgumentException("Unknown datasheet value: " + name);
  }

  @Override
  protected boolean supportsStandingMode() {
    return true;
  }

  @EditableProperty(validatorClass = PositiveMeasureValidator.class)
  public Resistance getValue() {
    return value;
  }

  public void setValue(Resistance value) {
    this.value = value;
  }

  @Override
  public String getValueForDisplay() {
    return (getValue() == null ? "" : getValue().toString()) + (getPowerNew() == null ? "" : " " + getPowerNew().toString());
  }

  @Deprecated
  public Power getPower() {
    return power;
  }

  @Deprecated
  public void setPower(Power power) {
    this.power = power;
  }

  @EditableProperty(name = "Power Rating")
  public org.diylc.core.measures.Power getPowerNew() {
    return powerNew;
  }

  public void setPowerNew(org.diylc.core.measures.Power powerNew) {
    this.powerNew = powerNew;
  }

  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.rotate(-Math.PI / 4, width / 2, height / 2);
    g2d.setColor(LEAD_COLOR_ICON);
    g2d.drawLine(0, height / 2, width, height / 2);
    g2d.setColor(BODY_COLOR);
    Area a = new Area(new Rectangle2D.Double(6, height / 2 - 3, width - 14, 6));
    a.add(new Area(new Ellipse2D.Double(4, height / 2 - 4, 8, 8)));
    a.add(new Area(new Ellipse2D.Double(width - 12, height / 2 - 4, 8, 8)));
    g2d.fill(a);
    g2d.setColor(Color.red);
    g2d.drawLine(11, height / 2 - 3, 11, height / 2 + 3);
    g2d.setColor(Color.orange);
    g2d.drawLine(14, height / 2 - 3, 14, height / 2 + 3);
    g2d.setColor(Color.black);
    g2d.drawLine(17, height / 2 - 3, 17, height / 2 + 3);
    g2d.setColor(BORDER_COLOR);
    g2d.draw(a);
  }

  @Override
  protected Size getDefaultWidth() {
    return DEFAULT_HEIGHT;
  }

  @Override
  protected Size getDefaultLength() {
    return DEFAULT_WIDTH;
  }

  @EditableProperty(name = "Color code")
  public ResistorColorCode getColorCode() {
    return colorCode;
  }

  public void setColorCode(ResistorColorCode colorCode) {
    this.colorCode = colorCode;
  }

  @EditableProperty
  public ResistorShape getShape() {
    if (shape == null)
      shape = ResistorShape.Standard;
    return shape;
  }

  public void setShape(ResistorShape shape) {
    this.shape = shape;
  }

  @Override
  protected Shape getBodyShape() {
    double length = getLength().convertToPixels();
    double width = getClosestOdd(getWidth().convertToPixels());
    ResistorShape shape = getShape();
    if (shape == ResistorShape.Standard) {      
      Rectangle2D rect = new Rectangle2D.Double(width / 2, width / 10, length - width, width * 8 / 10);
      Area a = new Area(rect);
      a.add(new Area(new Ellipse2D.Double(0, 0, width, width)));
      a.add(new Area(new Ellipse2D.Double(length - width, 0, width, width)));
      return a;
    } else if (shape == ResistorShape.Tubular_Beveled) {
      return new RoundRectangle2D.Double(0f, 0f, length, width, width * 2 / 3, width * 2 / 3);
    }
    return new Rectangle2D.Double(0f, 0f, length, width);
  }

  @Override
  protected void decorateComponentBody(Graphics2D g2d, DrawingContext context) {
    if (colorCode == ResistorColorCode.NONE || context.isOutlineMode() || value == null) {
      return;
    }
    Area body = new Area(getBodyShape());
    Stroke stroke = ObjectCache.getInstance().fetchZoomableStroke(2);
    int width = getClosestOdd(getWidth().convertToPixels());
    int x = getShape() == ResistorShape.Standard ? width + FIRST_BAND : -FIRST_BAND;
    Color[] bands = value.getColorCode(colorCode);
    for (int i = 0; i < bands.length; i++) {
      g2d.setColor(bands[i]);        
      Area line = new Area(stroke.createStrokedShape(new Line2D.Double(x, 0, x, width)));
      line.intersect(body);
      g2d.fill(line);
      x += BAND_SPACING;
    }   
  }

  @Override
  protected int getLabelOffset(int bodyLength, int bodyWidth, int labelLength) {
    if (value == null || getColorCode() == ResistorColorCode.NONE || getLabelOrientation() != AbstractLeadedComponent.LabelOrientation.Directional)
      return 0;
    Color[] bands = value.getColorCode(colorCode);
    
    int bandLenght = FIRST_BAND + BAND_SPACING * (bands.length - 1);
    
    if (getShape() == ResistorShape.Standard) {
      if (labelLength < bodyLength - 2 * bodyWidth - bandLenght)
        return bandLenght;
    } else {
      if (labelLength < bodyLength - bandLenght)
        return bandLenght;
    }
    
    int bandArea = getShape() == ResistorShape.Standard ? bodyWidth + bandLenght : -bandLenght;

    return bandArea / 2;
  }

  @EditableProperty(name = "Reverse (standing)")
  public boolean getFlipStanding() {
    return super.getFlipStanding();
  }

  @EditableProperty(name = "Board Side")
  @Override
  public PCBLayer getBoardSide() {
    return boardSide == null ? PCBLayer._2 : boardSide;
  }

  @Override
  public void setBoardSide(PCBLayer boardSide) {
    this.boardSide = boardSide;
  }

  public enum ResistorShape {
    Tubular, Tubular_Beveled, Standard;
    
    @Override
    public String toString() {     
      return super.toString().replace('_', ' ');
    }
  }
}
