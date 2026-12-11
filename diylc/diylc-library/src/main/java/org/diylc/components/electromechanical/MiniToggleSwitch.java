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
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;


import org.diylc.awt.StringUtils;
import org.diylc.common.*;
import org.diylc.components.AbstractTransparentComponent;
import org.diylc.components.guitar.ToggleSwitchPositionPropertyValueSource;
import org.diylc.components.transform.MiniToggleSwitchTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IBoardSideComponent;
import org.diylc.core.IDIYComponent;
import org.diylc.core.ILayeredComponent;
import org.diylc.core.ISwitch;
import org.diylc.core.Theme;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.DynamicEditableProperty;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.PositiveNonZeroMeasureValidator;
import org.diylc.core.gerber.IGerberComponentSimple;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;
import org.diylc.utils.SwitchUtils;

@AiNote("The first control point is the anchor; with 'Orientation' VERTICAL each pole is a column of three lugs (two for SPST) running down from it 'Spacing' apart, and further poles sit 'Spacing' apart to the right. HORIZONTAL turns this 90 degrees counterclockwise around the anchor, so each pole runs to the right and further poles stack upward")
@AiNote("In each pole the middle lug is the common. 'Selected Position' 0 (ON1) joins it to the "
    + "first lug and 1 (ON2) to the last; the On/Off/On (_off) types put OFF at 1, which joins "
    + "nothing, and ON2 at 2. SPST closes only at 0 (ON1); its position 1, named ON2, is open. "
    + "None (null, the default) connects nothing in a netlist that leaves switches out")
@ComponentDescriptor(name = "Mini Toggle Switch", category = "Electro-Mechanical", author = "Branislav Stojkovic",
    description = "Panel mounted mini toggle switch", zOrder = IDIYComponent.COMPONENT,
    instanceNamePrefix = "SW", enableCache = true, transformer = MiniToggleSwitchTransformer.class)
