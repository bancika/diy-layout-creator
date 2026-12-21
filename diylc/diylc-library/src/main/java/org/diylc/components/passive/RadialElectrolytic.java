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
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.diylc.common.ObjectCache;
import org.diylc.components.passive.CapacitorDatasheetService.CapacitorDatasheet;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.CreationMethod;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.IDatasheetSupport;
import org.diylc.core.Theme;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.PositiveMeasureValidator;
import org.diylc.core.measures.Capacitance;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;

@AiNote("'Diameter' is the can as seen from above; 'Height' is drawn only when 'Folded' lays the can on its side")
@AiNote("With 'Polarized' on, the default, the first control point is the '+' lead and the second"
    + " the '-' lead, named '+' and '-' in the netlist, and the stripe on the can is on the '-'"
    + " side. With 'Polarized' off the leads are named '1' and '2'")
@ComponentDescriptor(name = "Electrolytic Capacitor (Radial)", author = "Branislav Stojkovic", category = "Passive",
    creationMethod = CreationMethod.POINT_BY_POINT, instanceNamePrefix = "C",
    description = "Vertically mounted electrolytic capacitor, polarized or bipolar", zOrder = IDIYComponent.COMPONENT,
    transformer = SimpleComponentTransformer.class, enableDatasheet = true, datasheetCreationStepCount = 3)
public class RadialElectrolytic extends AbstractRadialComponent<Capacitance> implements IDatasheetSupport {

  private static final long serialVersionUID = 1L;

  public static Size DEFAULT_SIZE = new Size(1d / 4, SizeUnit.in);
  public static Color BODY_COLOR = Color.decode("#6B6DCE");
  public static Color BORDER_COLOR = BODY_COLOR.darker();
  public static Color MARKER_COLOR = Color.decode("#8CACEA");
  public static Color TICK_COLOR = Color.white;
  public static Size HEIGHT = new Size(0.4d, SizeUnit.in);
  public static Size EDGE_RADIUS = new Size(1d, SizeUnit.mm);

  private Capacitance value = null;
  @Deprecated
  private Voltage voltage = Voltage._63V;
  private org.diylc.core.measures.Voltage voltageNew = null;

  private Color markerColor = MARKER_COLOR;
  private Color tickColor = TICK_COLOR;
  private boolean polarized = true;
  private boolean folded = false;
  private Size height = HEIGHT;
  @Deprecated
  private boolean invert = false;

  public RadialElectrolytic() {
    super();
    this.bodyColor = BODY_COLOR;
    this.borderColor = BORDER_COLOR;
    this.labelColor = TICK_COLOR;
  }
  
  public RadialElectrolytic(String[] model) {
    this();
    
    applyModel(model);
  }

  @Override
  public void applyModel(String[] model) {
    CapacitorDatasheet d = CapacitorDatasheetService.parseRadialCapacitorDatasheet(model);

    setType(d.getType());
    if (d.getCapacitance() != null)
      setValue(d.getCapacitance());
    if (d.getVoltage() != null)
      setVoltageNew(d.getVoltage());
    setPolarized(!d.getNonPolarized());
    if (d.getBodyColor() != null)
      setBodyColor(d.getBodyColor());
    if (d.getBorderColor() != null)
      setBorderColor(d.getBorderColor());
    if (d.getLabelColor() != null)
      setLabelColor(d.getLabelColor());
    if (d.getMarkerColor() != null)
      setMarkerColor(d.getMarkerColor());
    if (d.getTickColor() != null)
      setTickColor(d.getTickColor());
    // the datasheet gives the can's height first and its diameter second, and 'Length' is the
    // diameter here
    if (d.getLength() != null) {
      setHeight(d.getLength());
    }
    if (d.getWidth() != null) {
      setLength(d.getWidth());
      setWidth(d.getWidth());
    }
    if (d.getLeadSpacing() != null)
      setPinSpacing(d.getLeadSpacing());
  }

  @EditableProperty(validatorClass = PositiveMeasureValidator.class)
  public Capacitance getValue() {
    return value;
  }

  public void setValue(Capacitance value) {
    this.value = value;
  }

  @Override
  public String getValueForDisplay() {
    return (getValue() == null ? "" : getValue().toString()) + (getVoltageNew() == null ? "" : " " + getVoltageNew().toString());
  }

  @Deprecated
  public Voltage getVoltage() {
    return voltage;
  }

  @Deprecated
  public void setVoltage(Voltage voltage) {
    this.voltage = voltage;
  }

  @EditableProperty(name = "Voltage")
  public org.diylc.core.measures.Voltage getVoltageNew() {
    return voltageNew;
  }

