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

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Line2D;

import org.diylc.common.Display;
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
    + "in Highlight Connected Areas. For wiring on a layout use "
    + "Jumper or Hookup Wire, and for an annotation arrow or a dashed outline use Line, which "
    + "connects nothing", scope = Scope.SELECTION)
@AiNote("End it exactly on a terminal or on the end of another wire; an end that lands partway "
    + "along another wire does not connect to it. Never run it from one terminal of a part to "
    + "another terminal of the same part, as that shorts the part")
@ComponentDescriptor(name = "Straight Line", author = "Branislav Stojkovic", category = "Schematic Symbols",
    creationMethod = CreationMethod.POINT_BY_POINT, instanceNamePrefix = "LN",
    description = "Straight line that connects its two ends",
    zOrder = IDIYComponent.WIRING, flexibleZOrder = true, bomPolicy = BomPolicy.NEVER_SHOW, autoEdit = false,
    keywordPolicy = KeywordPolicy.SHOW_TAG, keywordTag = "Schematic",
    transformer = SimpleComponentTransformer.class)
public class StraightLine extends AbstractLeadedComponent<Void> implements IConnective, IContinuity {

  private static final long serialVersionUID = 1L;

  public static Color COLOR = Color.black;
  public static Size THICKNESS = new Size(1d, SizeUnit.px);

  private Color color = COLOR;
  private Size thickness = THICKNESS;

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.setColor(COLOR);
    g2d.drawLine(1, height - 2, width - 2, 1);
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke((float) getThickness().convertToPixels()));
    g2d.setColor(componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING
        ? SELECTION_COLOR : getColor());

    g2d.draw(new Line2D.Double(getControlPoint(0), getControlPoint(1)));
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
