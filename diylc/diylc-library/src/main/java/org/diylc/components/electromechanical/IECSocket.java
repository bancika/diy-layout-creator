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
package org.diylc.components.electromechanical;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.diylc.common.ObjectCache;
import org.diylc.common.Orientation;
import org.diylc.components.AbstractMultiPartComponent;
import org.diylc.components.RoundedPolygon;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.Theme;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("The Earth lug is centred on the chamfered side of the outline; with 'Orientation' DEFAULT the Line lug sits 0.3in to its left and the Neutral lug 0.3in to its right, both 0.2in below it, and the mounting holes are 40mm apart on the line halfway between. The other orientations rotate this around the Earth lug")
@AiNote("'Type' FUSED adds a fuse drawer on the side away from the Earth lug: the Line lug is the fused one, "
    + "0.3in to the right of Earth and 0.7in below it, and the mounting holes are 36mm apart. "
    + "FUSED_AND_SWITCHED also adds a two-pole rocker below the drawer, with the mounting holes 37mm apart: Line (fused) and Neutral are the switched outputs, 0.2in to the right of Earth and "
    + "1.1in and 1.3in below it. The fuse and the switch are wired inside the socket, so no separate fuse "
    + "holder or power switch is needed")
@AiNote("'Mount' BOLT_ON has two mounting holes, PUSH_FIT snaps into the panel and has a plain rectangular "
    + "flange without holes. Both come in every 'Type' and have the lugs in the same places. "
    + "A new FUSED_AND_SWITCHED socket is PUSH_FIT and the other types are BOLT_ON, unless 'Mount' is set")
@AiNote("'View' TOP looks down into the chassis with the socket installed, which suits layouts of the inside "
    + "of a chassis; FRONT, the default and what the notes above describe, suits panel layouts. In TOP the "
    + "lugs are the same for every 'Type': with 'Orientation' DEFAULT the panel is above the lugs, "
    + "Neutral is 0.3in to the left of Earth and Line 0.3in to its right, all in one row")
@ComponentDescriptor(name = "IEC Socket", category = "Electro-Mechanical", author = "Branislav Stojkovic",
    description = "Panel mounted IEC power socket", zOrder = IDIYComponent.COMPONENT,
    instanceNamePrefix = "IEC", enableCache = true)
public class IECSocket extends AbstractMultiPartComponent<String> {

  private static final long serialVersionUID = 1L;  

  // common
  private static Size HORIZONTAL_SPACING = new Size(0.3d, SizeUnit.in);
  private static Size VERTICAL_SPACING = new Size(0.2d, SizeUnit.in);
  private static Size LUG_WIDTH = new Size(4d, SizeUnit.mm);
  private static Size LUG_THICKNESS = new Size(0.8d, SizeUnit.mm);
  private static Size LUG_LENGTH = new Size(7.3d, SizeUnit.mm);
  private static Size LUG_HOLE_DIAMETER = new Size(2d, SizeUnit.mm);
  // typical depth, about 20mm in total for all types
  private static Size HOUSING_DEPTH = new Size(15d, SizeUnit.mm);
  private static Size FLANGE_THICKNESS = new Size(3d, SizeUnit.mm);
  private static Size OUTSIDE_THICKNESS = new Size(2d, SizeUnit.mm);
  private static Size CLIP_MARGIN = new Size(45d, SizeUnit.mm);
  
  // simple  
  private static Size SIMPLE_CUTOUT_LENGTH = new Size(27.5d, SizeUnit.mm);
  private static Size SIMPLE_CUTOUT_WIDTH = new Size(19.5d, SizeUnit.mm);
  private static Size SIMPLE_BASE_LENGTH = new Size(30.8d, SizeUnit.mm);
  private static Size SIMPLE_BASE_WIDTH = new Size(22.6d, SizeUnit.mm);
  private static Size SIMPLE_BASE_RADIUS = new Size(3d, SizeUnit.mm);
  private static Size SIMPLE_CUTOUT_SLANT = new Size(5d, SizeUnit.mm);
  private static Size SIMPLE_CUTOUT_RADIUS = new Size(1d, SizeUnit.mm);
  private static Size SIMPLE_LENGTH = new Size(50d, SizeUnit.mm);
  private static Size SIMPLE_OUTER_RADIUS = new Size(6d, SizeUnit.mm);
  private static Size HOLE_SPACING = new Size(40d, SizeUnit.mm);
  private static Size HOLE_DIAMETER = new Size(3d, SizeUnit.mm);
  private static Size SIMPLE_HOUSING_LENGTH = new Size(26.6d, SizeUnit.mm);
  
