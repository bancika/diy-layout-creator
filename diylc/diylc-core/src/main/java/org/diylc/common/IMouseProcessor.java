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
package org.diylc.common;

import java.awt.Point;

public interface IMouseProcessor {

  /**
   * Notifies the presenter that mouse is clicked.
   * 
   * Note: point coordinates are display based, i.e. scaled for zoom factor.
   * 
   * @param point
   * @param button
   * @param ctrlDown
   * @param shiftDown
   * @param altDown
   * @param clickCount
   */
  void mouseClicked(Point point, int button, boolean ctrlDown, boolean shiftDown, boolean altDown, int clickCount);

  /**
   * Notifies the presenter that mouse is moved.
   * 
   * Note: point coordinates are display based, i.e. scaled for zoom factor.
   * 
   * @param point
   * @param ctrlDown
   * @param shiftDown
   * @param altDown
   */
  void mouseMoved(Point point, boolean ctrlDown, boolean shiftDown, boolean altDown);

  /**
   * Notification that drag has been started from the specified point.
   * 
   * Note: point coordinates are scaled for zoom factor.
   * 
   * @param point
   * @param dragAction
   * @param forceSelectionRect
   * @param shiftDown when true, the whole drag is constrained to the horizontal or vertical
   *        direction of the initial gesture. Shift alone maps to the same drag action as no
   *        modifier, so it has to be passed separately. Ignored when the drag action is
   *        {@link IPlugInPort#DND_TOGGLE_SNAP}, which moves freely.
   */
  void dragStarted(Point point, int dragAction, boolean forceSelectionRect, boolean shiftDown);

  /**
   * Checks if it's possible to drop over the specified point.
   * 
   * Note: point coordinates are scaled for zoom factor.
   * 
   * @param point
   * @return
   */
  boolean dragOver(Point point);

  /**
   * Changes the current drag action during the dragging. {@link IPlugInPort#DND_TOGGLE_SNAP} also
   * lifts the horizontal or vertical constraint until the end of the drag.
   * 
   * @param dragAction
   */
  void dragActionChanged(int dragAction);

  /**
   * Snaps the control point that is being dragged to the nearest sticky point, regardless of the
   * snapping settings.
   * 
   * Note: point coordinates are scaled for zoom factor.
   * 
   * @param point current mouse location
   * @return true if the control point is now at a sticky point, false if no control point is being
   *         dragged or there is no sticky point close enough
   */
  boolean snapToNearestPoint(Point point);

  /**
   * Notification that drag has been ended in the specified point.
   * 
   * Note: point coordinates are scaled for zoom factor.
   * 
   * @param point
   */
  void dragEnded(Point point);
}
