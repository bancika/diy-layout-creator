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
package org.diylc.components.connectivity;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;

import org.diylc.common.Display;
import org.diylc.common.LineStyle;
import org.diylc.common.ObjectCache;
import org.diylc.components.AbstractLeadedComponent;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.CreationMethod;
import org.diylc.core.DrawingContext;
import org.diylc.core.IConnective;
import org.diylc.core.IContinuity;
import org.diylc.core.IDIYComponent;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.AiNote.Scope;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;

@AiNote(value = "Straight schematic wire: its two ends always connect like a wire, in netlists and "
    + "in Highlight Connected Areas, whatever its 'Style' and arrows. For wiring on a layout use "
    + "Jumper or Hookup Wire, and for an annotation arrow or a dashed outline use Line, which "
    + "connects nothing", scope = Scope.SELECTION)
@AiNote("End it exactly on a terminal or on the end of another wire; an end that lands partway "
    + "along another wire does not connect to it. Never run it from one terminal of a part to "
    + "another terminal of the same part, as that shorts the part")
@ComponentDescriptor(name = "Straight Line", author = "Branislav Stojkovic", category = "Schematic Symbols",
    creationMethod = CreationMethod.POINT_BY_POINT, instanceNamePrefix = "LN",
    description = "Straight line that connects its two ends, with optional arrows",
    zOrder = IDIYComponent.WIRING, flexibleZOrder = true, bomPolicy = BomPolicy.NEVER_SHOW, autoEdit = false,
    keywordPolicy = KeywordPolicy.SHOW_TAG, keywordTag = "Schematic",
    transformer = SimpleComponentTransformer.class)
public class StraightLine extends AbstractLeadedComponent<Void> implements IConnective, IContinuity {

  private static final long serialVersionUID = 1L;

  public static Color COLOR = Color.black;
  public static Size THICKNESS = new Size(1d, SizeUnit.px);
  public static Size ARROW_SIZE = new Size(5d, SizeUnit.px);

  private Color color = COLOR;
  private LineStyle style = LineStyle.SOLID;
  private Size thickness = THICKNESS;
  private Size arrowSize = ARROW_SIZE;
  private boolean arrowStart = false;
  private boolean arrowEnd = false;

  private transient Polygon arrow;

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.setColor(COLOR);
    g2d.drawLine(1, height - 2, width - 2, 1);
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    float thickness = (float) getThickness().convertToPixels();
    Stroke stroke = null;
    switch (getStyle()) {
      case SOLID:
        stroke = ObjectCache.getInstance().fetchBasicStroke(thickness);
        break;
      case DASHED:
        stroke = ObjectCache.getInstance().fetchStroke(thickness, new float[] {thickness * 2, thickness * 4},
            thickness * 4, BasicStroke.CAP_SQUARE);
        break;
      case DOTTED:
        stroke = ObjectCache.getInstance().fetchStroke(thickness, new float[] {thickness, thickness * 5}, 0,
            BasicStroke.CAP_ROUND);
        break;
    }
    g2d.setStroke(stroke);
    g2d.setColor(componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING
        ? SELECTION_COLOR : getColor());

    Point2D start = getControlPoint(0);
    Point2D end = getControlPoint(1);
    g2d.draw(new Line2D.Double(start, end));

    // two coinciding ends give no direction to point an arrow along
    if (!start.equals(end)) {
      if (getArrowStart()) {
        drawArrow(g2d, start, end);
      }
      if (getArrowEnd()) {
        drawArrow(g2d, end, start);
      }
    }
  }

  /**
   * The arrow head is filled in the line color with its tip on the end point, so the line running
   * underneath it does not have to be trimmed.
   */
  private void drawArrow(Graphics2D g2d, Point2D tip, Point2D towards) {
    AffineTransform oldTx = g2d.getTransform();
    g2d.translate(tip.getX(), tip.getY());
    g2d.rotate(Math.atan2(towards.getY() - tip.getY(), towards.getX() - tip.getX()) + Math.PI / 2);
    g2d.fill(getArrow());
    g2d.setTransform(oldTx);
  }

  public Polygon getArrow() {
    if (arrow == null) {
      arrow = new Polygon();
      int t = (int) getArrowSize().convertToPixels();
      arrow.addPoint(0, 0);
      arrow.addPoint(-t, -t * 2);
      arrow.addPoint(t, -t * 2);
    }
    return arrow;
  }

  @EditableProperty
  public Color getColor() {
    if (color == null) {
      color = COLOR;
    }
    return color;
  }

  public void setColor(Color color) {
    this.color = color;
  }

  @EditableProperty(name = "Style")
  public LineStyle getStyle() {
    if (style == null) {
      style = LineStyle.SOLID;
    }
    return style;
  }

  public void setStyle(LineStyle style) {
    this.style = style;
  }

  @EditableProperty
  public Size getThickness() {
    if (thickness == null) {
      thickness = THICKNESS;
    }
    return thickness;
  }

  public void setThickness(Size thickness) {
    this.thickness = thickness;
  }

  @EditableProperty(name = "Arrow Size")
  public Size getArrowSize() {
    if (arrowSize == null) {
      arrowSize = ARROW_SIZE;
    }
    return arrowSize;
  }

  public void setArrowSize(Size arrowSize) {
    this.arrowSize = arrowSize;
    arrow = null;
  }

  @EditableProperty(name = "Start Arrow")
  public boolean getArrowStart() {
    return arrowStart;
  }

  public void setArrowStart(boolean arrowStart) {
    this.arrowStart = arrowStart;
  }

  @EditableProperty(name = "End Arrow")
  public boolean getArrowEnd() {
    return arrowEnd;
  }

  public void setArrowEnd(boolean arrowEnd) {
    this.arrowEnd = arrowEnd;
  }

  @Override
  public Color getLeadColor() {
    return super.getLeadColor();
  }

  @Override
  public Color getBodyColor() {
    return super.getBodyColor();
  }

  @Override
  public Color getBorderColor() {
    return super.getBorderColor();
  }

  @Override
  public Size getLength() {
    return super.getLength();
  }

  @Override
  public Size getWidth() {
    return super.getWidth();
  }

  @Override
  public Void getValue() {
    return null;
  }

  @Override
  public void setValue(Void value) {}

  @Override
  protected Shape getBodyShape() {
    return null;
  }

  @Override
  protected Size getDefaultWidth() {
    return null;
  }

  @Override
  protected Size getDefaultLength() {
    return null;
  }

  @Override
  public String getControlPointNodeName(int index) {
    return null;
  }

  @Deprecated
  @Override
  public Color getLabelColor() {
    return super.getLabelColor();
  }

  @Deprecated
  @Override
  public String getName() {
    return super.getName();
  }

  @Deprecated
  @Override
  public Display getDisplay() {
    return super.getDisplay();
  }

  @Deprecated
  @Override
  public Integer getFontSizeOverride() {
    return super.getFontSizeOverride();
  }

  @Deprecated
  @Override
  public LabelOrientation getLabelOrientation() {
    return super.getLabelOrientation();
  }

  @Override
  public boolean getMoveLabel() {
    return false;
  }

  @Override
  public boolean arePointsConnected(int index1, int index2) {
    return index1 <= 1 && index2 <= 1 && index1 != index2;
  }
}