  // plain push-fit, dimensions from the Schurter 6100-4 datasheet
  private static Size SIMPLE_PUSH_FIT_LENGTH = new Size(30d, SizeUnit.mm);
  private static Size SIMPLE_PUSH_FIT_WIDTH = new Size(23d, SizeUnit.mm);
  
  // fused, dimensions from the Multicomp Pro JR-101-1F datasheet
  private static Size FUSED_LINE_SPACING = new Size(0.7d, SizeUnit.in);
  private static Size FUSED_EARTH_OFFSET = new Size(8.6d, SizeUnit.mm);
  private static Size FUSED_CUTOUT_LENGTH = new Size(24.3d, SizeUnit.mm);
  private static Size FUSED_CUTOUT_WIDTH = new Size(16.3d, SizeUnit.mm);
  private static Size FUSED_CUTOUT_OFFSET = new Size(3d, SizeUnit.mm);
  private static Size FUSED_BASE_LENGTH = new Size(28d, SizeUnit.mm);
  private static Size FUSED_BASE_WIDTH = new Size(31d, SizeUnit.mm);
  private static Size FUSED_LENGTH = new Size(44d, SizeUnit.mm);
  private static Size FUSED_WIDTH = new Size(33d, SizeUnit.mm);
  private static Size FUSED_HOLE_SPACING = new Size(36d, SizeUnit.mm);
  private static Size FUSED_HOUSING_LENGTH = new Size(27d, SizeUnit.mm);
  private static Size DRAWER_OFFSET = new Size(21.4d, SizeUnit.mm);
  private static Size DRAWER_WIDTH = new Size(8.4d, SizeUnit.mm);
  private static Size DRAWER_TAB_LENGTH = new Size(9.3d, SizeUnit.mm);
  private static Size DRAWER_TAB_WIDTH = new Size(4.6d, SizeUnit.mm);
  
  // fused push-fit, dimensions from the Schurter 6200 datasheet
  private static Size FUSED_PUSH_FIT_LENGTH = new Size(30d, SizeUnit.mm);
  private static Size FUSED_PUSH_FIT_WIDTH = new Size(34d, SizeUnit.mm);
  
  // fused and switched, dimensions from the Multicomp Pro JR-101-1-FRSG-02 datasheet
  private static Size SWITCHED_LUG_OFFSET = new Size(0.2d, SizeUnit.in);
  private static Size SWITCHED_LINE_SPACING = new Size(1.1d, SizeUnit.in);
  private static Size SWITCHED_NEUTRAL_SPACING = new Size(1.3d, SizeUnit.in);
  private static Size SWITCHED_EARTH_OFFSET = new Size(15.9d, SizeUnit.mm);
  private static Size SWITCHED_LENGTH = new Size(30.7d, SizeUnit.mm);
  private static Size SWITCHED_WIDTH = new Size(50.3d, SizeUnit.mm);
  private static Size SWITCHED_TAB_LENGTH = new Size(4.8d, SizeUnit.mm);
  private static Size SWITCH_OFFSET = new Size(32.1d, SizeUnit.mm);
  private static Size SWITCH_LENGTH = new Size(21.4d, SizeUnit.mm);
  private static Size SWITCH_WIDTH = new Size(15.3d, SizeUnit.mm);
  private static Size ROCKER_LENGTH = new Size(15.7d, SizeUnit.mm);
  private static Size ROCKER_WIDTH = new Size(11.7d, SizeUnit.mm);
  private static Size SWITCHED_HOUSING_LENGTH = new Size(27.7d, SizeUnit.mm);
  
