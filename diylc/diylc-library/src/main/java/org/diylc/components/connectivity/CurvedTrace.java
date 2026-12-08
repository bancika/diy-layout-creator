/*
 * 
 * DIY Layout Creator (DIYLC). Copyright (c) 2009-2025 held jointly by the individual authors.
 * 
 * This file is part of DIYLC.
 * 
 * DIYLC is free software: you can redistribute it and/or modify it under the terms of the GNU
 * General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 * 
 * DIYLC is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
 * the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
 * Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License along with DIYLC. If not, see
 * <http://www.gnu.org/licenses/>.
 */
package org.diylc.components.connectivity;

import java.awt.*;
import java.awt.geom.Path2D;
import java.util.EnumSet;
import java.util.Set;

import com.bancika.gerberwriter.GerberFunctions;

import org.diylc.common.LineStyle;
import org.diylc.common.ObjectCache;
import org.diylc.common.PCBLayer;
import org.diylc.common.Percentage;
import org.diylc.components.AbstractCurvedComponent;
import org.diylc.components.AbstractLeadedComponent;
import org.diylc.components.LineEndingStyle;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.CreationMethod;
import org.diylc.core.IConnective;
import org.diylc.core.IDIYComponent;
import org.diylc.core.IDrawingObserver;
import org.diylc.core.ILayeredComponent;
import org.diylc.core.IPCBLayerComponent;
import org.diylc.core.annotations.AiNote.Scope;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.gerber.GerberLayer;
import org.diylc.core.gerber.GerberRenderMode;
import org.diylc.core.gerber.IGerberComponentSimple;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;

@AiNote(value = "Use for a curved copper trace on a PCB layout; for a straight one use Copper Trace", scope = Scope.SELECTION)
@AiNote("The whole length is copper: any terminal or copper on the same layer that it touches or crosses is connected, not just its ends, so traces of different nets must not cross")
@AiNote("Only the first and last control points are the trace ends; the points between them are curve handles the trace does not necessarily pass through")
@AiNote("'Layer' defaults to _1, the Bottom copper; set _2 for the Top layer")
@ComponentDescriptor(name = "Curved Trace", author = "Branislav Stojkovic", category = "Connectivity",
    instanceNamePrefix = "Trace", description = "Curved copper trace",
    zOrder = IDIYComponent.TRACE, bomPolicy = BomPolicy.NEVER_SHOW,
    keywordPolicy = KeywordPolicy.SHOW_TAG, keywordTag = "PCB", transformer = SimpleComponentTransformer.class, 
    enableCache = true, creationMethod = CreationMethod.POINT_BY_POINT)
public class CurvedTrace extends AbstractCurvedComponent<Void>
    implements IConnective, ILayeredComponent, IGerberComponentSimple, IPCBLayerComponent {

  private static final long serialVersionUID = 1L;

  public static Color COLOR = Color.black;
  public static Size SIZE = new Size(1d, SizeUnit.mm);

  protected Size size = SIZE;
  private PCBLayer layer = PCBLayer._1;
  private LineEndingStyle endingStyle = LineEndingStyle.Round;

  @Override
  protected Color getDefaultColor() {
    return COLOR;
  }
  
  @Override
  protected double getClipMargin() {
    return size.convertToPixels() / 2 + 1;
  }

  @Override
  protected void drawCurve(Path2D curve, Graphics2D g2d, ComponentState componentState, IDrawingObserver drawingObserver) {
    float thickness = (float) size.convertToPixels();
    g2d.setStroke(ObjectCache.getInstance().fetchStroke(thickness, getEndingStyle() == LineEndingStyle.Round ? BasicStroke.CAP_ROUND : BasicStroke.CAP_BUTT));
    Color curveColor =
        componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
            : color;
    g2d.setColor(curveColor);
    drawingObserver.startDrawingSide(getLayer());
    drawingObserver.startTrackingContinuityArea(true);
    g2d.draw(curve);
    drawingObserver.stopTrackingContinuityArea();
    drawingObserver.stopDrawingSide();
  }

  @EditableProperty(name = "Width")
  public Size getThickness() {
    return size;
  }

  public void setThickness(Size size) {
    this.size = size;
  }

  @EditableProperty
  @Override
  public PCBLayer getLayer() {
    if (layer == null) {
      layer = PCBLayer._1;
    }
    return layer;
  }

  @Override
  public void setLayer(PCBLayer layer) {
    this.layer = layer;
  }

  @EditableProperty(name = "Ending Style")
  public LineEndingStyle getEndingStyle() {
    if (endingStyle == null) {
      endingStyle = LineEndingStyle.Round;
    }
    return endingStyle;
  }

  public void setEndingStyle(LineEndingStyle endingStyle) {
    this.endingStyle = endingStyle;
  }
  
  @Override
  public int getLayerId() {   
    return getLayer().getId();
  }

  @Override
  public Void getValue() {
    return null;
  }

  @Override
  public void setValue(Void value) {}

  @Override
  public void setAlpha(Percentage alpha) {
    super.setAlpha(alpha);
  }
  
  @Override
  public LineStyle getStyle() {   
    return super.getStyle();
  }
  
  @Override
  public String getControlPointNodeName(int index) {   
    return null;
  }
  
  @Override
  public Set<GerberRenderMode> getGerberRenderModes() {
    return EnumSet.of(GerberRenderMode.Normal);
  }
  
  @Override
  public GerberLayer getGerberLayer() {
    return this.getLayer().toGerberCopperLayer();
  }

  @Override
  public String getGerberFunction() {
    return GerberFunctions.CONDUCTOR;
  }

  @Override
  public boolean isGerberNegative() {
    return false;
  }
}
