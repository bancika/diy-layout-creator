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
package org.diylc.components.smd;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.diylc.common.Display;
import org.diylc.common.ObjectCache;
import org.diylc.common.Orientation;
import org.diylc.common.PCBLayer;
import org.diylc.components.AbstractLabeledComponent;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IBoardSideComponent;
import org.diylc.core.Theme;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.gerber.IGerberComponentSimple;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("The two control points are the end caps, the 'Size' length less 0.8mm apart (2.4mm on "
    + "_1206): the second is below the first with 'Orientation' DEFAULT, left of it with _90, "
    + "above it with _180 and right of it with _270")
@AiNote("It has no copper of its own; Gerber export puts only its outline on the silkscreen of "
    + "its 'Board Side'. On a PCB put a Solder Pad with 'Hole Type' NONE under each end, its "
    + "'Layer' set to the same side ('Board Side' defaults to _2, Top; Solder Pad to _1, Bottom)")
public abstract class PassiveSMDComponent<T> extends AbstractLabeledComponent<T>
    implements IGerberComponentSimple, IBoardSideComponent {

  private static final long serialVersionUID = 1L;

  public static Color END_CAP_COLOR = METAL_COLOR;
  public static Color END_CAP_BORDER_COLOR = END_CAP_COLOR.darker();
  public static Color LABEL_COLOR = Color.white;
  public static int EDGE_RADIUS = 4;
  public static Size PIN_SIZE = new Size(0.8d, SizeUnit.mm);

  protected T value;
  private Orientation orientation = Orientation.DEFAULT;

  private SMDSize size = SMDSize._1206;
  private Point2D[] controlPoints = new Point2D[] {new Point2D.Double(0, 0), new Point2D.Double(0, 0)};
  protected Display display = Display.NAME;
  protected Color bodyColor;
  protected Color borderColor;
  private Color labelColor = LABEL_COLOR;
  private PCBLayer boardSide;
  transient private Area[] body;

  public PassiveSMDComponent() {
    super();
    updateControlPoints();
  }

  @EditableProperty
  public Orientation getOrientation() {
    return orientation;
  }

  public void setOrientation(Orientation orientation) {
    this.orientation = orientation;
    updateControlPoints();
    // Reset body shape.
    body = null;
  }

  @EditableProperty
  public Display getDisplay() {
    if (display == null) {
      display = Display.VALUE;
    }
    return display;
  }

  public void setDisplay(Display display) {
    this.display = display;
  }

  @EditableProperty
  public SMDSize getSize() {
    return size;
  }

  public void setSize(SMDSize size) {
    this.size = size;
    updateControlPoints();
    // Reset body shape.
    body = null;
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
  public boolean isControlPointSticky(int index) {
    return true;
  }

  @Override
  public VisibilityPolicy getControlPointVisibilityPolicy(int index) {
    return VisibilityPolicy.NEVER;
  }

  @Override
  public void setControlPoint(Point2D point, int index) {
    controlPoints[index].setLocation(point);
    body = null;
  }

  private void updateControlPoints() {
    Point2D firstPoint = controlPoints[0];
    controlPoints[0] = firstPoint;
    double pinSize = PIN_SIZE.convertToPixels();
    double smdLength = getSize().getLength().convertToPixels();
    double pinSpacing = smdLength - pinSize;

    // Update control points.
    double dx1;
    double dy1;
    switch (orientation) {
      case DEFAULT:
        dx1 = 0;
        dy1 = pinSpacing;
        break;
      case _90:
        dx1 = -pinSpacing;
        dy1 = 0;
        break;
      case _180:
        dx1 = 0;
        dy1 = -pinSpacing;
        break;
      case _270:
        dx1 = pinSpacing;
        dy1 = 0;
        break;
      default:
        throw new RuntimeException("Unexpected orientation: " + orientation);
    }
    controlPoints[1] = new Point2D.Double(firstPoint.getX() + dx1, firstPoint.getY() + dy1);
  }

  public Area[] getBody() {
    if (body == null) {
      body = new Area[2];
      double x = controlPoints[0].getX();
      double y = controlPoints[0].getY();
      double smdWidth = getSize().getWidth().convertToPixels();
      double smdLength = getSize().getLength().convertToPixels();
      double pinSize = PIN_SIZE.convertToPixels();
      double width;
      double height;

      // create main body
      switch (orientation) {
        case DEFAULT:
          width = smdWidth;
          height = smdLength;
          x = controlPoints[0].getX() - smdWidth / 2;
          y = controlPoints[0].getY() - pinSize / 2;
          break;
        case _90:
          width = smdLength;
          height = smdWidth;
          x = controlPoints[1].getX() - pinSize / 2;
          y = controlPoints[1].getY() - smdWidth / 2;
          break;
        case _180:
          width = smdWidth;
          height = smdLength;
          x = controlPoints[1].getX() - smdWidth / 2;
          y = controlPoints[1].getY() - pinSize / 2;
          break;
        case _270:
          width = smdLength;
          height = smdWidth;
          x = controlPoints[0].getX() - pinSize / 2;
          y = controlPoints[0].getY() - smdWidth / 2;
          break;
        default:
          throw new RuntimeException("Unexpected orientation: " + orientation);
      }
      Area mainArea = new Area(new RoundRectangle2D.Double(x, y, width, height, EDGE_RADIUS, EDGE_RADIUS));

      // create contact area
      Area contactArea = new Area();
      if (width > height) {
        contactArea.add(new Area(new Rectangle2D.Double(x, y, pinSize, height)));
        contactArea.add(new Area(new Rectangle2D.Double(x + width - pinSize, y, pinSize, height)));
      } else {
        contactArea.add(new Area(new Rectangle2D.Double(x, y, width, pinSize)));
        contactArea.add(new Area(new Rectangle2D.Double(x, y + height - pinSize, width, pinSize)));
      }
      contactArea.intersect(mainArea);

      mainArea.subtract(contactArea);
      body[0] = mainArea;
      body[1] = contactArea;

    }
    return body;
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    if (checkPointsClipped(g2d.getClip())) {
      return;
    }

    // draw main area
    Area mainArea = getBody()[0];
    Composite oldComposite = applyAlpha(g2d, componentState);
    g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : getBodyColor());
    g2d.fill(mainArea);
    g2d.setComposite(oldComposite);

    Color finalBorderColor;
    if (context.isOutlineMode()) {
      Theme theme = context.getTheme();
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : theme.getOutlineColor();
    } else {
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : getBorderColor();
    }
    g2d.setColor(finalBorderColor);
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.draw(mainArea);


    // draw contact area
    Area contactArea = getBody()[1];
    if (!context.isOutlineMode()) {
      g2d.setColor(END_CAP_COLOR);
      applyAlpha(g2d, componentState);
      g2d.fill(contactArea);
      g2d.setComposite(oldComposite);
    }

    if (context.isOutlineMode()) {
      Theme theme = context.getTheme();
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : theme.getOutlineColor();
    } else {
      finalBorderColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? SELECTION_COLOR
              : END_CAP_BORDER_COLOR;
    }
    g2d.setColor(finalBorderColor);
    g2d.draw(contactArea);

    // Draw label.
    g2d.setFont(context.getProject().getFont());
    
    // Override font size
    if (getFontSizeOverride() != null)
      g2d.setFont(g2d.getFont().deriveFont(1f * getFontSizeOverride()));
    
    Color finalLabelColor;
    if (context.isOutlineMode()) {
      Theme theme = context.getTheme();
      finalLabelColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? LABEL_COLOR_SELECTED
              : theme.getOutlineColor();
    } else {
      finalLabelColor =
          componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING ? LABEL_COLOR_SELECTED
              : getLabelColor();
    }
    g2d.setColor(finalLabelColor);
    FontMetrics fontMetrics = g2d.getFontMetrics(g2d.getFont());
    String label = "";
    label = (getDisplay() == Display.NAME) ? getName() : getValue().toString();
    if (getDisplay() == Display.NONE) {
      label = "";
    }
    if (getDisplay() == Display.BOTH) {
      label = getName() + "  " + (getValue() == null ? "" : getValue().toString());
    }

    Rectangle textTarget = mainArea.getBounds();
    int length = textTarget.height > textTarget.width ? textTarget.height : textTarget.width;

    Rectangle2D rect = fontMetrics.getStringBounds(label, g2d);
    int textHeight = (int) (rect.getHeight());
    int textWidth = (int) (rect.getWidth());

    do {
      g2d.setFont(g2d.getFont().deriveFont(g2d.getFont().getSize2D() - 1));
      fontMetrics = g2d.getFontMetrics(g2d.getFont());
      rect = fontMetrics.getStringBounds(label, g2d);
      textHeight = (int) (rect.getHeight());
      textWidth = (int) (rect.getWidth());
    } while (textWidth > length && g2d.getFont().getSize2D() > 2);

    double centerX = textTarget.getX() + textTarget.getWidth() / 2;
    double centerY = textTarget.getY() + textTarget.getHeight() / 2;
    g2d.translate(centerX, centerY);

    switch (orientation) {
      case DEFAULT:
        g2d.rotate(Math.PI / 2);
        break;
      case _90:
        g2d.rotate(Math.PI);
        break;
      case _180:
        g2d.rotate(Math.PI * 3 / 2);
        break;
      case _270:
        break;
      default:
        throw new RuntimeException("Unexpected orientation: " + orientation);
    }

    // Center text horizontally and vertically
    int x = -textWidth / 2;
    int y = -textHeight / 2 + fontMetrics.getAscent() - 1;
    g2d.drawString(label, x, y);
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int radius = 4 * width / 32;
    int contactSize = 4 * width / 32;
    int thickness = getClosestOdd(width / 2);
    g2d.rotate(Math.PI / 4, width / 2, height / 2);
    RoundRectangle2D rect =
        new RoundRectangle2D.Double((width - thickness) / 2, 4 * width / 32, thickness, height - 8 * width / 32,
            radius, radius);
    g2d.setColor(getBodyColor());
    g2d.fill(rect);
    g2d.setColor(getBorderColor());
    g2d.draw(rect);
    Area contactArea = new Area();
    contactArea.add(new Area(new Rectangle2D.Double((width - thickness) / 2, 4 * width / 32, thickness, contactSize)));
    contactArea.add(new Area(new Rectangle2D.Double((width - thickness) / 2, height - 8 * width / 32, thickness,
        contactSize)));
    contactArea.intersect(new Area(rect));
    g2d.setColor(END_CAP_COLOR);
    g2d.fill(contactArea);
  }
  
  @EditableProperty(name = "Body")
  public Color getBodyColor() {
    return bodyColor;
  }

  public void setBodyColor(Color bodyColor) {
    this.bodyColor = bodyColor;
  }

  @EditableProperty(name = "Border")
  public Color getBorderColor() {
    return borderColor;
  }

  public void setBorderColor(Color borderColor) {
    this.borderColor = borderColor;
  }

  @EditableProperty(name = "Label")
  public Color getLabelColor() {
    if (labelColor == null) {
      labelColor = LABEL_COLOR;
    }
    return labelColor;
  }

  public void setLabelColor(Color labelColor) {
    this.labelColor = labelColor;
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

  public static enum SMDSize {

    _0805(new Size(0.05d, SizeUnit.in), new Size(0.08d, SizeUnit.in)), _1206(new Size(1.6d, SizeUnit.mm), new Size(3.2d,
        SizeUnit.mm)), _1210(new Size(2.5d, SizeUnit.mm), new Size(3.2d, SizeUnit.mm)), _1806(new Size(1.6d,
        SizeUnit.mm), new Size(4.5d, SizeUnit.mm)), _1812(new Size(3.2d, SizeUnit.mm), new Size(4.5d, SizeUnit.mm));

    private Size width;
    private Size length;

    private SMDSize(Size width, Size length) {
      this.width = width;
      this.length = length;
    }

    public Size getWidth() {
      return width;
    }

    public Size getLength() {
      return length;
    }

    @Override
    public String toString() {
      return name().replace("_", "");
    }

    public int getValue() {
      return Integer.parseInt(toString());
    }
  }
}