  // fused and switched bolt-on, dimensions from the Schurter DD11 datasheet, screw version B
  private static Size SWITCHED_BOLT_ON_LENGTH = new Size(46d, SizeUnit.mm);
  private static Size SWITCHED_BASE_LENGTH = new Size(27.7d, SizeUnit.mm);
  private static Size SWITCHED_BASE_WIDTH = new Size(46.7d, SizeUnit.mm);
  private static Size SWITCHED_HOLE_SPACING = new Size(37d, SizeUnit.mm);
  
  private static final int TOP_LUG_INDEX = 3;
  
  private static Color BODY_COLOR = Color.decode("#555555");
  private static Color BORDER_COLOR = BODY_COLOR.darker();

  protected Point2D[] controlPoints = new Point2D[] {new Point2D.Double(0, 0), new Point2D.Double(0, 0), new Point2D.Double(0, 0)};
  transient protected Area[] body;
  protected String name;
  protected String value;
  private Orientation orientation = Orientation.DEFAULT;
  private SocketType type = SocketType.PLAIN;
  // taken from the type until it is chosen or first used
  private Mount mount;
  private View view = View.FRONT;

  private Color bodyColor = BODY_COLOR;
  private Color borderColor = BORDER_COLOR;

  public IECSocket() {
    super();
    updateControlPoints();
  }

  @SuppressWarnings("incomplete-switch")
  private void updateControlPoints() {
    Point2D firstPoint = controlPoints[0];
    int hSpacing = (int) HORIZONTAL_SPACING.convertToPixels();
    int vSpacing = (int) VERTICAL_SPACING.convertToPixels();
   
    controlPoints[1].setLocation(firstPoint.getX() - hSpacing, firstPoint.getY() + vSpacing);
    controlPoints[2].setLocation(firstPoint.getX() + hSpacing, firstPoint.getY() + vSpacing);
    
    if (getView() == View.TOP) {
      // from inside the chassis Line and Neutral trade sides
      controlPoints[1].setLocation(firstPoint.getX() + hSpacing, firstPoint.getY());
      controlPoints[2].setLocation(firstPoint.getX() - hSpacing, firstPoint.getY());
    } else if (getType() == SocketType.FUSED) {
      // the Line pin is bridged to one end of the fuse inside the socket, so the lug to wire is the
      // other end of the fuse, which is behind the drawer on the Neutral side
      int lineSpacing = (int) FUSED_LINE_SPACING.convertToPixels();
      controlPoints[1].setLocation(firstPoint.getX() + hSpacing, firstPoint.getY() + lineSpacing);
    } else if (getType() == SocketType.FUSED_AND_SWITCHED) {
      // the fuse and the Neutral pin are wired to the switch inside the socket, so the lugs to wire
      // are the outputs of its two poles
      int lugOffset = (int) Math.round(SWITCHED_LUG_OFFSET.convertToPixels());
      int lineSpacing = (int) Math.round(SWITCHED_LINE_SPACING.convertToPixels());
      int neutralSpacing = (int) Math.round(SWITCHED_NEUTRAL_SPACING.convertToPixels());
      controlPoints[1].setLocation(firstPoint.getX() + lugOffset, firstPoint.getY() + lineSpacing);
      controlPoints[2].setLocation(firstPoint.getX() + lugOffset, firstPoint.getY() + neutralSpacing);
    }
    
    if (orientation != Orientation.DEFAULT) {
      double theta = 0;
      switch (orientation) {
        case _90:
          theta = Math.PI / 2;
          break;
        case _180:
          theta = Math.PI;
          break;
        case _270:
          theta = Math.PI * 3 / 2;
          break;
      }
      AffineTransform rotation = AffineTransform.getRotateInstance(theta, firstPoint.getX(), firstPoint.getY());

      for (int i = 1; i < controlPoints.length; i++) {
        rotation.transform(controlPoints[i], controlPoints[i]);
      }      
    }   
  }

