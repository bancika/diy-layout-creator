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
package org.diylc.components.guitar;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.diylc.awt.StringUtils;
import org.diylc.common.HorizontalAlignment;
import org.diylc.common.ObjectCache;
import org.diylc.common.Orientation;
import org.diylc.common.VerticalAlignment;
import org.diylc.components.AbstractTransparentComponent;
import org.diylc.components.electromechanical.SwitchPositionPropertyValueSource;
import org.diylc.components.transform.S1SwitchTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.ISwitch;
import org.diylc.core.Theme;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.DynamicEditableProperty;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("The first control point is the anchor, not a terminal, 0.05in below the centre of the 1in disc. The twelve lugs sit in four groups of three on a 4.5mm grid around the disc centre: with 'Orientation' DEFAULT lugs 2-4 run left to right 9mm above the centre, 5-7 top to bottom 9mm right of it, 8-10 left to right 9mm below it and 11-13 top to bottom 9mm left of it; the other orientations rotate this clockwise around the anchor")
@AiNote("Give the switch the same 'Orientation' as the panel potentiometer it is mounted on; the switching is not symmetric under rotation, and DEFAULT matches the pot's DEFAULT")
@AiNote("'Selected Position' is empty by default, and a switch with no selected position "
    + "connects none of its terminals in Highlight Connected Areas or in a netlist built for the "
    + "current switch state. Netlists that include switches and the Guitar Wiring Analyzer go "
    + "through every position on their own, so it need not be set for analysis")
@ComponentDescriptor(name = "S1 Switch", category = "Guitar", author = "Branislav Stojkovic",
    description = "Fender S1 4 pole pushbutton switch", zOrder = IDIYComponent.COMPONENT,
    instanceNamePrefix = "SW", enableCache = true, transformer = S1SwitchTransformer.class)
public class S1Switch extends AbstractTransparentComponent<Void> implements ISwitch {

  private static final long serialVersionUID = 1L;

  private static Size DIAMETER = new Size(1d, SizeUnit.in);
  private static Size SPACING = new Size(4.5d, SizeUnit.mm);
  private static Size PAD_DIAMETER = new Size(0.08d, SizeUnit.in);
  private static Size HOLE_DIAMETER = new Size(0.03d, SizeUnit.in);
  private static Size Y_OFFSET = new Size(-0.05d, SizeUnit.in); // Align S1 with panel potentiometer body to make it easier

  private static Color BODY_COLOR = FR4_COLOR;
  private static Color BORDER_COLOR = BODY_COLOR.darker();
  private static Color PAD_COLOR = COPPER_COLOR;
  public static Color HOLE_COLOR = Color.white;
  public static Color LABEL_COLOR = Color.white;
  public static Color LINE_COLOR = Color.white;

  protected Point2D[] controlPoints = new Point2D[] {
      new Point2D.Double(0, 0) };
  
  transient protected Shape body;
  
  private boolean showMarkers = true;
  private Orientation orientation = Orientation.DEFAULT;
  private Integer selectedPosition;

  public S1Switch() {
    super();
    updateControlPoints();
  }

  private void updateControlPoints() {
    Point2D firstPoint = controlPoints[0];
    double spacing = SPACING.convertToPixels();
    
    double yOffset = Y_OFFSET.convertToPixels();
    
    controlPoints = new Point2D[13];
    
    controlPoints[0] = firstPoint;
    
    controlPoints[1] = new Point2D.Double(firstPoint.getX() - spacing, firstPoint.getY() - 2 * spacing + yOffset);
    controlPoints[2] = new Point2D.Double(firstPoint.getX(), firstPoint.getY() - 2 * spacing + yOffset);
    controlPoints[3] = new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() - 2 * spacing + yOffset);
    
