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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Path2D;

import org.diylc.common.ObjectCache;
import org.diylc.components.AbstractCurvedComponent;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.CreationMethod;
import org.diylc.core.IConnective;
import org.diylc.core.IContinuity;
import org.diylc.core.IDIYComponent;
import org.diylc.core.IDrawingObserver;
import org.diylc.core.annotations.AiNote.Scope;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.utils.Constants;

@AiNote(value = "Use for insulated wiring on or off the board, such as runs to pots, jacks and switches; for a bare link between two holes use Jumper, and for each conductor of a twisted pair in a circuit that must be analyzable use one Hookup Wire, since Twisted Leads is a single conductor drawn for looks", scope = Scope.SELECTION)
@AiNote("Only the first and last control points are wire ends; the points between them are curve handles the wire does not necessarily pass through")
@AiNote("Only its two ends connect: the body can cross other wires, traces and parts without "
    + "touching them electrically, and an end that lands partway along another wire does not "
    + "connect to it")
@ComponentDescriptor(name = "Hookup Wire", author = "Branislav Stojkovic", category = "Connectivity",
    instanceNamePrefix = "W", description = "Insulated flexible wire, straight or curved", zOrder = IDIYComponent.WIRING,
    flexibleZOrder = true, bomPolicy = BomPolicy.NEVER_SHOW, creationMethod = CreationMethod.POINT_BY_POINT,
    transformer = SimpleComponentTransformer.class, enableCache = true)
public class HookupWire extends AbstractCurvedComponent<AWG> implements IConnective, IContinuity {

  private static final long serialVersionUID = 1L;

  public static Color COLOR = Color.green;
  public static Color STRIPE_COLOR = Color.yellow;
  public static double INSULATION_THICKNESS_PCT = 0.3;

  protected AWG gauge = AWG._22;
  
  protected boolean striped = false;
  protected Color stripeColor = STRIPE_COLOR;

  @Override
  protected Color getDefaultColor() {
    return COLOR;
  }

  private int getThickness() {
    return (int) (gauge.diameterIn() * Constants.PIXELS_PER_INCH * (1 + 2 * INSULATION_THICKNESS_PCT)) - 1;
  }

  @Override
  protected double getClipMargin() {
    return getThickness() / 2d + 1;
  }

  @Override
  protected void drawCurve(Path2D curve, Graphics2D g2d, ComponentState componentState, IDrawingObserver drawingObserver) {
    int thickness = getThickness();
    Color curveColor =
        componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
            : color;
    g2d.setColor(curveColor);
    Stroke stroke = null;
    Stroke tracingStroke = null;
    switch (getStyle()) {
      case SOLID:
        stroke = ObjectCache.getInstance().fetchBasicStroke(thickness);
        tracingStroke = stroke;
        break;
      case DASHED:
        stroke =
            ObjectCache.getInstance().fetchStroke(thickness, new float[] {thickness * 2, thickness * 3}, thickness * 4, BasicStroke.CAP_SQUARE);
        tracingStroke = ObjectCache.getInstance().fetchBasicStroke(thickness);
        break;
      case DOTTED:
        stroke = ObjectCache.getInstance().fetchStroke(thickness, new float[] {thickness / 4, thickness * 3}, 0, BasicStroke.CAP_ROUND);
        tracingStroke = ObjectCache.getInstance().fetchBasicStroke(thickness);
        break;
    }
    Shape s = stroke.createStrokedShape(curve);    
        
    if (stroke == tracingStroke) {
      g2d.fill(s);
      drawingObserver.stopTracking();
    } else {
      // draw without tracking
      drawingObserver.stopTracking();
      g2d.fill(s);
      // track with a simplified stroke without the dashes and dots to improve performance;
      Shape traceShape = tracingStroke.createStrokedShape(curve);
      drawingObserver.startTracking();
      Composite oldComposite = g2d.getComposite();
      g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.DST, 0f));
      g2d.fill(traceShape);
      g2d.setComposite(oldComposite);
      drawingObserver.stopTracking();
    }
    
    if (getStriped()) {
      stroke = ObjectCache.getInstance().fetchStroke(thickness, new float[] { thickness / 2, thickness * 2 }, thickness * 10, BasicStroke.CAP_BUTT);
      Shape stripe = stroke.createStrokedShape(curve);
      g2d.setColor(getStripeColor());      
      g2d.fill(stripe);      
    }    
    
    if (componentState == ComponentState.NORMAL) {
      g2d.setColor(color.darker());
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1f));
      g2d.draw(s);
    }
  }

  @EditableProperty(name = "AWG")
  public AWG getValue() {
    return gauge;
  }

  public void setValue(AWG gauge) {
    this.gauge = gauge;
  }

  @EditableProperty(name = "Stripe")
  public boolean getStriped() {
    return striped;
  }

  public void setStriped(boolean striped) {
    this.striped = striped;
  }

  @EditableProperty(name = "Stripe Color")
  public Color getStripeColor() {
    if (stripeColor == null)
      stripeColor = STRIPE_COLOR;
    return stripeColor;
  }

  public void setStripeColor(Color stripeColor) {
    this.stripeColor = stripeColor;
  }

  @Override
  public boolean arePointsConnected(int index1, int index2) {
    return Math.abs(index1 - index2) == getControlPointCount() - 1;
  }
}
