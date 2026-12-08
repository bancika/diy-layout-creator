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
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.EnumSet;
import java.util.Set;

import com.bancika.gerberwriter.GerberFunctions;

import org.diylc.common.PCBLayer;
import org.diylc.components.AbstractComponent;
import org.diylc.components.AbstractTransparentComponent;
import org.diylc.components.transform.SimpleComponentTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IConnective;
import org.diylc.core.IDIYComponent;
import org.diylc.core.ILayeredComponent;
import org.diylc.core.IPCBLayerComponent;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote.Scope;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.annotations.PositiveMeasureValidator;
import org.diylc.core.annotations.PositiveNonZeroMeasureValidator;
import org.diylc.core.gerber.GerberLayer;
import org.diylc.core.gerber.GerberRenderMode;
import org.diylc.core.gerber.IGerberComponentCustom;
import org.diylc.core.gerber.IGerberDrawingObserver;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote(value = "Use on Blank Board and PCB layouts; Perf Board, Vero Board, TriPad Board and the proto boards already have their own pads; a pad with 'Hole Type' PTH is on both copper layers and joins them, so its 'Layer' is ignored", scope = Scope.SELECTION)
@AiNote("'Hole Type' defaults to PTH, so a new pad is on both copper layers; with NTPH or NONE it "
    + "stays on its 'Layer', _1 (Bottom) by default")
@AiNote("'Node Name' only labels the pad in netlists; pads with the same name are not connected. "
    + "In a building block it becomes the block's terminal name")
@ComponentDescriptor(name = "Solder Pad", category = "Connectivity", author = "Branislav Stojkovic",
    description = "Copper solder pad, round or square", instanceNamePrefix = "Pad",
    zOrder = IDIYComponent.TRACE + 0.1, bomPolicy = BomPolicy.NEVER_SHOW,
    keywordPolicy = KeywordPolicy.SHOW_TAG, keywordTag = "PCB",
    transformer = SimpleComponentTransformer.class, enableCache = true)