  @Override
  public Point2D getControlPoint(int index) {
    return controlPoints[index];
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
  public int getControlPointCount() {
    return controlPoints.length;
  }

  @Override
  public void setControlPoint(Point2D point, int index) {
    controlPoints[index].setLocation(point);
    // Reset body shape.
    body = null;
  }

  @Override
  public String getControlPointNodeName(int index) {
    switch (index) {
      case 0:
        return "Earth";
      case 1:
        return "Line";
      case 2:
        return "Neutral";
    }
    return null;
  }

  @EditableProperty
  @Override
  public String getName() {
    return name;
  }

  @Override
  public void setName(String name) {
    this.name = name;
  }
  
  @Override
  public String getValue() {
    return value;
  }

  @Override
  public void setValue(String value) {
    this.value = value;
  }

  @EditableProperty
  public Orientation getOrientation() {
    if (orientation == null) {
      orientation = Orientation.DEFAULT;
    }
    return orientation;
  }

  public void setOrientation(Orientation orientation) {
    this.orientation = orientation;
    updateControlPoints();
    // Reset body shape.
    body = null;
  }
  
  @EditableProperty
  public SocketType getType() {
    if (type == null) {
      type = SocketType.PLAIN;
    }
    return type;
  }

  public void setType(SocketType type) {
    this.type = type;
    updateControlPoints();
    // Reset body shape.
    body = null;
  }
  
  @EditableProperty
  public Mount getMount() {
    if (mount == null) {
      // files and variants saved before the mount could be chosen rely on this
      mount = getType() == SocketType.FUSED_AND_SWITCHED ? Mount.PUSH_FIT : Mount.BOLT_ON;
    }
    return mount;
  }

  public void setMount(Mount mount) {
    this.mount = mount;
    // Reset body shape.
    body = null;
  }
  
  @EditableProperty
  public View getView() {
    if (view == null) {
      view = View.FRONT;
    }
    return view;
  }

  public void setView(View view) {
    this.view = view;
    updateControlPoints();
    // Reset body shape.
    body = null;
  }
  
  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    if (checkPointsClipped(g2d.getClip())) {
      return;
    }
    Area[] body = getBody();
    Theme theme = context.getTheme();
    // Draw body if available.
    if (body != null) {
      Composite oldComposite = applyAlpha(g2d, componentState);
      g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : getBodyColor());
      for (Area a : body)
        if (a != null) {
          g2d.fill(a);
          break;
        }
      
      // Do not track these changes because the whole switch has been tracked
      // so far.
      context.getObserver().stopTracking();
      
      g2d.setComposite(oldComposite);
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
      Color finalBorderColor;
      if (context.isOutlineMode()) {
        finalBorderColor = theme.getOutlineColor();
      } else {
        finalBorderColor = getBorderColor();
      }
      g2d.setColor(finalBorderColor);
      for (Area a : body)
        if (a != null)
          g2d.draw(a);
    }

    if (getView() == View.TOP) {
      drawLugsFromTop(g2d, context, body);
    } else {
      drawLugsFromFront(g2d, context);
    }
    
