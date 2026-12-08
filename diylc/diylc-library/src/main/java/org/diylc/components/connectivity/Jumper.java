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

import org.diylc.common.Display;
import org.diylc.common.LineStyle;
import org.diylc.common.ObjectCache;
import org.diylc.components.AbstractLeadedComponent;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.CreationMethod;
import org.diylc.core.IConnective;
import org.diylc.core.IContinuity;
import org.diylc.core.IDIYComponent;
import org.diylc.core.annotations.AiNote.Scope;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.measures.Size;

@AiNote(value = "Use for a bare-wire link between two holes, typically on perf and strip boards; for insulated or off-board wiring use Hookup Wire, and for copper on a PCB use Copper Trace", scope = Scope.SELECTION)
@AiNote("Only its two ends connect; strips, pads or traces that the body passes over between them "
    + "do not")
@ComponentDescriptor(name = "Jumper", author = "Branislav Stojkovic", category = "Connectivity",
    creationMethod = CreationMethod.POINT_BY_POINT, instanceNamePrefix = "J", description = "Straight bare wire link between two holes",
    zOrder = IDIYComponent.TRACE, bomPolicy = BomPolicy.NEVER_SHOW, autoEdit = false,
    transformer = SimpleComponentTransformer.class)
public class Jumper extends AbstractLeadedComponent<Void> implements IConnective, IContinuity {

  private static final long serialVersionUID = 1L;

  public static Color COLOR = Color.blue;

  @Deprecated
  private Color color;
  protected LineStyle style = LineStyle.SOLID; 

  public Jumper() {
    super();
    this.leadColor = COLOR;
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(3));
    g2d.setColor(COLOR.darker());
    g2d.drawLine(1, height - 2, width - 2, 1);
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.setColor(COLOR);
    g2d.drawLine(1, height - 2, width - 2, 1);
  }

  @Override
  public Color getLeadColorForPainting(ComponentState componentState) {
    return componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
        : getLeadColor();
  }

  @Override
  @EditableProperty(name = "Color")
  public Color getLeadColor() {
    if (color != null) {
      this.leadColor = color;
    }
    return super.getLeadColor();
  }
  
  @EditableProperty(name = "Style")
  public LineStyle getStyle() {
    if (style == null)
      style = LineStyle.SOLID;
    return style;
  }

  public void setStyle(LineStyle style) {
    this.style = style;
  }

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
    // TODO Auto-generated method stub
    return super.getFontSizeOverride();
  }

  @Deprecated
  @Override
  public LabelOrientation getLabelOrientation() {
    // TODO Auto-generated method stub
    return super.getLabelOrientation();
  }

  @Override
  public boolean arePointsConnected(int index1, int index2) {
    return index1 <= 1 && index2 <= 1 && index1 != index2;
  }  
  
  public boolean getMoveLabel() {
    // override to disable edit
    return false;
  }
}
