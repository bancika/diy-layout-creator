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
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.diylc.awt.StringUtils;
import org.diylc.common.HorizontalAlignment;
import org.diylc.common.ObjectCache;
import org.diylc.common.Orientation;
import org.diylc.common.PCBLayer;
import org.diylc.common.VerticalAlignment;
import org.diylc.components.AbstractMultiPartComponent;
import org.diylc.components.transform.CliffJackTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IBoardSideComponent;
import org.diylc.core.IDIYComponent;
import org.diylc.core.Theme;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.gerber.IGerberComponentSimple;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("The first control point is a corner lug; with 'Orientation' DEFAULT the lugs sit on the corners of a 0.6in square to the right of and below it, Tip Switch and Tip down the left side and Sleeve Switch and Sleeve down the right, and STEREO adds Ring Switch and Ring midway along the top and bottom edges. The body is centred on the square with its threaded nose pointing right, and the other orientations rotate all of this clockwise around the first lug")
@AiNote("Tip Switch, Ring Switch and Sleeve Switch are separate terminals: the jack's internal "
    + "switch is not modelled, so the netlist never joins a switch lug to its contact, with or "
    + "without a plug")
@ComponentDescriptor(name = "Cliff 1/4\" Jack", category = "Electro-Mechanical", author = "Branislav Stojkovic",
    description = "Cliff-style closed panel mount 1/4\" phono jack",
    zOrder = IDIYComponent.COMPONENT, instanceNamePrefix = "J", transformer = CliffJackTransformer.class,
    enableCache = true)