    drawSelectionOutline(g2d, componentState);
  }

  private void drawLugsFromTop(Graphics2D g2d, DrawingContext context, Area[] body) {
    // the lugs stick out of the housing, so they are a part of the clickable area
    context.getObserver().startTracking();
    for (int i = 0; i < controlPoints.length; i++) {
      Area lug = body[TOP_LUG_INDEX + i];
      if (!context.isOutlineMode()) {
        g2d.setColor(METAL_COLOR);
        g2d.fill(lug);
      }
      g2d.setColor(context.isOutlineMode() ? context.getTheme().getOutlineColor() : METAL_COLOR.darker());
      g2d.draw(lug);
    }
    context.getObserver().stopTracking();
  }

  private void drawLugsFromFront(Graphics2D g2d, DrawingContext context) {
    Theme theme = context.getTheme();
    int lugWidth = getClosestOdd((int) LUG_WIDTH.convertToPixels());
    int lugHeight = getClosestOdd((int) LUG_THICKNESS.convertToPixels());
    
    if (orientation == Orientation._90 || orientation == Orientation._270) {
      int p = lugHeight;
      lugHeight = lugWidth;
      lugWidth = p;
    }
    
    for (Point2D p : controlPoints) {
      if (context.isOutlineMode()) {
        g2d.setColor(theme.getOutlineColor());
        g2d.drawRect((int) Math.round(p.getX() - lugWidth / 2), (int) Math.round(p.getY() - lugHeight / 2), lugWidth, lugHeight);
      } else {
        g2d.setColor(METAL_COLOR);
        g2d.fillRect((int) Math.round(p.getX() - lugWidth / 2), (int) Math.round(p.getY() - lugHeight / 2), lugWidth, lugHeight);
      }
    }
  }

  @SuppressWarnings("incomplete-switch")
  public Area[] getBody() {
    if (body == null) {
      body = getView() == View.TOP ? createTopBody() : createFrontBody();
      Point2D firstPoint = controlPoints[0];
      if (orientation != Orientation.DEFAULT) {
        double theta = 0;
        switch (orientation) {
          case _90:
            theta = Math.PI / 2;
            break;
          case _180:
            theta = Math.PI;
            break;
          case _270:
            theta = Math.PI * 3 / 2;
            break;
        }
        AffineTransform rotation = AffineTransform.getRotateInstance(theta, firstPoint.getX(), firstPoint.getY());
        for (Area a : body)
          if (a != null)
            a.transform(rotation);
      }
    }
    return body;
  }

  private Area[] createTopBody() {
    Point2D firstPoint = controlPoints[0];
    double x = firstPoint.getX();
    boolean pushFit = getMount() == Mount.PUSH_FIT;
    double length;
    double housingLength;
    // the push-fit flange is flat, only the rocker sticks out of it
    double outsideLength = 0;
    
    if (getType() == SocketType.FUSED_AND_SWITCHED) {
      length = (pushFit ? SWITCHED_LENGTH : SWITCHED_BOLT_ON_LENGTH).convertToPixels();
      housingLength = SWITCHED_HOUSING_LENGTH.convertToPixels();
      outsideLength = (pushFit ? ROCKER_LENGTH : SWITCHED_BASE_LENGTH).convertToPixels();
    } else if (getType() == SocketType.FUSED) {
      length = (pushFit ? FUSED_PUSH_FIT_LENGTH : FUSED_LENGTH).convertToPixels();
      housingLength = FUSED_HOUSING_LENGTH.convertToPixels();
      if (!pushFit) {
        outsideLength = FUSED_BASE_LENGTH.convertToPixels();
      }
    } else {
      length = (pushFit ? SIMPLE_PUSH_FIT_LENGTH : SIMPLE_LENGTH).convertToPixels();
      housingLength = SIMPLE_HOUSING_LENGTH.convertToPixels();
      if (!pushFit) {
        outsideLength = SIMPLE_BASE_LENGTH.convertToPixels();
      }
    }
    
    double flangeThickness = FLANGE_THICKNESS.convertToPixels();
    double housingDepth = HOUSING_DEPTH.convertToPixels();
    double outsideThickness = OUTSIDE_THICKNESS.convertToPixels();
    double lugWidth = LUG_WIDTH.convertToPixels();
    double lugLength = LUG_LENGTH.convertToPixels();
    double holeDiameter = LUG_HOLE_DIAMETER.convertToPixels();
    double housingBottom = firstPoint.getY() - lugLength / 2;
    double flangeBottom = housingBottom - housingDepth;
    double flangeTop = flangeBottom - flangeThickness;
    
    Area[] body = new Area[TOP_LUG_INDEX + controlPoints.length];
    body[1] = new Area(new Rectangle2D.Double(x - length / 2, flangeTop, length, flangeThickness));
    body[0] = new Area(new Rectangle2D.Double(x - housingLength / 2, flangeBottom, housingLength, housingDepth));
    body[0].add(body[1]);
    if (outsideLength > 0) {
      body[2] = new Area(new Rectangle2D.Double(x - outsideLength / 2, flangeTop - outsideThickness, outsideLength, outsideThickness));
      body[0].add(body[2]);
    }
    
    double spacing = HORIZONTAL_SPACING.convertToPixels();
    for (int i = 0; i < controlPoints.length; i++) {
      double lugX = x + (i == 0 ? 0 : i == 1 ? spacing : -spacing);
      body[TOP_LUG_INDEX + i] = new Area(new Rectangle2D.Double(lugX - lugWidth / 2, housingBottom, lugWidth, lugLength));
      body[TOP_LUG_INDEX + i].subtract(new Area(new Ellipse2D.Double(lugX - holeDiameter / 2,
          firstPoint.getY() - holeDiameter / 2, holeDiameter, holeDiameter)));
    }
    return body;
  }

  private Area[] createFrontBody() {
    Point2D firstPoint = controlPoints[0];
    int vSpacing = (int) VERTICAL_SPACING.convertToPixels();
    
    boolean pushFit = getMount() == Mount.PUSH_FIT;
    double x = firstPoint.getX();
    double centerY;
    double cutoutTop;
    double cutoutLength;
    double cutoutWidth;
    double cutoutRadius = SIMPLE_CUTOUT_RADIUS.convertToPixels();
    double cutoutSlant = SIMPLE_CUTOUT_SLANT.convertToPixels();
    double baseRadius = SIMPLE_BASE_RADIUS.convertToPixels();
    double baseLength;
    double baseWidth;
    double flangeWidth;
    // length of the straight edges of the bolt-on flange, it is the widest between the holes
    double edgeLength;
    double length;
    double holeSpacing;
    
    Area[] body = new Area[6];
    
    if (getType() == SocketType.FUSED_AND_SWITCHED) {
      centerY = firstPoint.getY() + SWITCHED_EARTH_OFFSET.convertToPixels();
      flangeWidth = SWITCHED_WIDTH.convertToPixels();
      edgeLength = SWITCHED_LENGTH.convertToPixels();
      length = (pushFit ? SWITCHED_LENGTH : SWITCHED_BOLT_ON_LENGTH).convertToPixels();
      baseLength = SWITCHED_BASE_LENGTH.convertToPixels();
      baseWidth = SWITCHED_BASE_WIDTH.convertToPixels();
      holeSpacing = SWITCHED_HOLE_SPACING.convertToPixels();
      double top = centerY - flangeWidth / 2;
      cutoutLength = FUSED_CUTOUT_LENGTH.convertToPixels();
      cutoutWidth = FUSED_CUTOUT_WIDTH.convertToPixels();
      cutoutTop = top + FUSED_CUTOUT_OFFSET.convertToPixels();
      
      body[3] = createDrawer(x, top + DRAWER_OFFSET.convertToPixels(), SWITCHED_TAB_LENGTH.convertToPixels());
      
      double switchLength = SWITCH_LENGTH.convertToPixels();
      double switchWidth = SWITCH_WIDTH.convertToPixels();
      double switchTop = top + SWITCH_OFFSET.convertToPixels();
      double rockerLength = ROCKER_LENGTH.convertToPixels();
      double rockerWidth = ROCKER_WIDTH.convertToPixels();
      body[4] = new Area(new Rectangle2D.Double(x - switchLength / 2, switchTop, switchLength, switchWidth));
      body[5] = new Area(new Rectangle2D.Double(x - rockerLength / 2, switchTop + (switchWidth - rockerWidth) / 2, rockerLength, rockerWidth));
    } else if (getType() == SocketType.FUSED) {
      centerY = firstPoint.getY() + FUSED_EARTH_OFFSET.convertToPixels();
      cutoutLength = FUSED_CUTOUT_LENGTH.convertToPixels();
      cutoutWidth = FUSED_CUTOUT_WIDTH.convertToPixels();
      baseLength = FUSED_BASE_LENGTH.convertToPixels();
      baseWidth = FUSED_BASE_WIDTH.convertToPixels();
      flangeWidth = (pushFit ? FUSED_PUSH_FIT_WIDTH : FUSED_WIDTH).convertToPixels();
      edgeLength = baseLength;
      length = (pushFit ? FUSED_PUSH_FIT_LENGTH : FUSED_LENGTH).convertToPixels();
      holeSpacing = FUSED_HOLE_SPACING.convertToPixels();
      // both mounts have the socket and the drawer in the same place
      double top = centerY - FUSED_WIDTH.convertToPixels() / 2;
      cutoutTop = top + FUSED_CUTOUT_OFFSET.convertToPixels();
      body[3] = createDrawer(x, top + DRAWER_OFFSET.convertToPixels(), DRAWER_TAB_LENGTH.convertToPixels());
    } else {
      centerY = firstPoint.getY() + vSpacing / 2;
      cutoutLength = SIMPLE_CUTOUT_LENGTH.convertToPixels();
      cutoutWidth = SIMPLE_CUTOUT_WIDTH.convertToPixels();
      baseLength = SIMPLE_BASE_LENGTH.convertToPixels();
      baseWidth = SIMPLE_BASE_WIDTH.convertToPixels();
      flangeWidth = pushFit ? SIMPLE_PUSH_FIT_WIDTH.convertToPixels() : baseWidth;
      edgeLength = baseLength;
      length = (pushFit ? SIMPLE_PUSH_FIT_LENGTH : SIMPLE_LENGTH).convertToPixels();
      holeSpacing = HOLE_SPACING.convertToPixels();
      cutoutTop = centerY - cutoutWidth / 2;
    }
    
    if (pushFit) {
      body[0] = new Area(new RoundRectangle2D.Double(x - length / 2, centerY - flangeWidth / 2, length, flangeWidth, 2 * baseRadius, 2 * baseRadius));
    } else {
      double holeDiameter = HOLE_DIAMETER.convertToPixels();
      double outerRadius = SIMPLE_OUTER_RADIUS.convertToPixels();
      
      Point[] outerPoints = new Point[] {
          new Point((int) Math.round(x), (int) Math.round(centerY - flangeWidth / 2)),
          new Point((int) Math.round(x + edgeLength / 2), (int) Math.round(centerY - flangeWidth / 2)),
          new Point((int) Math.round(x + length / 2), (int) Math.round(centerY)),
          new Point((int) Math.round(x + edgeLength / 2), (int) Math.round(centerY + flangeWidth / 2)),
          new Point((int) Math.round(x - edgeLength / 2), (int) Math.round(centerY + flangeWidth / 2)),
          new Point((int) Math.round(x - length / 2), (int) Math.round(centerY)),
          new Point((int) Math.round(x - edgeLength / 2), (int) Math.round(centerY - flangeWidth / 2)),
      };
      
      double[] outerRadiuses = new double[] {
        baseRadius / 2,
        outerRadius,
        baseRadius / 2, 
        baseRadius / 2,
        outerRadius,
        baseRadius / 2
      };
      
      body[0] = new Area(new RoundedPolygon(outerPoints, outerRadiuses));
      body[0].subtract(new Area(new Ellipse2D.Double(x - holeSpacing / 2 - holeDiameter / 2, centerY - holeDiameter / 2, holeDiameter, holeDiameter)));
      body[0].subtract(new Area(new Ellipse2D.Double(x + holeSpacing / 2 - holeDiameter / 2, centerY - holeDiameter / 2, holeDiameter, holeDiameter)));
    }
    
    if (!pushFit || getType() == SocketType.FUSED) {
      body[1] = new Area(new RoundRectangle2D.Double(x - baseLength / 2, centerY - baseWidth / 2, baseLength, baseWidth, baseRadius, baseRadius));
    }
    
    Point2D[] cutoutPoints = new Point2D[] {
        new Point2D.Double(x, cutoutTop),
        new Point2D.Double(x + cutoutLength / 2 - cutoutSlant, (int) Math.round(cutoutTop)),
        new Point2D.Double(x + cutoutLength / 2, cutoutTop + cutoutSlant),
        new Point2D.Double(x + cutoutLength / 2, cutoutTop + cutoutWidth),
        new Point2D.Double(x - cutoutLength / 2, cutoutTop + cutoutWidth),
        new Point2D.Double(x - cutoutLength / 2, cutoutTop + cutoutSlant),
        new Point2D.Double(x - cutoutLength / 2 + cutoutSlant, cutoutTop),
    };
    
    double[] cutoutRadiuses = new double[] {
        cutoutRadius,
    };
    
    body[2] = new Area(new RoundedPolygon(cutoutPoints, cutoutRadiuses));
    
    if (body[3] != null) {
      body[2].subtract(body[3]);
    }
    return body;
  }

  private Area createDrawer(double x, double top, double tabLength) {
    double length = FUSED_CUTOUT_LENGTH.convertToPixels();
    double width = DRAWER_WIDTH.convertToPixels();
    double tabWidth = DRAWER_TAB_WIDTH.convertToPixels();
    Area drawer = new Area(new Rectangle2D.Double(x - length / 2, top, length, width));
    // the tab used to pull the drawer out reaches into the socket
    drawer.add(new Area(new Rectangle2D.Double(x - tabLength / 2, top - tabWidth, tabLength, tabWidth + 1)));
    return drawer;
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {    
    g2d.setColor(BODY_COLOR);
    int margin = (int) (2f * width / 32);
    int slant = (int) (5f * width / 32);
    int terminal = (int) (4f * width / 32);
    int terminalSpacingH = (int) (7f * width / 32);
    int terminalSpacingV = (int) (4f * width / 32);
    RoundedPolygon poly = new RoundedPolygon(new Point[] {
        new Point(width / 2, height / 5),
        new Point(width - margin - slant, height / 5),
        new Point(width - margin, height / 5 + slant),
        new Point(width - margin, height * 4 / 5),
        new Point(margin, height * 4 / 5),
        new Point(margin, height / 5 + slant),
        new Point(margin + slant, height / 5),
    }, new double[] { 2d });
    g2d.fill(poly);
    g2d.setColor(BORDER_COLOR);
    g2d.draw(poly);
    g2d.setColor(METAL_COLOR);
    for (int i = -1; i <= 1; i++) {      
      g2d.drawLine(width / 2 + terminalSpacingH * i - terminal / 2, height / 2 + terminalSpacingV * Math.abs(i) - terminalSpacingV / 2,
          width / 2 + terminalSpacingH * i + terminal / 2, height / 2 + terminalSpacingV * Math.abs(i) - terminalSpacingV / 2);
    }
  }

  @EditableProperty(name = "Body")
  public Color getBodyColor() {
    if (bodyColor == null)
      bodyColor = BODY_COLOR;
    return bodyColor;
  }

  public void setBodyColor(Color bodyColor) {
    this.bodyColor = bodyColor;
  }

  @EditableProperty(name = "Border")
  public Color getBorderColor() {
    if (borderColor == null)
      borderColor = BORDER_COLOR;
    return borderColor;
  }

  public void setBorderColor(Color borderColor) {
    this.borderColor = borderColor;
  }
  
  @Override
  public boolean canPointMoveFreely(int pointIndex) {
    return false;
  }
  
  @Override
  protected double getClipMargin() {
    // the body reaches far beyond the lugs
    return CLIP_MARGIN.convertToPixels();
  }
  
  @Deprecated
  @Override
  public Integer getFontSizeOverride() {
    return super.getFontSizeOverride();
  }

  public static enum SocketType {

    PLAIN("Plain"), FUSED("Fused"), FUSED_AND_SWITCHED("Fused and Switched");

    private final String title;

    private SocketType(String title) {
      this.title = title;
    }

    @Override
    public String toString() {
      return title;
    }
  }

  public static enum Mount {

    BOLT_ON("Bolt-On"), PUSH_FIT("Push-Fit");

    private final String title;

    private Mount(String title) {
      this.title = title;
    }

    @Override
    public String toString() {
      return title;
    }
  }

  public static enum View {

    FRONT("Front"), TOP("Top");

    private final String title;

    private View(String title) {
      this.title = title;
    }

    @Override
    public String toString() {
      return title;
    }
  }
}
