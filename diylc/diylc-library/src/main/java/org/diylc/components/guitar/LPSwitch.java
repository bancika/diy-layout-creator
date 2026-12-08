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
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.diylc.common.ObjectCache;
import org.diylc.common.Orientation;
import org.diylc.components.AbstractTransparentComponent;
import org.diylc.components.electromechanical.SwitchPositionPropertyValueSource;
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

@AiNote("Drawn from the bottom, where the solder lugs are. The first control point is the anchor at the top of the switch, not a switched terminal; with 'Orientation' DEFAULT the terminals sit in a row 1.3in below it, centred under it, 0.2in apart, or 0.1in apart with a gap in the middle when 'Middle Terminals' is Disconnected")
@AiNote("'Selected Position' is empty by default, and a switch with no selected position "
    + "connects none of its terminals in Highlight Connected Areas or in a netlist built for the "
    + "current switch state. Netlists that include switches and the Guitar Wiring Analyzer go "
    + "through every position on their own, so it need not be set for analysis")
@ComponentDescriptor(name = "LP Toggle Switch", category = "Guitar", author = "Branislav Stojkovic",
    description = "Les Paul style 3 position toggle switch", zOrder = IDIYComponent.COMPONENT,
    instanceNamePrefix = "SW")
public class LPSwitch extends AbstractTransparentComponent<String> implements ISwitch {

  private static final long serialVersionUID = 1L;

  private static Color BASE_COLOR = Color.lightGray;
  private static Color WAFER_COLOR = PHENOLIC_DARK_COLOR;

  private static Size LENGTH = new Size(1.3d, SizeUnit.in);
  private static Size BASE_LENGTH = new Size(18d, SizeUnit.mm);
  private static Size WAFER_THICKNESS = new Size(0.05d, SizeUnit.in);
  private static Size TERMINAL_SPACING_CONNECTED = new Size(0.2d, SizeUnit.in);
  private static Size TERMINAL_SPACING_DISCONNECTED = new Size(0.1d, SizeUnit.in);

  private String value = "";
  private Point2D[] controlPoints = new Point2D[] {new Point2D.Double(0, 0), new Point2D.Double(0, 0), new Point2D.Double(0, 0), new Point2D.Double(0, 0)};
  transient Shape[] body;
  private Orientation orientation = Orientation.DEFAULT;
  private MiddleTerminalConfiguration middleTerminalConfiguration;
  private Integer selectedPosition;