public class CliffJack1_4 extends AbstractMultiPartComponent<JackType>
    implements IGerberComponentSimple, IBoardSideComponent {

  private static final long serialVersionUID = 1L;

  private static Size SPACING = new Size(0.3d, SizeUnit.in);
  private static Size PIN_WIDTH = new Size(0.1d, SizeUnit.in);
  private static Size PIN_THICKNESS = new Size(0.02d, SizeUnit.in);
  private static Color BODY_COLOR = Color.decode("#666666");
  private static Color NUT_COLOR = Color.decode("#999999");
  private static Color BORDER_COLOR = Color.black;
  private static Color LABEL_COLOR = Color.white;
  private static Size BODY_WIDTH = new Size(3 / 4d, SizeUnit.in);
  private static Size BODY_LENGTH = new Size(0.9d, SizeUnit.in);
  private static Size TAIL_LENGTH = new Size(0.1d, SizeUnit.in);

  private Point2D[] controlPoints = new Point2D[] {new Point2D.Double(0, 0)};
  private JackType type = JackType.MONO;
  private Orientation orientation = Orientation.DEFAULT;
  transient private Area[] body;
  @SuppressWarnings("unused")
  @Deprecated
  private transient String value = "";
  private PCBLayer boardSide;

  public CliffJack1_4() {
    super();
    updateControlPoints();
  }

  private void updateControlPoints() {
    // invalidate body shape
    body = null;
    double x = controlPoints[0].getX();
    double y = controlPoints[0].getY();
    int spacing = (int) SPACING.convertToPixels();
    controlPoints = new Point2D[type == JackType.STEREO ? 6 : 4];

    controlPoints[0] = new Point2D.Double(x, y);
    controlPoints[1] = new Point2D.Double(x, y + 2 * spacing);
    controlPoints[2] = new Point2D.Double(x + 2 * spacing, y);
    controlPoints[3] = new Point2D.Double(x + 2 * spacing, y + 2 * spacing);
    if (type == JackType.STEREO) {
      controlPoints[4] = new Point2D.Double(x + spacing, y);
      controlPoints[5] = new Point2D.Double(x + spacing, y + 2 * spacing);
    }

    // Apply rotation if necessary
    double angle = getAngle();
    if (angle != 0) {
      AffineTransform rotation = AffineTransform.getRotateInstance(angle, x, y);
      for (int i = 1; i < controlPoints.length; i++) {
        rotation.transform(controlPoints[i], controlPoints[i]);
      }
    }
  }

  private double getAngle() {
    // Apply rotation if necessary
    double angle;
    switch (orientation) {
      case _90:
        angle = Math.PI / 2;
        break;
      case _180:
        angle = Math.PI;
        break;
      case _270:
        angle = Math.PI * 3 / 2;
        break;
      default:
        angle = 0;
    }

    return angle;
  }

  public Area[] getBody() {
    if (body == null) {
      body = new Area[5];

      // Create body.
      int bodyLength = (int) BODY_LENGTH.convertToPixels();
      int bodyWidth = (int) BODY_WIDTH.convertToPixels();
      double centerX = (controlPoints[0].getX() + controlPoints[3].getX()) / 2;
      double centerY = (controlPoints[0].getY() + controlPoints[3].getY()) / 2;
      body[0] = new Area(new Rectangle2D.Double(centerX - bodyLength / 2, centerY - bodyWidth / 2, bodyLength, bodyWidth));

      int tailLength = (int) TAIL_LENGTH.convertToPixels();
      body[1] = new Area(new RoundRectangle2D.Double(centerX - bodyLength / 2 - tailLength, centerY - bodyWidth / 4, tailLength * 2,
              bodyWidth / 2, tailLength, tailLength));
      Area tailArea = new Area(body[1]);
      tailArea.subtract(new Area(body[0]));
      body[1] = tailArea;

      body[2] = new Area(new Rectangle2D.Double(centerX + bodyLength / 2, centerY - bodyWidth / 4, tailLength, bodyWidth / 2));

      body[3] = new Area(new Rectangle2D.Double(centerX + bodyLength / 2 + tailLength, centerY - bodyWidth / 4, tailLength, bodyWidth / 2));
      tailArea = new Area(body[3]);
      int radius = bodyLength / 2 + tailLength * 2;
      tailArea.intersect(new Area(new Ellipse2D.Double(centerX - radius, centerY - radius, radius * 2, radius * 2)));
      body[3] = tailArea;

      // Apply rotation if necessary
      double angle = getAngle();
      if (angle != 0) {
        AffineTransform rotation = AffineTransform.getRotateInstance(angle, centerX, centerY);
        for (int i = 0; i < body.length; i++) {
          if (body[i] != null) {
            Area area = new Area(body[i]);
            area.transform(rotation);
            body[i] = area;
          }
        }
      }

      // Create pins.
      Area pins = new Area();

      int pinWidth = (int) PIN_WIDTH.convertToPixels();
      int pinThickness = (int) PIN_THICKNESS.convertToPixels();
      for (int i = 0; i < getControlPointCount(); i++) {
        Point2D point = getControlPoint(i);
        Rectangle2D pin;
        if (orientation == Orientation.DEFAULT || orientation == Orientation._180) {
          pin = new Rectangle2D.Double(point.getX() - pinWidth / 2, point.getY() - pinThickness / 2, pinWidth, pinThickness);
        } else {
          pin = new Rectangle2D.Double(point.getX() - pinThickness / 2, point.getY() - pinWidth / 2, pinThickness, pinWidth);
        }
        pins.add(new Area(pin));
      }

      body[4] = pins;
    }
    return body;
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    Shape[] body = getBody();

    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
//    if (componentState != ComponentState.DRAGGING) {
      Composite oldComposite = applyAlpha(g2d, componentState);
      g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : BODY_COLOR);
      for (int i = 0; i < body.length - 1; i++) {
        // Nut is brighter colored.
        if (i == body.length - 2)
          g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : NUT_COLOR);
        g2d.fill(body[i]);
      }
      g2d.setComposite(oldComposite);