  public void setVoltageNew(org.diylc.core.measures.Voltage voltageNew) {
    this.voltageNew = voltageNew;
  }

  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.setColor(BODY_COLOR);
    int margin = 3;
    Ellipse2D body =
        new Ellipse2D.Double(margin, margin, getClosestOdd(width - 2 * margin), getClosestOdd(width - 2 * margin));
    g2d.fill(body);
    Area marker = new Area(body);
    marker.subtract(new Area(new Rectangle2D.Double(margin, margin, width - 4 * margin, getClosestOdd(width - 2
        * margin))));
    g2d.setColor(MARKER_COLOR);
    g2d.fill(marker);
    g2d.setColor(TICK_COLOR);
    g2d.drawLine(width - 2 * margin, height / 2 - 2, width - 2 * margin, height / 2 + 2);
    g2d.setColor(BORDER_COLOR);
    g2d.draw(body);
    // g2d.setColor(COVER_COLOR.darker());
    // g2d.drawLine(innerMargin + 2, innerMargin + 2, width - innerMargin -
    // 2, width - innerMargin
    // - 2);
    // g2d.drawLine(innerMargin + 2, width - innerMargin - 2, width -
    // innerMargin - 2,
    // innerMargin + 2);
  }

  @Override
  protected void decorateComponentBody(Graphics2D g2d, DrawingContext context) {
    int height = (int) getHeight().convertToPixels();
    if (polarized) {
      int totalDiameter = getClosestOdd(getLength().convertToPixels());
      if (!context.isOutlineMode()) {
        if (folded) {
          Area area = new Area(getBodyShape());
          if (invert) {
            area.subtract(new Area(new Rectangle2D.Double(totalDiameter * 0.2, -height, totalDiameter, height * 2)));
          } else {
            area.subtract(new Area(new Rectangle2D.Double(0, -height, totalDiameter * 0.8, height * 2)));
          }
          g2d.setColor(markerColor);
          g2d.fill(area);
        } else {
          Area area = new Area(getBodyShape());
          if (invert) {
            area.subtract(new Area(new Rectangle2D.Double(totalDiameter * 0.2, 0, totalDiameter, totalDiameter)));
          } else {
            area.subtract(new Area(new Rectangle2D.Double(0, 0, totalDiameter * 0.8, totalDiameter)));
          }
          g2d.setColor(markerColor);
          g2d.fill(area);
        }
      }
      Color finalTickColor;
      if (context.isOutlineMode()) {
        Theme theme = context.getTheme();
        finalTickColor = theme.getOutlineColor();
      } else {
        finalTickColor = tickColor;
      }
      g2d.setColor(finalTickColor);      
      if (folded) {
        int tickLength = height / 7;
        g2d.setStroke(ObjectCache.getInstance().fetchZoomableStroke(tickLength / 6));
        for (int i = 0; i < 3; i++) {
          g2d.drawLine((int) (totalDiameter * (invert ? 0.08 : 0.92)), -height / 2 + tickLength + i * tickLength * 2,
              (int) (totalDiameter * (invert ? 0.08 : 0.92)), -height / 2 + tickLength + i * tickLength * 2
                  + tickLength);
        }
      } else {
        g2d.setStroke(ObjectCache.getInstance().fetchZoomableStroke(totalDiameter / 25));
        g2d.drawLine((int) (totalDiameter * (invert ? 0.1 : 0.9)), totalDiameter / 2 - (int) (totalDiameter * 0.06),
            (int) (totalDiameter * (invert ? 0.1 : 0.9)), totalDiameter / 2 + (int) (totalDiameter * 0.06));
      }
    }
    // int coverDiameter = getClosestOdd(totalDiameter * 3 / 4);
    // g2d.setColor(coverColor);
    // int position = (totalDiameter - coverDiameter) / 2;
    // g2d.fillOval(position, position, coverDiameter, coverDiameter);
    // g2d.setColor(coverColor.darker());
    // g2d.drawLine(position + coverDiameter / 5, position + coverDiameter /
    // 5, position + 4
    // * coverDiameter / 5, position + 4 * coverDiameter / 5);
    // g2d.drawLine(position + coverDiameter / 5, position + 4 *
    // coverDiameter / 5, position + 4
    // * coverDiameter / 5, position + coverDiameter / 5);
  }

  @Override
  protected Size getDefaultWidth() {
    return null;
  }

  @Override
  public Size getWidth() {
    return super.getWidth();
  }

  @Override
  protected Size getDefaultLength() {
    // We'll reuse width property to set the diameter.
    return DEFAULT_SIZE;
  }

  @EditableProperty(name = "Diameter")
  @Override
  public Size getLength() {
    return super.getLength();
  }

  @EditableProperty(name = "Marker")
  public Color getMarkerColor() {
    return markerColor;
  }

  public void setMarkerColor(Color coverColor) {
    this.markerColor = coverColor;
  }

  @EditableProperty(name = "Tick")
  public Color getTickColor() {
    return tickColor;
  }

  public void setTickColor(Color tickColor) {
    this.tickColor = tickColor;
  }

  @EditableProperty(name = "Polarized")
  public boolean getPolarized() {
    return polarized;
  }

  public void setPolarized(boolean polarized) {
    this.polarized = polarized;
  }

  @EditableProperty
  public boolean getFolded() {
    return folded;
  }

  public void setFolded(boolean folded) {
    this.folded = folded;
  }

  @EditableProperty
  public Size getHeight() {
    if (height == null) {
      height = HEIGHT;
    }
    return height;
  }

  public void setHeight(Size height) {
    this.height = height;
  }

//  @EditableProperty(name = "Invert Polarity")
  public boolean getInvert() {
    return invert;
  }

  public void setInvert(boolean invert) {
    this.invert = invert;
  }

  @Override
  public String getControlPointNodeName(int index) {
    if (getPolarized()) {
      switch (index) {
        case 0:
          return getInvert() ? "-" : "+";
        case 1:
          return getInvert() ? "+" : "-";
      }
    }
    return super.getControlPointNodeName(index);
  }

  @Override
  protected Shape getBodyShape() {
    double height = (int) getHeight().convertToPixels();
    double diameter = (int) getLength().convertToPixels();
    if (folded) {
      return new RoundRectangle2D.Double(0f, -height / 2 - LEAD_THICKNESS.convertToPixels() / 2,
          getClosestOdd(diameter), getClosestOdd(height), EDGE_RADIUS.convertToPixels(), EDGE_RADIUS.convertToPixels());
    }
    return new Ellipse2D.Double(0f, 0f, getClosestOdd(diameter), getClosestOdd(diameter));
  }
}