  public LPSwitch() {
    super();
    middleTerminalConfiguration = MiddleTerminalConfiguration.Connected;
    updateControlPoints();
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    Shape[] body = getBody();

    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    if (componentState != ComponentState.DRAGGING) {
      Composite oldComposite = applyAlpha(g2d, componentState);
      g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : WAFER_COLOR);
      g2d.fill(body[1]);
      g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : BASE_COLOR);
      g2d.fill(body[0]);
      g2d.setComposite(oldComposite);
    }

    context.getObserver().stopTracking();

    Color finalBorderColor;

    if (context.isOutlineMode()) {
      Theme theme = context.getTheme();
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : theme.getOutlineColor();
    } else {
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : WAFER_COLOR.darker();
    }

    g2d.setColor(finalBorderColor);
    g2d.draw(body[0]);

    if (context.isOutlineMode()) {
      Theme theme = context.getTheme();
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : theme.getOutlineColor();
    } else {
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : BASE_COLOR.darker();
    }

    g2d.setColor(finalBorderColor);
    g2d.draw(body[1]);

    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(3));
    g2d.setColor(METAL_COLOR);
    context.getObserver().startTracking();
    g2d.draw(body[2]);
    context.getObserver().stopTracking();
  }

  @SuppressWarnings("incomplete-switch")
  public Shape[] getBody() {
    if (body == null) {
      body = new Shape[3];

      double x = controlPoints[0].getX();
      double y = controlPoints[0].getY();
      int baseLength = (int) BASE_LENGTH.convertToPixels();
      int length = (int) LENGTH.convertToPixels();
      int waferThickness = getClosestOdd(WAFER_THICKNESS.convertToPixels());

      Rectangle2D ground =
          new Rectangle2D.Double(x - waferThickness / 2, y, waferThickness - 1, baseLength + (length - baseLength) / 2);
      body[0] = new Area(ground);

      double bodyY = y + (length - baseLength) / 2;

      Area waferArea = new Area();//new Area(new Rectangle2D.Double(x - waferThickness * 3 / 2, bodyY, waferThickness, baseLength));
      waferArea.add(new Area(new Rectangle2D.Double(x + waferThickness / 2, bodyY, waferThickness  *3, baseLength)));

      waferArea.add(new Area(new Rectangle2D.Double(x - waferThickness * 5 / 2, bodyY, waferThickness, baseLength)));
      waferArea.add(new Area(new Rectangle2D.Double(x + waferThickness * 3 / 2, bodyY, waferThickness, baseLength)));

      waferArea.add(new Area(new Rectangle2D.Double(x - waferThickness * 7 / 2, bodyY, waferThickness * 3, baseLength)));
//      waferArea.add(new Area(new Rectangle2D.Double(x + waferThickness * 5 / 2, bodyY, waferThickness, baseLength)));

      body[1] = waferArea;

      double theta = 0;
      // Rotate if needed
      if (orientation != Orientation.DEFAULT) {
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
      }


      GeneralPath terminalPath = new GeneralPath(GeneralPath.WIND_EVEN_ODD);

      if (getMiddleTerminalConfiguration() == MiddleTerminalConfiguration.Connected) {
        int terminalSpacing = (int) TERMINAL_SPACING_CONNECTED.convertToPixels();
        terminalPath.moveTo(x - waferThickness * 3 / 2, bodyY + 1);
        terminalPath.lineTo(x - waferThickness * 3 / 2, bodyY + baseLength);
        terminalPath.lineTo(x, y + length);

        terminalPath.moveTo(x + waferThickness * 3 / 2, bodyY + 1);
        terminalPath.lineTo(x + waferThickness * 3 / 2, bodyY + baseLength);
        terminalPath.lineTo(x, y + length);

        terminalPath.moveTo(x - waferThickness * 5 / 2, bodyY + 1);
        terminalPath.lineTo(x - waferThickness * 5 / 2, bodyY + baseLength);
        terminalPath.lineTo(x - terminalSpacing, y + length);

        terminalPath.moveTo(x + waferThickness * 5 / 2, bodyY + 1);
        terminalPath.lineTo(x + waferThickness * 5 / 2, bodyY + baseLength);
        terminalPath.lineTo(x + terminalSpacing, y + length);
      } else {
        int terminalSpacing = (int) TERMINAL_SPACING_DISCONNECTED.convertToPixels();
        terminalPath.moveTo(x - waferThickness * 3 / 2, bodyY + 1);
        terminalPath.lineTo(x - waferThickness * 3 / 2, bodyY + baseLength);
        terminalPath.lineTo(x- terminalSpacing, y + length);

        terminalPath.moveTo(x + waferThickness * 3 / 2, bodyY + 1);
        terminalPath.lineTo(x + waferThickness * 3 / 2, bodyY + baseLength);
        terminalPath.lineTo(x + terminalSpacing, y + length);

        terminalPath.moveTo(x - waferThickness * 5 / 2, bodyY + 1);
        terminalPath.lineTo(x - waferThickness * 5 / 2, bodyY + baseLength);
        terminalPath.lineTo(x - terminalSpacing * 2, y + length);

        terminalPath.moveTo(x + waferThickness * 5 / 2, bodyY + 1);
        terminalPath.lineTo(x + waferThickness * 5 / 2, bodyY + baseLength);
        terminalPath.lineTo(x + terminalSpacing * 2, y + length);
      }
      body[2] = terminalPath;

      // Rotate if needed
      if (theta != 0) {
        AffineTransform rotation = AffineTransform.getRotateInstance(theta, x, y);
        // Skip the last one because it's already rotated
        for (int i = 0; i < body.length; i++) {
          Shape shape = body[i];
          if (shape instanceof Area) {
            Area area = (Area) shape;
            area.transform(rotation);
          } else if (shape instanceof GeneralPath) {
            GeneralPath path = (GeneralPath) shape;
            path.transform(rotation);
          }
        }
      }
    }
    return body;
  }

  @SuppressWarnings("incomplete-switch")
  private void updateControlPoints() {

    Point2D[] newControlPoints = null;
    if (getMiddleTerminalConfiguration() == MiddleTerminalConfiguration.Connected && controlPoints.length == 5) {
      newControlPoints = new Point2D[4];
    } else if (getMiddleTerminalConfiguration() == MiddleTerminalConfiguration.Disconnected && controlPoints.length == 4) {
      newControlPoints = new Point2D[5];
      newControlPoints[4] = new Point2D.Double();
    }
    if (newControlPoints != null) {
      for (int i = 0; i < newControlPoints.length && i < controlPoints.length; i++) {
        newControlPoints[i] = controlPoints[i];
      }
      controlPoints = newControlPoints;
    }

    double x = controlPoints[0].getX();
    double y = controlPoints[0].getY();
    int length = (int) LENGTH.convertToPixels();

    if (getMiddleTerminalConfiguration() == MiddleTerminalConfiguration.Connected) {
      int terminalSpacing = (int) TERMINAL_SPACING_CONNECTED.convertToPixels();
      controlPoints[1].setLocation(x - terminalSpacing, y + length);
      controlPoints[2].setLocation(x, y + length);
      controlPoints[3].setLocation(x + terminalSpacing, y + length);
    } else {
      int terminalSpacing = (int) TERMINAL_SPACING_DISCONNECTED.convertToPixels();
      controlPoints[1].setLocation(x - terminalSpacing * 2, y + length);
      controlPoints[2].setLocation(x - terminalSpacing, y + length);
      controlPoints[3].setLocation(x + terminalSpacing, y + length);
      controlPoints[4].setLocation(x + terminalSpacing * 2, y + length);
    }

    // Rotate if needed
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
      AffineTransform rotation = AffineTransform.getRotateInstance(theta, x, y);
      for (Point2D point : controlPoints) {
        rotation.transform(point, point);
      }
    }
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.rotate(Math.PI / 4, width / 2, height / 2);
    int baseLength = 20 * width / 32;

    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(3f));
    g2d.setColor(BASE_COLOR);
    g2d.drawLine(width / 2, 0, width / 2, baseLength + (width - baseLength) / 2);
    g2d.setColor(WAFER_COLOR);
    g2d.fillRect(8 * width / 32, (width - baseLength) / 2, 16 * width / 32, baseLength);
    g2d.setColor(METAL_COLOR);
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1f));
    g2d.drawLine(width / 2 - 2, (width - baseLength) / 2, width / 2 - 2, baseLength + (width - baseLength) / 2);
    g2d.drawLine(width / 2 + 2, (width - baseLength) / 2, width / 2 + 2, baseLength + (width - baseLength) / 2);
    g2d.drawLine(width / 2 - 5, (width - baseLength) / 2, width / 2 - 5, baseLength + (width - baseLength) / 2);
    g2d.drawLine(width / 2 + 5, (width - baseLength) / 2, width / 2 + 5, baseLength + (width - baseLength) / 2);
    int dx = 2 * width / 32;
    int dy = 4 * width / 32;
    g2d.drawLine(width / 2 - 2, baseLength + (width - baseLength) / 2, width / 2 - 2 + dx, baseLength
        + (width - baseLength) / 2 + dy);
    g2d.drawLine(width / 2 + 2, baseLength + (width - baseLength) / 2, width / 2 + 2 - dx, baseLength
        + (width - baseLength) / 2 + dy);

    g2d.drawLine(width / 2 - 5, baseLength + (width - baseLength) / 2, width / 2 - 5 - dx, baseLength
        + (width - baseLength) / 2 + dy);
    g2d.drawLine(width / 2 + 5, baseLength + (width - baseLength) / 2, width / 2 + 5 + dx, baseLength
        + (width - baseLength) / 2 + dy);
  }

  @Override
  public int getControlPointCount() {
    return controlPoints.length;
  }

  @Override
  public VisibilityPolicy getControlPointVisibilityPolicy(int index) {
    return VisibilityPolicy.ALWAYS;
  }

  @Override
  public boolean isControlPointSticky(int index) {
    return true;
  }

  @Override
  public Point2D getControlPoint(int index) {
    return controlPoints[index];
  }

  @Override
  public void setControlPoint(Point2D point, int index) {
    this.controlPoints[index].setLocation(point);
    // Invalidate the body
    body = null;
  }
  
  @Override
  public boolean canPointMoveFreely(int pointIndex) {
    return false;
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
    return orientation;
  }

  public void setOrientation(Orientation orientation) {
    this.orientation = orientation;
    updateControlPoints();
    // Invalidate the body
    body = null;
  }

  @EditableProperty(name = "Middle Terminals")
  public MiddleTerminalConfiguration getMiddleTerminalConfiguration() {
    if (middleTerminalConfiguration == null) {
      middleTerminalConfiguration = MiddleTerminalConfiguration.Connected;
    }
    return middleTerminalConfiguration;
  }

  public void setMiddleTerminalConfiguration(
      MiddleTerminalConfiguration middleTerminalConfiguration) {
    this.middleTerminalConfiguration = middleTerminalConfiguration;
    updateControlPoints();
    // Invalidate the body
    body = null;
  }

  //  @Override
//  public String getControlPointNodeName(int index) {
//    // we don't want the switch to produce any nodes, it just makes connections
//    return null;
//  }
//  
  // switch stuff

  @Override
  public int getPositionCount() {    
    return 3;
  }

  @Override
  public String getPositionName(int position) {
    return switch (position) {
      case 0 -> "Treble";
      case 1 -> "Middle";
      case 2 -> "Rhythm";
      default -> null;
    };
  }

  @Override
  public boolean arePointsConnected(int index1, int index2, int position) {
    if (getMiddleTerminalConfiguration() == MiddleTerminalConfiguration.Connected) {
      return switch (position) {
        case 0 -> index1 == 1 && index2 == 2;
        case 1 -> index1 > 0 && index2 > 0 && index1 < index2;
        case 2 -> index1 == 2 && index2 == 3;
        default -> false;
      };
    } else {
      return switch (position) {
        case 0 -> index1 == 1 && index2 == 2;
        case 1 -> (index1 == 1 && index2 == 2) || (index1 == 3 && index2 == 4);
        case 2 -> index1 == 3 && index2 == 4;
        default -> false;
      };
    }
  }

  public enum MiddleTerminalConfiguration {
    Connected, Disconnected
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