    controlPoints[4] = new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() - spacing + yOffset);
    controlPoints[5] = new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + yOffset);
    controlPoints[6] = new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + spacing + yOffset);
    
    controlPoints[7] = new Point2D.Double(firstPoint.getX() - spacing, firstPoint.getY() + 2 * spacing + yOffset);
    controlPoints[8] = new Point2D.Double(firstPoint.getX(), firstPoint.getY() + 2 * spacing + yOffset);
    controlPoints[9] = new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + 2 * spacing + yOffset);
    
    controlPoints[10] = new Point2D.Double(firstPoint.getX() - 2 * spacing, firstPoint.getY() - spacing + yOffset);
    controlPoints[11] = new Point2D.Double(firstPoint.getX() - 2 * spacing, firstPoint.getY() + yOffset);
    controlPoints[12] = new Point2D.Double(firstPoint.getX() - 2 * spacing, firstPoint.getY() + spacing + yOffset);

    if (getOrientation() != Orientation.DEFAULT) {
      AffineTransform rotation = AffineTransform.getRotateInstance(getOrientation().toRadians(),
          firstPoint.getX(), firstPoint.getY());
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
    return index > 0;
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
    
    body = null;
  }

  @Override
  public Void getValue() {
    return null;
  }

  @Override
  public void setValue(Void value) {    
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    if (checkPointsClipped(g2d.getClip())) {
      return;
    }
    Shape body = getBody();
    Theme theme = context.getTheme();
    // Draw body if available.
    if (body != null) {
      Composite oldComposite = applyAlpha(g2d, componentState);
      g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : BODY_COLOR);
      g2d.fill(body);
      context.getObserver().stopTracking();
      g2d.setComposite(oldComposite);
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
      Color finalBorderColor;
      if (context.isOutlineMode()) {
        finalBorderColor =
            componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
                : theme.getOutlineColor();
      } else {
        finalBorderColor =
            componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
                : BORDER_COLOR;
      }
      g2d.setColor(finalBorderColor);
      g2d.draw(body);
    }
    // Do not track these changes because the whole switch has been tracked
    // so far.
    context.getObserver().stopTracking();
    // Draw lugs.
    
    int padDiameter = getClosestOdd((int) PAD_DIAMETER.convertToPixels());
    int holeDiameter = getClosestOdd((int) HOLE_DIAMETER.convertToPixels());
    AffineTransform markerRotation = AffineTransform.getRotateInstance(getOrientation().toRadians());
    
    for (int i = 1; i < controlPoints.length; i++) {
      Point2D p = controlPoints[i];
      if (context.isOutlineMode()) {
        g2d.setColor(theme.getOutlineColor());
        g2d.drawOval((int) Math.round(p.getX() - padDiameter / 2), (int) Math.round(p.getY() - padDiameter / 2), padDiameter, padDiameter);
      } else {
        g2d.setColor(PAD_COLOR);
        context.getObserver().startTrackingContinuityArea(true);
        g2d.fillOval((int) Math.round(p.getX() - padDiameter / 2), (int) Math.round(p.getY() - padDiameter / 2), padDiameter, padDiameter);
        context.getObserver().stopTrackingContinuityArea();
        g2d.setColor(PAD_COLOR.darker());
        g2d.drawOval((int) Math.round(p.getX() - padDiameter / 2), (int) Math.round(p.getY() - padDiameter / 2), padDiameter, padDiameter);
        g2d.setColor(HOLE_COLOR);
        g2d.fillOval((int) Math.round(p.getX() - holeDiameter / 2), (int) Math.round(p.getY() - holeDiameter / 2), holeDiameter, holeDiameter);
      }
      
      if (!showMarkers || i % 3 == 2) {
        continue;
      }
      
      double dy = 0;
      if (i % 3 == 1) {
        dy = 1;
      } else if (i % 3 == 0) {
        dy = -1;
      }
      
      Stroke stroke = g2d.getStroke();
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(2f));
      g2d.setColor(LINE_COLOR);
      Point2D start = markerRotation.deltaTransform(
          new Point2D.Double(-padDiameter / 3, dy * padDiameter * 4 / 5), null);
      Point2D end = markerRotation.deltaTransform(
          new Point2D.Double(padDiameter / 3, dy * padDiameter * 4 / 5), null);
      g2d.drawLine((int) Math.round(p.getX() + start.getX()), (int) Math.round(p.getY() + start.getY()),
          (int) Math.round(p.getX() + end.getX()), (int) Math.round(p.getY() + end.getY()));
      g2d.setStroke(stroke);
    }
    
    Point2D center = getBodyCenter();
    
    g2d.setFont(g2d.getFont().deriveFont(1.5f * g2d.getFont().getSize()));
    
    g2d.setColor(LABEL_COLOR);
    StringUtils.drawCenteredText(g2d, getName(), center.getX(), center.getY(),
        HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
  }

  public Shape getBody() {
    if (body == null) {
      int diameter = getClosestOdd(DIAMETER.convertToPixels());
      Point2D center = getBodyCenter();
      body = new Ellipse2D.Double(center.getX() - diameter / 2, center.getY() - diameter / 2,
          diameter, diameter);
    }
    return body;
  }

  private Point2D getBodyCenter() {
    Point2D center = new Point2D.Double(controlPoints[0].getX(),
        controlPoints[0].getY() + Y_OFFSET.convertToPixels());
    AffineTransform.getRotateInstance(getOrientation().toRadians(), controlPoints[0].getX(),
        controlPoints[0].getY()).transform(center, center);
    return center;
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int circleSize = 5 * width / 32;
    int holeSize = 1;
    g2d.setColor(BODY_COLOR);
    g2d.fillOval(0, 0, width * 2, width * 2);
    g2d.setColor(BORDER_COLOR);
    g2d.drawOval(0, 0, width * 2, width * 2);
    for (int i = 1; i <= 2; i++) {
      g2d.setColor(PAD_COLOR);
      g2d.fillOval(width / 3 - circleSize / 2, i * height / 4 + height / 2 - circleSize / 2 - 2, circleSize, circleSize);
      g2d.fillOval(i * width / 4 + width / 2 - circleSize / 2 - 2, height / 3 - circleSize / 2, circleSize, circleSize);
      g2d.setColor(HOLE_COLOR);
      g2d.fillOval(width / 3 - holeSize / 2, i * height / 4 + height / 2 - holeSize / 2 - 2, holeSize, holeSize);
      g2d.fillOval(i * width / 4 + width / 2 - holeSize / 2 - 2, height / 3 - holeSize / 2, holeSize, holeSize);
    }
    
    g2d.setColor(LABEL_COLOR);
    g2d.setFont(g2d.getFont().deriveFont(g2d.getFont().getSize2D() * 0.8f));
    StringUtils.drawCenteredText(g2d, "S1", width - 2, height - 4, HorizontalAlignment.RIGHT, VerticalAlignment.TOP);
    
    g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.CLEAR));
    g2d.drawLine(0, height - 1, width, height - 1);
    g2d.drawLine(width - 1, 0, width - 1, height - 1);
  }

  @Override
  public boolean canPointMoveFreely(int pointIndex) {
    return false;
  }

  @Override
  public int getPositionCount() {    
    return 2;
  }

  @Override
  public String getPositionName(int position) {    
    if (position == 0) {
      return "Down";
    }
    return "Up";
  }
  
  @EditableProperty(name = "Markers")
  public boolean getShowMarkers() {
    return showMarkers;
  }
  
  public void setShowMarkers(boolean showMarkers) {
    this.showMarkers = showMarkers;
  }

  // the switching matrix is not symmetric under rotation, so the switch has to follow the
  // orientation of the potentiometer it is mounted on; the default matches the default
  // potentiometer orientation, with the lugs pointing down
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
    body = null;
  }

  @Override
  public boolean arePointsConnected(int index1, int index2, int position) {
    if ((index1 == 1 && index2 == 2 && position == 0)
        || (index1 == 4 && index2 == 5 && position == 0)
        || (index1 == 7 && index2 == 8 && position == 0)
        || (index1 == 10 && index2 == 11 && position == 0)) {
      return true;
    }
    
    if ((index1 == 2 && index2 == 3 && position == 1)
        || (index1 == 5 && index2 == 6 && position == 1)
        || (index1 == 8 && index2 == 9 && position == 1)
        || (index1 == 11 && index2 == 12 && position == 1)) {
      return true;
    }
    
    return false;
  }
  
  @Override
  public Rectangle2D getCachingBounds() {
    int margin = 20;
    Rectangle2D bounds = getBody().getBounds2D();
    return new Rectangle2D.Double(bounds.getX() - margin, bounds.getY() - margin, bounds.getWidth() + 2 * margin, bounds.getHeight() + 2 * margin);
  }

  @DynamicEditableProperty(source = SwitchPositionPropertyValueSource.class)
  @EditableProperty(name = "Selected Position")
  @Override
  public Integer getSelectedPosition() {
    return selectedPosition;
  }

  @Override
  public void setSelectedPosition(Integer selectedPosition) {
    this.selectedPosition = selectedPosition;
  }
}