public class MiniToggleSwitch extends AbstractTransparentComponent<ToggleSwitchType>
    implements ISwitch, ILayeredComponent, IGerberComponentSimple, IBoardSideComponent {

  private static final long serialVersionUID = 1L;

  private static Size SPACING = new Size(0.2d, SizeUnit.in);
  private static Size MARGIN = new Size(0.08d, SizeUnit.in);
  private static Size CIRCLE_SIZE = new Size(0.09d, SizeUnit.in);
  private static Size LUG_WIDTH = new Size(0.060d, SizeUnit.in);
  private static Size LUG_THICKNESS = new Size(0.02d, SizeUnit.in);
  private static Size MARKER_OFFSET = new Size(0.07d, SizeUnit.in);

  private static Color BODY_COLOR = Color.decode("#3299CC");
  private static Color BORDER_COLOR = BODY_COLOR.darker();
  private static Color CIRCLE_COLOR = Color.decode("#287ba4");
  private static Color TERMINAL_COLOR = LIGHT_METAL_COLOR;
  private static Color MARKER_COLOR = LIGHT_METAL_COLOR;


  protected Point2D[] controlPoints = new Point2D[] {new Point2D.Double(0, 0)};
  transient protected Shape body;
  protected ToggleSwitchType switchType = ToggleSwitchType.DPDT;
  private OrientationHV orientation = OrientationHV.VERTICAL;
  private Boolean stacked;
  private Size spacing = SPACING;

  private Color bodyColor = BODY_COLOR;
  private Color borderColor = BORDER_COLOR;
  private Color terminalPadColor = CIRCLE_COLOR;
  private Color terminalColor = TERMINAL_COLOR;

  private Integer selectedPosition;
  private Boolean showMarkers;
  
  @Deprecated
  protected String name;
  private PCBLayer boardSide;

  public MiniToggleSwitch() {
    super();
    updateControlPoints();
  }

  private void updateControlPoints() {
    Point2D firstPoint = controlPoints[0];
    int spacing = (int) getSpacing().convertToPixels();
    switch (switchType) {
      case SPST:
        controlPoints = new Point2D[] {firstPoint, new Point2D.Double(firstPoint.getX(), firstPoint.getY() + spacing)};
        break;
      case SPDT:
      case SPDT_off:
        controlPoints =
            new Point2D[] {firstPoint, new Point2D.Double(firstPoint.getX(), firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX(), firstPoint.getY() + 2 * spacing)};
        break;
      case DPDT:
      case DPDT_off:
      case DPDT_ononon_1:
      case DPDT_ononon_2:
        controlPoints =
            new Point2D[] {firstPoint, new Point2D.Double(firstPoint.getX(), firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX(), firstPoint.getY() + 2 * spacing), 
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + 2 * spacing)};
        break;
      case _3PDT:
      case _3PDT_off:
        controlPoints =
            new Point2D[] {firstPoint, new Point2D.Double(firstPoint.getX(), firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX(), firstPoint.getY() + 2 * spacing), 
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + 2 * spacing),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + 2 * spacing)};
        break;
      case _4PDT:
      case _4PDT_off:
      case _4PDT_ononon_1:
      case _4PDT_ononon_2:
        controlPoints =
            new Point2D[] {firstPoint, new Point2D.Double(firstPoint.getX(), firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX(), firstPoint.getY() + 2 * spacing), 
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + 2 * spacing),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + 2 * spacing),
                new Point2D.Double(firstPoint.getX() + 3 * spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + 3 * spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + 3 * spacing, firstPoint.getY() + 2 * spacing)};
        break;
      case _5PDT:
      case _5PDT_off:
        controlPoints =
            new Point2D[] {firstPoint, new Point2D.Double(firstPoint.getX(), firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX(), firstPoint.getY() + 2 * spacing), 
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + spacing, firstPoint.getY() + 2 * spacing),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + 2 * spacing, firstPoint.getY() + 2 * spacing),
                new Point2D.Double(firstPoint.getX() + 3 * spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + 3 * spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + 3 * spacing, firstPoint.getY() + 2 * spacing),
                new Point2D.Double(firstPoint.getX() + 4 * spacing, firstPoint.getY()),
                new Point2D.Double(firstPoint.getX() + 4 * spacing, firstPoint.getY() + spacing),
                new Point2D.Double(firstPoint.getX() + 4 * spacing, firstPoint.getY() + 2 * spacing)};
        break;
      case _6PDT:
      case _6PDT_off:
        controlPoints = new Point2D[18];
        for (int i = 0; i < controlPoints.length; i++) {
          controlPoints[i] = new Point2D.Double(
                  firstPoint.getX() + (i / 3) * spacing,
                  firstPoint.getY() + (i % 3) * spacing);
        }
        break;
    }
    if (isStackedOrientation() && switchType != ToggleSwitchType.SPST) {
      int poleCount = controlPoints.length / 3;
      int columns = poleCount % 2 == 0 ? 2 : 1;

      for (int i = 0; i < controlPoints.length; i++) {
        int pole = i / 3;
        int terminal = i % 3;
        int column = pole % columns;
        int row = (pole / columns) * 3 + terminal;

        controlPoints[i] = new Point2D.Double(
                firstPoint.getX() + column * spacing,
                firstPoint.getY() + row * spacing);
      }
    }
    AffineTransform xform = AffineTransform.getRotateInstance(-Math.PI / 2, firstPoint.getX(), firstPoint.getY());
    if (isHorizontalOrientation()) {
      for (int i = 1; i < controlPoints.length; i++) {
        xform.transform(controlPoints[i], controlPoints[i]);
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

  @EditableProperty(defaultable = false)
  @Override
  public String getName() {
    if (super.name == null || super.name.trim().isEmpty()) {
      super.name = name;
      name = null;
    }    
    return super.name;
  }

  @Override
  public void setName(String name) {
    super.name = name;
    this.name = null;
  }

  @EditableProperty(name = "Type")
  @Override
  public ToggleSwitchType getValue() {
    return switchType;
  }

  @Override
  public void setValue(ToggleSwitchType value) {
    this.switchType = value;
    updateControlPoints();
    // Reset body shape.
    body = null;
  }

  @EditableProperty
  public MiniToggleSwitchOrientation getOrientation() {
    boolean horizontal = orientation == OrientationHV.HORIZONTAL;

    if (Boolean.TRUE.equals(stacked)) {
      return horizontal
              ? MiniToggleSwitchOrientation.STACKED_HORIZONTAL
              : MiniToggleSwitchOrientation.STACKED_VERTICAL;
    }

    return horizontal
            ? MiniToggleSwitchOrientation.HORIZONTAL
            : MiniToggleSwitchOrientation.VERTICAL;
  }

  public void setOrientation(MiniToggleSwitchOrientation value) {
    boolean horizontal =
            value == MiniToggleSwitchOrientation.HORIZONTAL
                    || value == MiniToggleSwitchOrientation.STACKED_HORIZONTAL;

    this.orientation = horizontal
            ? OrientationHV.HORIZONTAL
            : OrientationHV.VERTICAL;

    this.stacked =
            value == MiniToggleSwitchOrientation.STACKED_VERTICAL
                    || value == MiniToggleSwitchOrientation.STACKED_HORIZONTAL;

    updateControlPoints();
    body = null;
  }

  private boolean isHorizontalOrientation() {
    return orientation == OrientationHV.HORIZONTAL;
  }

  private boolean isStackedOrientation() {
    return Boolean.TRUE.equals(stacked);
  }

  @EditableProperty(validatorClass = PositiveNonZeroMeasureValidator.class)
  public Size getSpacing() {
    if (spacing == null) {
      spacing = SPACING;
    }
    return spacing;
  }

  public void setSpacing(Size spacing) {
    this.spacing = spacing;
    updateControlPoints();
    // Reset body shape.
    body = null;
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
      g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : getBodyColor());
      g2d.fill(body);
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
                : getBorderColor();
      }
      g2d.setColor(finalBorderColor);
      g2d.draw(body);
    }
    // Do not track these changes because the whole switch has been tracked
    // so far.
    context.getObserver().stopTracking();
    // Draw lugs.
    int circleDiameter = getClosestOdd((int) CIRCLE_SIZE.convertToPixels());
    
    int lugWidth;
    int lugHeight;
    
    if (isHorizontalOrientation()) {
      lugHeight = getClosestOdd((int) LUG_WIDTH.convertToPixels());
      lugWidth = getClosestOdd((int) LUG_THICKNESS.convertToPixels());
    } else {
      lugWidth = getClosestOdd((int) LUG_WIDTH.convertToPixels());
      lugHeight = getClosestOdd((int) LUG_THICKNESS.convertToPixels());  
    }

    for (int i = 0; i < controlPoints.length; i++) {
      Point2D p = controlPoints[i];
      if (context.isOutlineMode()) {
//        g2d.setColor(Constants.TRANSPARENT_COLOR);
//        drawingObserver.startTrackingContinuityArea(true);
//        g2d.fillRect((int) Math.round(p.getX() - lugWidth / 2), (int) Math.round(p.getY() - lugHeight / 2), lugWidth, lugHeight);
//        drawingObserver.stopTrackingContinuityArea();
        
        g2d.setColor(theme.getOutlineColor());
        g2d.drawRect((int) Math.round(p.getX() - lugWidth / 2d), (int) Math.round(p.getY() - lugHeight / 2d), lugWidth, lugHeight);
      } else {
        g2d.setColor(getTerminalPadColor().darker());

        g2d.drawOval((int) Math.round(p.getX() - circleDiameter / 2d), (int) Math.round(p.getY() - circleDiameter / 2d), circleDiameter, circleDiameter);

        g2d.setColor(getTerminalPadColor());
        g2d.fillOval((int) Math.round(p.getX() - circleDiameter / 2d), (int) Math.round(p.getY() - circleDiameter / 2d), circleDiameter, circleDiameter);
        g2d.setColor(getTerminalColor());
//        drawingObserver.startTrackingContinuityArea(true);
        g2d.fillRect((int) Math.round(p.getX() - lugWidth / 2d), (int) Math.round(p.getY() - lugHeight / 2d), lugWidth, lugHeight);
//        drawingObserver.stopTrackingContinuityArea();
      }
    }

    if (getShowMarkers()) {
      String[] markers =
          SwitchUtils.getSwitchingMarkers(this, getControlPointCount(), false);

      g2d.setColor(MARKER_COLOR);

      double offset = MARKER_OFFSET.convertToPixels();
      for (int i = 0; i < getControlPointCount(); i++) {
        if (markers[i] == null)
          continue;

        Point2D p = getControlPoint(i);
        Point2D labelPoint = new Point2D.Double(offset, 0);

        AffineTransform tx = null;
        if (isHorizontalOrientation()) {
          tx = AffineTransform.getRotateInstance(-Math.PI / 2, 0, 0);
        }
        if (tx != null) {
          tx.transform(labelPoint, labelPoint);
        }
        StringUtils.drawCenteredText(g2d, markers[i], p.getX() + labelPoint.getX(), p.getY() + labelPoint.getY(),
            HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      }
    }
  }

  public Shape getBody() {
    if (body == null) {
      double minX = Double.POSITIVE_INFINITY;
      double minY = Double.POSITIVE_INFINITY;
      double maxX = Double.NEGATIVE_INFINITY;
      double maxY = Double.NEGATIVE_INFINITY;

      for (Point2D point : controlPoints) {
        minX = Math.min(minX, point.getX());
        minY = Math.min(minY, point.getY());
        maxX = Math.max(maxX, point.getX());
        maxY = Math.max(maxY, point.getY());
      }

      int margin = (int) MARGIN.convertToPixels();
      body = new RoundRectangle2D.Double(
              minX - margin,
              minY - margin,
              maxX - minX + 2 * margin,
              maxY - minY + 2 * margin,
              margin,
              margin);
    }
    return body;
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int circleSize = 5 * width / 32;
    g2d.setColor(BODY_COLOR);
    g2d.fillRoundRect(width / 4, 1, width / 2, height - 2, circleSize, circleSize);
    g2d.setColor(BORDER_COLOR);
    g2d.drawRoundRect(width / 4, 1, width / 2, height - 2, circleSize, circleSize);
    for (int i = 1; i <= 3; i++) {
      g2d.setColor(LIGHT_METAL_COLOR);
      g2d.fillOval(width / 2 - circleSize / 2, i * height / 4 - 3, circleSize, circleSize);
      g2d.setColor(METAL_COLOR);
      g2d.drawLine(width / 2 - circleSize / 2 + 1, i * height / 4 - 1, width / 2 + circleSize / 2 - 1, i * height / 4
          - 1);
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

  @EditableProperty(name = "Pad")
  public Color getTerminalPadColor() {
    if (terminalPadColor == null) {
      terminalPadColor = CIRCLE_COLOR;
    }
    return terminalPadColor;
  }

  public void setTerminalPadColor(Color terminalPadColor) {
    this.terminalPadColor = terminalPadColor;
  }

  @EditableProperty(name = "Terminal")
  public Color getTerminalColor() {
    if (terminalColor == null) {
      terminalColor = TERMINAL_COLOR;
    }
    return terminalColor;
  }

  public void setTerminalColor(Color terminalColor) {
    this.terminalColor = terminalColor;
  }

  // switch stuff
//  
//  @Override
//  public String getControlPointNodeName(int index) {
//    // we don't want the switch to produce any nodes, it just makes connections
//    return null;
//  }
  
  @Override
  public boolean canPointMoveFreely(int pointIndex) {
    return false;
  }

  @Override
  public int getPositionCount() {
    return switchType.getPositionCount();
  }

  @Override
  public String getPositionName(int position) {
    int pos = position;
    if (switchType.name().endsWith("_off")) {
      int midPosition = (getPositionCount() - 1) / 2;
      if (position == midPosition) {
        return "OFF";
      } else if (position > midPosition) {
        --pos;
      }
    }
    return "ON" + Integer.toString(pos + 1);
  }

  @DynamicEditableProperty(source = ToggleSwitchPositionPropertyValueSource.class)
  @EditableProperty(name = "Selected Position")
  @Override
  public Integer getSelectedPosition() {
    return selectedPosition;
  }

  public void setSelectedPosition(Integer selectedPosition) {
    this.selectedPosition = selectedPosition;
  }

  @EditableProperty(name = "Markers")
  public Boolean getShowMarkers() {
    if (showMarkers == null) {
      showMarkers = false;
    }
    return showMarkers;
  }

  public void setShowMarkers(Boolean showMarkers) {
    this.showMarkers = showMarkers;
  }

  @Override
  public boolean arePointsConnected(int index1, int index2, int position) {
    if (index1 >= index2)
      return false;

    switch (switchType) {
      case SPST:
        return position == 0;
      case SPDT:        
      case DPDT:
      case _3PDT:
      case _4PDT:
      case _5PDT:
      case _6PDT:
        return (index2 - index1) < 3 && index1 % 3 == position && index2 % 3 == position + 1;
      case SPDT_off:        
      case DPDT_off:
      case _3PDT_off:
      case _4PDT_off:
      case _5PDT_off:
      case _6PDT_off:
        if (position == 1)
          return false;
        if (position == 2)
          position = 1;
        return (index2 - index1) < 3 && index1 % 3 == position && index2 % 3 == position + 1;
      case DPDT_ononon_1:
        switch (position) {
          case 0:
            return (index1 == 0 && index2 == 1) || (index1 == 3 && index2 == 4);
          case 1:
            return (index1 == 0 && index2 == 1) || (index1 == 4 && index2 == 5);
          case 2:
            return (index1 == 1 && index2 == 2) || (index1 == 4 && index2 == 5);
          default: return false;
        }
      case DPDT_ononon_2:
        switch (position) {
          case 0:
            return (index1 == 0 && index2 == 1) || (index1 == 3 && index2 == 4);
          case 1:
            return (index1 == 1 && index2 == 2) || (index1 == 3 && index2 == 4);
          case 2:
            return (index1 == 1 && index2 == 2) || (index1 == 4 && index2 == 5);
          default: return false;
        }
      case _4PDT_ononon_1:
        switch (position) {
          case 0:
            return (index1 == 0 && index2 == 1) || (index1 == 3 && index2 == 4) || (index1 == 6 && index2 == 7) || (index1 == 9 && index2 == 10);
          case 1:
            return (index1 == 0 && index2 == 1) || (index1 == 4 && index2 == 5) || (index1 == 6 && index2 == 7) || (index1 == 10 && index2 == 11);
          case 2:
            return (index1 == 1 && index2 == 2) || (index1 == 4 && index2 == 5) || (index1 == 7 && index2 == 8) || (index1 == 10 && index2 == 11);
          default: return false;
        }
      case _4PDT_ononon_2:
        switch (position) {
          case 0:
            return (index1 == 0 && index2 == 1) || (index1 == 3 && index2 == 4) || (index1 == 6 && index2 == 7) || (index1 == 9 && index2 == 10);
          case 1:
            return (index1 == 1 && index2 == 2) || (index1 == 3 && index2 == 4) || (index1 == 7 && index2 == 8) || (index1 == 9 && index2 == 10);
          case 2:
            return (index1 == 1 && index2 == 2) || (index1 == 4 && index2 == 5) || (index1 == 7 && index2 == 8) || (index1 == 10 && index2 == 11);
          default: return false;
        }
    }
    return false;
  }
  
  @Override
  public Rectangle2D getCachingBounds() {
    int margin = 20;
    Rectangle2D bounds = getBody().getBounds2D();
    return new Rectangle2D.Double(bounds.getX() - margin, bounds.getY() - margin, bounds.getWidth() + 2 * margin, bounds.getHeight() + 2 * margin);
  }
  
  @Override
  public int getLayerId() {   
    return hashCode();
  }

  @EditableProperty(name = "Board Side")
  @Override
  public PCBLayer getBoardSide() {
    return boardSide == null ? PCBLayer._2 : boardSide;
  }

  @Override
  public void setBoardSide(PCBLayer boardSide) {
    this.boardSide = boardSide;
  }
}
