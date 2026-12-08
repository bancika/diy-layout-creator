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

import org.diylc.components.transform.AbstractBoardTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.AiNote.Scope;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.annotations.PositiveNonZeroMeasureValidator;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote(value = "Use this type of board only when explicitly asked for a prefabricated grid eyelet board; most eyelet boards are built on blank boards", scope = Scope.SELECTION)
@AiNote("This board comes with pre-installed eyelets spaced apart equally")
@AiNote("'Spacing' sets the center-to-center pitch of the eyelet grid; the first row and column of eyelet centers sit one 'Spacing' in from the top and left edges")
@AiNote("The eyelets are only drawn and conduct nothing: leads and wires connect only where their "
    + "ends meet at the same point. End all the leads of a node on the same eyelet centre, or "
    + "place an Eyelet component on that eyelet so that every end inside it connects")
@ComponentDescriptor(name = "Eyelet Board", category = "Boards", author = "Branislav Stojkovic",
    zOrder = IDIYComponent.BOARD, instanceNamePrefix = "Board", description = "Perforated board with eyelets",
    bomPolicy = BomPolicy.SHOW_ONLY_TYPE_NAME,  keywordPolicy = KeywordPolicy.SHOW_TYPE_NAME,
    transformer = AbstractBoardTransformer.class, enableCache = true)
public class EyeletBoard extends AbstractBoard {

  private static final long serialVersionUID = 1L;

  public static Color BOARD_COLOR = FR4_LIGHT_COLOR;
  public static Color BORDER_COLOR = BOARD_COLOR.darker();
  public static Color EYELET_COLOR = Color.decode("#C3E4ED");

  public static Size SPACING = new Size(0.5d, SizeUnit.in);
  public static Size EYELET_SIZE = new Size(0.2d, SizeUnit.in);
  public static Size HOLE_SIZE = new Size(0.1d, SizeUnit.in);

  // private Area copperArea;
  protected Size spacing = SPACING;
  protected Color eyeletColor = EYELET_COLOR;

  public EyeletBoard() {
    super();
    this.boardColor = BOARD_COLOR;
    this.borderColor = BORDER_COLOR;
  }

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
      int diameter = getClosestOdd((int) EYELET_SIZE.convertToPixels());
      int holeDiameter = getClosestOdd((int) HOLE_SIZE.convertToPixels());
      int spacing = (int) this.spacing.convertToPixels();

      while (y < finalSecondPoint.getY() - spacing) {
        x = firstPoint.getX();
        y += spacing;
        while (x < finalSecondPoint.getX() - spacing - diameter) {
          x += spacing;
          g2d.setColor(eyeletColor);
          g2d.fillOval((int)(x - diameter / 2), (int)(y - diameter / 2), diameter, diameter);
          g2d.setColor(eyeletColor.darker());
          g2d.drawOval((int)(x - diameter / 2), (int)(y - diameter / 2), diameter, diameter);
          g2d.setColor(Constants.CANVAS_COLOR);
          g2d.fillOval((int)(x - holeDiameter / 2), (int)(y - holeDiameter / 2), holeDiameter, holeDiameter);
          g2d.setColor(eyeletColor.darker());
          g2d.drawOval((int)(x - holeDiameter / 2), (int)(y - holeDiameter / 2), holeDiameter, holeDiameter);
        }
      }
      super.drawCoordinates(g2d, spacing, context.getProject());
    }
  }

  @EditableProperty(name = "Eyelet color")
  public Color getEyeletColor() {
    return eyeletColor;
  }

  public void setEyeletColor(Color padColor) {
    this.eyeletColor = padColor;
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
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int factor = 32 / width;
    g2d.setColor(BOARD_COLOR);
    g2d.fillRect(2 / factor, 2 / factor, width - 4 / factor, height - 4 / factor);
    g2d.setColor(BORDER_COLOR);
    g2d.drawRect(2 / factor, 2 / factor, width - 4 / factor, height - 4 / factor);
    g2d.setColor(EYELET_COLOR);
    g2d.fillOval(width / 4, width / 4, width / 2, width / 2);
    g2d.setColor(EYELET_COLOR.darker());
    g2d.drawOval(width / 4, width / 4, width / 2, width / 2);
    g2d.setColor(Constants.CANVAS_COLOR);
    g2d.fillOval(width / 2 - 2 / factor, width / 2 - 2 / factor, getClosestOdd(5.0 / factor),
        getClosestOdd(5.0 / factor));
    g2d.setColor(EYELET_COLOR.darker());
    g2d.drawOval(width / 2 - 2 / factor, width / 2 - 2 / factor, getClosestOdd(5.0 / factor),
        getClosestOdd(5.0 / factor));
  }
}
