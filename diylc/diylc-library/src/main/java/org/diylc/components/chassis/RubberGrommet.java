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
package org.diylc.components.chassis;

import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.diylc.common.ObjectCache;
import org.diylc.components.AbstractTransparentComponent;
import org.diylc.components.HolePainter;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.IDatasheetSupport;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.PositiveNonZeroMeasureValidator;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("The single control point is the centre of the grommet. 'Mounting Hole Diameter' is the "
    + "size of the hole in the panel, 'Outer Diameter' the flange and 'Inner Diameter' the opening "
    + "for the wires")
@AiNote("'Value' is the part number, which a datasheet model sets together with the diameters. For "
    + "a size that no model has, set all three diameters and clear 'Value'")
@AiNote("A grommet is not conductive and has no terminals, so nothing connects to it; run wires "
    + "over its opening. It does not draw the hole it sits in, so add a Chassis Hole of the same "
    + "diameter at the same point when the hole should be in the drill plan")
@ComponentDescriptor(name = "Rubber Grommet", category = "Hardware",
    author = "Branislav Stojkovic",
    description = "Rubber grommet that protects wires passing through a chassis hole",
    instanceNamePrefix = "Grommet", zOrder = IDIYComponent.COMPONENT, autoEdit = false,
    transformer = SimpleComponentTransformer.class, enableDatasheet = true,
    datasheetCreationStepCount = 3, datasheetModelColumn = 2)
public class RubberGrommet extends AbstractTransparentComponent<String>
    implements IDatasheetSupport {

  private static final long serialVersionUID = 1L;

  // a new grommet is the common one for a 3/8" hole, as in its datasheet row
  public static String DEFAULT_MODEL = "Lawson 3427";
  public static Size HOLE_DIAMETER = new Size(3d / 8, SizeUnit.in);
  public static Size OUTER_DIAMETER = new Size(9d / 16, SizeUnit.in);
  public static Size INNER_DIAMETER = new Size(1d / 4, SizeUnit.in);
  public static Color BODY_COLOR = Color.decode("#555555");
  public static Color BORDER_COLOR = Color.black;

  private static final double MAX_INNER_TO_OUTER = 0.9;

  private String value = DEFAULT_MODEL;
  private Size holeDiameter = HOLE_DIAMETER;
  private Size outerDiameter = OUTER_DIAMETER;
  private Size innerDiameter = INNER_DIAMETER;
  private Color bodyColor = BODY_COLOR;
  private Color borderColor = BORDER_COLOR;
  private Point2D.Double point = new Point2D.Double(0, 0);

  public RubberGrommet() {
    super();
  }

  public RubberGrommet(String[] model) {
    this();

    applyModel(model);
  }

  // columns: group, hole size as it is sold, model, hole diameter, outer diameter, inner diameter
  @Override
  public void applyModel(String[] model) {
    setValue(model[2]);
    setHoleDiameter(Size.parseSize(model[3]));
    setOuterDiameter(Size.parseSize(model[4]));
    setInnerDiameter(Size.parseSize(model[5]));
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    if (checkPointsClipped(g2d.getClip())) {
      return;
    }
    double outer = getOuterDiameter().convertToPixels();
    // an opening as wide as the flange would leave nothing to see or click on
    double inner = Math.min(getInnerDiameter().convertToPixels(), outer * MAX_INNER_TO_OUTER);
    Area body = new Area(getCircle(outer));
    body.subtract(new Area(getCircle(inner)));

    Composite oldComposite = applyAlpha(g2d, componentState);
    g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : getBodyColor());
    g2d.fill(body);
    context.getObserver().stopTracking();
    g2d.setComposite(oldComposite);

    if (componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING) {
      g2d.setColor(SELECTION_COLOR);
    } else {
      g2d.setColor(
          context.isOutlineMode() ? context.getTheme().getOutlineColor() : getBorderColor());
    }
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.draw(body);
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int outerDiameter = getClosestOdd(width * 3 / 4);
    int innerDiameter = getClosestOdd(width * 3 / 8);
    Area body = new Area(new Ellipse2D.Double((width - outerDiameter) / 2,
        (height - outerDiameter) / 2, outerDiameter, outerDiameter));
    body.subtract(new Area(new Ellipse2D.Double((width - innerDiameter) / 2,
        (height - innerDiameter) / 2, innerDiameter, innerDiameter)));
    g2d.setColor(BODY_COLOR);
    g2d.fill(body);
    g2d.setColor(BORDER_COLOR);
    g2d.draw(body);
  }

  private Ellipse2D getCircle(double diameter) {
    return new Ellipse2D.Double(point.getX() - diameter / 2, point.getY() - diameter / 2, diameter,
        diameter);
  }

  @EditableProperty(name = "Mounting Hole Diameter",
      validatorClass = PositiveNonZeroMeasureValidator.class)
  public Size getHoleDiameter() {
    return holeDiameter;
  }

  public void setHoleDiameter(Size holeDiameter) {
    this.holeDiameter = holeDiameter;
  }

  @EditableProperty(name = "Outer Diameter",
      validatorClass = PositiveNonZeroMeasureValidator.class)
  public Size getOuterDiameter() {
    return outerDiameter;
  }

  public void setOuterDiameter(Size outerDiameter) {
    this.outerDiameter = outerDiameter;
  }

  @EditableProperty(name = "Inner Diameter",
      validatorClass = PositiveNonZeroMeasureValidator.class)
  public Size getInnerDiameter() {
    return innerDiameter;
  }

  public void setInnerDiameter(Size innerDiameter) {
    this.innerDiameter = innerDiameter;
  }

  @EditableProperty(name = "Color")
  public Color getBodyColor() {
    return bodyColor;
  }

  public void setBodyColor(Color bodyColor) {
    this.bodyColor = bodyColor;
  }

  @EditableProperty(name = "Border")
  public Color getBorderColor() {
    return borderColor;
  }

  public void setBorderColor(Color borderColor) {
    this.borderColor = borderColor;
  }

  @Override
  public String getValueForDisplay() {
    return getValue().isBlank() ? HolePainter.formatDiameter(getHoleDiameter()) : getValue();
  }

  @Override
  public int getControlPointCount() {
    return 1;
  }

  @Override
  public boolean isControlPointSticky(int index) {
    return true;
  }

  @Override
  public VisibilityPolicy getControlPointVisibilityPolicy(int index) {
    return VisibilityPolicy.NEVER;
  }

  @Override
  public Point2D getControlPoint(int index) {
    return point;
  }

  @Override
  public void setControlPoint(Point2D point, int index) {
    this.point.setLocation(point);
  }

  @Override
  public String getControlPointNodeName(int index) {
    return null;
  }

  @EditableProperty
  @Override
  public String getValue() {
    return value == null ? "" : value;
  }

  @Override
  public void setValue(String value) {
    this.value = value;
  }

  @Override
  protected double getClipMargin() {
    return getOuterDiameter().convertToPixels() / 2 + 1;
  }

  @Override
  public Rectangle2D getCachingBounds() {
    double margin = getClipMargin();
    return new Rectangle2D.Double(point.getX() - margin, point.getY() - margin, margin * 2,
        margin * 2);
  }
}