//    }

    Color finalBorderColor;
    Theme theme = context.getTheme();
    if (context.isOutlineMode()) {
      finalBorderColor = theme.getOutlineColor();
    } else {
      finalBorderColor = BORDER_COLOR;
    }
    
    context.getObserver().stopTracking();

    g2d.setColor(finalBorderColor);
    for (int i = 0; i < body.length - 1; i++) {
      g2d.draw(body[i]);
    }

    // Pins are the last piece.
    Shape pins = body[body.length - 1];
    if (!context.isOutlineMode()) {
      g2d.setColor(METAL_COLOR);
      g2d.fill(pins);
    }
    g2d.setColor(context.isOutlineMode() ? theme.getOutlineColor() : METAL_COLOR.darker());
    g2d.draw(pins);

    Color finalLabelColor;
    if (context.isOutlineMode()) {
      finalLabelColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? LABEL_COLOR_SELECTED
              : theme.getOutlineColor();
    } else {
      finalLabelColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? LABEL_COLOR_SELECTED
              : LABEL_COLOR;
    }
    g2d.setColor(finalLabelColor);
    g2d.setFont(context.getProject().getFont());
    
    // Override font size
    if (getFontSizeOverride() != null)
      g2d.setFont(g2d.getFont().deriveFont(1f * getFontSizeOverride()));
    
    double centerX = (controlPoints[0].getX() + controlPoints[3].getX()) / 2;
    double centerY = (controlPoints[0].getY() + controlPoints[3].getY()) / 2;
    StringUtils.drawCenteredText(g2d, name, centerX, centerY, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
    
    drawSelectionOutline(g2d, componentState);
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int bodyWidth = getClosestOdd(width * 3 / 5);
    int tailWidth = getClosestOdd(width * 3 / 9);

    g2d.setColor(BODY_COLOR);
    g2d.fillRoundRect((width - tailWidth) / 2, height / 2, tailWidth, height / 2 - 2 * 32 / height, 4 * 32 / width,
        4 * 32 / width);
    g2d.setColor(BORDER_COLOR);
    g2d.drawRoundRect((width - tailWidth) / 2, height / 2, tailWidth, height / 2 - 2 * 32 / height, 4 * 32 / width,
        4 * 32 / width);

    g2d.setColor(NUT_COLOR);
    g2d.fillRoundRect((width - tailWidth) / 2, 2 * 32 / height, tailWidth, height / 2, 4 * 32 / width, 4 * 32 / width);
    g2d.setColor(BORDER_COLOR);
    g2d.drawRoundRect((width - tailWidth) / 2, 2 * 32 / height, tailWidth, height / 2, 4 * 32 / width, 4 * 32 / width);

    g2d.setColor(BODY_COLOR);
    g2d.fillRect((width - bodyWidth) / 2, height / 7 + 1, bodyWidth, height * 5 / 7);
    g2d.setColor(BORDER_COLOR);
    g2d.drawRect((width - bodyWidth) / 2, height / 7 + 1, bodyWidth, height * 5 / 7);

    g2d.setColor(METAL_COLOR);
    int pinX1 = getClosestOdd((width - bodyWidth * 3 / 4) / 2);
    int pinX2 = getClosestOdd((width + bodyWidth * 3 / 4) / 2) - 1;
    g2d.drawLine(pinX1, width * 2 / 8, pinX1, width * 3 / 8);
    g2d.drawLine(pinX1, width * 5 / 8, pinX1, width * 6 / 8);
    g2d.drawLine(pinX2, width * 2 / 8, pinX2, width * 3 / 8);
    g2d.drawLine(pinX2, width * 5 / 8, pinX2, width * 6 / 8);
    
    g2d.setColor(LABEL_COLOR);
    g2d.setFont(LABEL_FONT.deriveFont(width / 3.5f));
    
    RenderingHints rh = new RenderingHints(
            RenderingHints.KEY_TEXT_ANTIALIASING,
            RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
    g2d.setRenderingHints(rh);
    
    StringUtils.drawCenteredText(g2d, "6.3", width / 2 - 1, height / 2, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
  }

  @Override
  public int getControlPointCount() {
    return controlPoints.length;
  }

  @Override
  public Point2D getControlPoint(int index) {
    return controlPoints[index];
  }

  @Override
  public void setControlPoint(Point2D point, int index) {
    controlPoints[index].setLocation(point);
    body = null;
  }

  @Override
  public boolean isControlPointSticky(int index) {
    return true;
  }

  @Override
  public VisibilityPolicy getControlPointVisibilityPolicy(int index) {
    return VisibilityPolicy.NEVER;
  }

  @EditableProperty(name = "Type")
  public JackType getValue() {
    return type;
  }

  public void setValue(JackType type) {
    this.type = type;
    updateControlPoints();
  }

  @EditableProperty
  public Orientation getOrientation() {
    return orientation;
  }

  public void setOrientation(Orientation orientation) {
    this.orientation = orientation;
    updateControlPoints();
  }

  @Override
  public String getControlPointNodeName(int index) {
    switch (index) {
      case 0:
        return "Tip Switch";
      case 1:
        return "Tip";
      case 2:
        return "Sleeve Switch";
      case 3:
        return "Sleeve";
      case 4:
        return "Ring Switch";
      case 5:
        return "Ring";
    }
    return null;
  }

  @Override
  public boolean canPointMoveFreely(int pointIndex) {
    return false;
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