public class SolderPad extends AbstractTransparentComponent<Void>
    implements IConnective, ILayeredComponent, IGerberComponentCustom, IPCBLayerComponent {

  private static final long serialVersionUID = 1L;

  public static Size SIZE = new Size(0.09d, SizeUnit.in);
  public static Size HOLE_SIZE = new Size(0.8d, SizeUnit.mm);
  public static Color COLOR = Color.black;

  private Size size = SIZE;
  private Color color = COLOR;
  private Point2D.Double point = new Point2D.Double(0, 0);
  private Type type = Type.ROUND;
  private Size holeSize = HOLE_SIZE;
  private PCBLayer layer = PCBLayer._1;
  private HoleType holeType = HoleType.PTH;
  private String nodeName = "";

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context,
      IGerberDrawingObserver gerberDrawingObserver) {
    if (checkPointsClipped(g2d.getClip())) {
      return;
    }
    double diameter = getSize().convertToPixels();
    double holeDiameter = getHoleSize().convertToPixels();
    g2d.setColor(
        componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING
            ? SELECTION_COLOR
            : color);
    context.getObserver().startTrackingContinuityArea(true);
    GerberLayer[] gerberCopperLayers = isOnBothLayers()
        ? new GerberLayer[] {GerberLayer.CopperTop, GerberLayer.CopperBot}
        : new GerberLayer[] {getLayer().toGerberCopperLayer()};
    if (gerberDrawingObserver != null) {
      for (GerberLayer gerberCopperLayer : gerberCopperLayers) {
        gerberDrawingObserver.startGerberOutput(gerberCopperLayer, getGerberPadFunction(), false);
        gerberDrawingObserver.startGerberOutput(getMaskLayer(gerberCopperLayer), "Material", false);
      }
    }
    Composite oldComposite = applyAlpha(g2d, componentState);
    if (isOnBothLayers()) {
      context.getObserver().startDrawingBothSides();
    } else {
      context.getObserver().startDrawingSide(getLayer());
    }

    if (type == Type.ROUND) {
      g2d.fill(new Ellipse2D.Double(point.getX() - diameter / 2, point.getY() - diameter / 2,
          diameter, diameter));
    } else if (type == Type.OVAL_HORIZONTAL) {
      g2d.fill(new Ellipse2D.Double(point.getX() - diameter / 2, point.getY() - diameter * 3 / 8,
          diameter, diameter * 3 / 4));
    } else if (type == Type.OVAL_VERTICAL) {
      g2d.fill(new Ellipse2D.Double(point.getX() - diameter * 3 / 8, point.getY() - diameter / 2,
          diameter * 3 / 4, diameter));
    } else {
      g2d.fill(new Rectangle2D.Double(point.getX() - diameter / 2, point.getY() - diameter / 2,
          diameter, diameter));
    }
    context.getObserver().stopDrawingSide();
    context.getObserver().stopTracking();
    context.getObserver().stopTrackingContinuityArea();
    // the hole goes to the drill file only; cutting it out of the copper as well is advised against
    // by the Gerber specification
    if (gerberDrawingObserver != null) {
      for (GerberLayer gerberCopperLayer : gerberCopperLayers) {
        gerberDrawingObserver.stopGerberOutput(gerberCopperLayer);
        gerberDrawingObserver.stopGerberOutput(getMaskLayer(gerberCopperLayer));
      }
    }
    if (getHoleSize().getValue() > 0 && !HoleType.NONE.equals(getHoleType())) {
      if (gerberDrawingObserver != null) {
        GerberLayer holeLayer = HoleType.PTH.equals(getHoleType()) ? GerberLayer.DrillPlated : GerberLayer.DrillNonPlated;
        gerberDrawingObserver.startGerberOutput(holeLayer, GerberFunctions.COMPONENT_DRILL, false);
      }
      context.getObserver().startDrawingBothSides();
      g2d.setColor(Constants.CANVAS_COLOR);
      g2d.fill(new Ellipse2D.Double(point.getX() - holeDiameter / 2,
          point.getY() - holeDiameter / 2, holeDiameter, holeDiameter));
      context.getObserver().stopDrawingSide();
    }
    g2d.setComposite(oldComposite);
    if (gerberDrawingObserver != null)
      gerberDrawingObserver.stopGerberOutput();
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    this.draw(g2d, componentState, context, null);
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int diameter = getClosestOdd(width / 2);
    int holeDiameter = 5;
    g2d.setColor(COLOR);
    
    g2d.fillOval((width - diameter) / 2, (height - diameter) / 2, diameter, diameter);
    g2d.setColor(Constants.CANVAS_COLOR);
    g2d.fillOval((width - holeDiameter) / 2, (height - holeDiameter) / 2, holeDiameter,
        holeDiameter);
  }

  @EditableProperty(validatorClass = PositiveNonZeroMeasureValidator.class)
  public Size getSize() {
    return size;
  }

  public void setSize(Size size) {
    this.size = size;
  }
  
  @EditableProperty(name = "Hole Type")
  public HoleType getHoleType() {
    // pads saved before the hole type existed had non-plated holes; new pads are plated
    if (holeType == null) {
      holeType = HoleType.NTPH;
    }
    return holeType;
  }
  
  public void setHoleType(HoleType holeType) {
    this.holeType = holeType;
  }

  @EditableProperty(name = "Hole", validatorClass = PositiveMeasureValidator.class)
  public Size getHoleSize() {
    if (holeSize == null) {
      holeSize = HOLE_SIZE;
    }
    return holeSize;
  }

  public void setHoleSize(Size holeSize) {
    this.holeSize = holeSize;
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

  // layer id 0 is copper that connects to copper on every layer
  @Override
  public int getLayerId() {
    return isOnBothLayers() ? 0 : getLayer().getId();
  }

  // a plated hole is a barrel with a copper ring on each side of the board, so the pad is on both
  // layers and joins them, whatever its 'Layer' says
  private boolean isOnBothLayers() {
    return HoleType.PTH.equals(getHoleType());
  }

  // a pad with a hole takes a part's lead; one without is a surface mount pad
  private String getGerberPadFunction() {
    return HoleType.NONE.equals(getHoleType()) ? GerberFunctions.SMDPAD_CU_DEF
        : GerberFunctions.COMPONENT_PAD;
  }

  // the mask is opened on the side the copper is on
  private static GerberLayer getMaskLayer(GerberLayer gerberCopperLayer) {
    return gerberCopperLayer == GerberLayer.CopperTop ? GerberLayer.SolderMaskTop
        : GerberLayer.SolderMaskBot;
  }

  @Override
  public String getName() {
    return super.getName();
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

  @EditableProperty(name = "Color")
  public Color getLeadColor() {
    return color;
  }

  public void setLeadColor(Color color) {
    this.color = color;
  }

  @EditableProperty
  public Type getType() {
    return type;
  }

  public void setType(Type type) {
    this.type = type;
  }

  @Override
  public Void getValue() {
    return null;
  }

  @EditableProperty(name = "Node Name", defaultable = false)
  public String getNodeName() {
    if (nodeName == null) {
      nodeName = "";
    }
    return nodeName;
  }

  public void setNodeName(String nodeName) {
    this.nodeName = nodeName;
  }

  @Override
  public String getControlPointNodeName(int index) {
    String n = getNodeName();
    return n.trim().isEmpty() ? null : n.trim();
  }

  @Override
  public void setValue(Void value) {}

  @Override
  public Rectangle2D getCachingBounds() {
    double size = getSize().convertToPixels();
    return new Rectangle2D.Double(point.getX() - size, point.getY() - size, size * 2, size * 2);
  }

  @Override
  public Set<GerberRenderMode> getGerberRenderModes() {
    return EnumSet.of(GerberRenderMode.Normal);
  }
  
  public static enum Type {
    ROUND, SQUARE, OVAL_HORIZONTAL, OVAL_VERTICAL;

    @Override
    public String toString() {
      return name().substring(0, 1) + name().substring(1).toLowerCase().replace('_', ' ');
    }
  }
  
  public static enum HoleType {
    NONE("None"), PTH("Plated Through Hole"), NTPH("Non-Plated Through Hole");

    private String label;

    HoleType(String label) {
      this.label = label;
    }
    
    @Override
    public String toString() {
      return label;
    }
  }
}
