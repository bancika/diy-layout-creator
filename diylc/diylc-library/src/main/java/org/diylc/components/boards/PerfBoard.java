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
package org.diylc.components.boards;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Point2D;

import org.diylc.common.PCBLayer;
import org.diylc.components.transform.AbstractBoardTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.ILayeredComponent;
import org.diylc.core.annotations.*;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("This board comes with drilled copper pads spaced apart equally")
@AiNote("'Spacing' sets the center-to-center pitch of the pad grid; the first row and column of pad centers sit one 'Spacing' in from the top and left edges")
@AiNote("The pads conduct nothing and are not connected to each other: leads connect only where "
    + "their ends meet at the same point, or through Hookup Wire, Jumper or Copper Trace added "
    + "between the pads")
@ComponentDescriptor(name = "Perf Board w/ Pads", category = "Boards", author = "Branislav Stojkovic",
    zOrder = IDIYComponent.BOARD, instanceNamePrefix = "Board", description = "Perforated board with solder pads",
    bomPolicy = BomPolicy.SHOW_ONLY_TYPE_NAME, keywordPolicy = KeywordPolicy.SHOW_TAG,
    keywordTag = "Perf Board", transformer = AbstractBoardTransformer.class, enableCache = true)
public class PerfBoard extends AbstractBoard implements ILayeredComponent {

  private static final long serialVersionUID = 1L;

  public static Color COPPER_COLOR = Color.decode("#DA8A67");

  public static Size SPACING = new Size(0.1d, SizeUnit.in);
  public static Size PAD_SIZE = new Size(0.08d, SizeUnit.in);
  public static Size HOLE_SIZE = new Size(0.7d, SizeUnit.mm);

  // private Area copperArea;
  protected Size spacing = SPACING;
  protected Color padColor = COPPER_COLOR;

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    Point2D finalSecondPoint = getFinalSecondPoint();
    
    Shape clip = g2d.getClip();
    if (checkPointsClipped(clip) && !clip.contains(firstPoint.getX(), finalSecondPoint.getY())
        && !clip.contains(finalSecondPoint.getX(), firstPoint.getY())) {
      return;
    }
    super.draw(g2d, componentState, context);
    if (componentState != ComponentState.DRAGGING) {
      applyAlpha(g2d, componentState);
      double x = firstPoint.getX();
      double y = firstPoint.getY();
      int diameter = getClosestOdd((int) PAD_SIZE.convertToPixels());
      int holeDiameter = getClosestOdd((int) HOLE_SIZE.convertToPixels());
      double spacing = this.spacing.convertToPixels();

      while (y < finalSecondPoint.getY() - spacing - diameter / 2) {
        x = firstPoint.getX();
        y += spacing;
        while (x < finalSecondPoint.getX() - spacing - diameter) {
          x += spacing;
          context.getObserver().startDrawingSide(PCBLayer._1);
          g2d.setColor(padColor);
          g2d.fillOval((int)(x - diameter / 2), (int)(y - diameter / 2), diameter, diameter);
          g2d.setColor(padColor.darker());
          g2d.drawOval((int)(x - diameter / 2), (int)(y - diameter / 2), diameter, diameter);
          context.getObserver().stopDrawingSide();
          g2d.setColor(Constants.CANVAS_COLOR);
          g2d.fillOval((int)(x - holeDiameter / 2), (int)(y - holeDiameter / 2), holeDiameter, holeDiameter);
          g2d.setColor(padColor.darker());
          g2d.drawOval((int)(x - holeDiameter / 2), (int)(y - holeDiameter / 2), holeDiameter, holeDiameter);
        }
      }
      super.drawCoordinates(g2d, spacing, context.getProject());
    }
  }

  @EditableProperty(name = "Pad color")
  public Color getPadColor() {
    return padColor;
  }

  public void setPadColor(Color padColor) {
    this.padColor = padColor;
  }

  @EditableProperty(validatorClass = PositiveNonZeroMeasureValidator.class)
  public Size getSpacing() {
    return spacing;
  }

  public void setSpacing(Size spacing) {
    this.spacing = spacing;
  }
  
  @Override
  public String getControlPointNodeName(int index) {
    return null;
  }
  
  @Override
  public int getLayerId() {   
    return 1;
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int factor = 32 / width;
    g2d.setColor(PHENOLIC_COLOR);
    g2d.fillRect(2 / factor, 2 / factor, width - 4 / factor, height - 4 / factor);
    g2d.setColor(BORDER_COLOR);
    g2d.drawRect(2 / factor, 2 / factor, width - 4 / factor, height - 4 / factor);
    g2d.setColor(COPPER_COLOR);
    g2d.fillOval(width / 4, width / 4, width / 2, width / 2);
    g2d.setColor(COPPER_COLOR.darker());
    g2d.drawOval(width / 4, width / 4, width / 2, width / 2);
    g2d.setColor(Constants.CANVAS_COLOR);
    g2d.fillOval(width / 2 - 2 / factor, width / 2 - 2 / factor, getClosestOdd(5.0 / factor),
        getClosestOdd(5.0 / factor));
    g2d.setColor(COPPER_COLOR.darker());
    g2d.drawOval(width / 2 - 2 / factor, width / 2 - 2 / factor, getClosestOdd(5.0 / factor),
        getClosestOdd(5.0 / factor));
  }
}
