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
package org.diylc.swing.plugins.canvas;

import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DragGestureEvent;
import java.awt.dnd.DragGestureListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.diylc.appframework.miscutils.Utils;
import org.diylc.common.IPlugInPort;

/**
 * Runs the drags that start on the {@link CanvasPanel}. They are driven by mouse events instead of
 * the native drag and drop, because the native one does not deliver any key events until the mouse
 * is released.
 * 
 * @author Branislav Stojkovic
 */
class CanvasDragGestureListener extends MouseAdapter
    implements DragGestureListener, KeyEventDispatcher {

  private static final int AUTOSCROLL_DELAY = 100;
  // moving the mouse further than this between two ticks holds the autoscroll off
  private static final int AUTOSCROLL_HYSTERESIS = 10;

  private IPlugInPort presenter;
  private CanvasPanel canvasPanel;

  private boolean dragInProgress = false;
  private int dragButton;
  private int dragAction;
  // kept in screen coordinates because the canvas can scroll under a mouse that does not move
  private Point mouseLocation;
  private Point previousTickLocation;
  private Point previousDragPoint;
  private Timer autoscrollTimer;

  public CanvasDragGestureListener(IPlugInPort presenter, CanvasPanel canvasPanel) {
    super();
    this.presenter = presenter;
    this.canvasPanel = canvasPanel;
    this.autoscrollTimer = new Timer(AUTOSCROLL_DELAY, e -> autoscroll());
  }

  public boolean isDragInProgress() {
    return dragInProgress;
  }

  @Override
  public void dragGestureRecognized(DragGestureEvent dge) {
    if (!(dge.getTriggerEvent() instanceof MouseEvent e)) {
      return;
    }
    canvasPanel.setClickInProgress(false);
    dragInProgress = true;
    dragButton = e.getButton();
    // the recognizer does not know about the command key
    dragAction = isCtrlDown(e) ? getDragAction(e) : dge.getDragAction();
    mouseLocation = e.getLocationOnScreen();
    previousTickLocation = null;
    previousDragPoint = null;
    KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this);
    autoscrollTimer.start();
    presenter.dragStarted(dge.getDragOrigin(), dragAction, dragButton != MouseEvent.BUTTON1,
        e.isShiftDown());
  }

  @Override
  public void mouseDragged(MouseEvent e) {
    if (dragInProgress) {
      // catches the keys pressed before the drag was recognized
      updateDragAction(e);
      mouseLocation = e.getLocationOnScreen();
      dragToMouse();
    }
  }

  @Override
  public void mouseReleased(MouseEvent e) {
    if (dragInProgress && e.getButton() == dragButton) {
      endDrag(e.getPoint());
    }
  }

  @Override
  public void mouseMoved(MouseEvent e) {
    // the mouse only moves without dragging when no button is down, so the release got lost
    if (dragInProgress) {
      endDrag(e.getPoint());
    }
  }

  /**
   * Takes over the keyboard for the duration of the drag, so that no shortcut can change the
   * project while its components are being dragged.
   */
  @Override
  public boolean dispatchKeyEvent(KeyEvent e) {
    updateDragAction(e);
    if (e.getID() == KeyEvent.KEY_PRESSED) {
      Point point = getMousePoint();
      if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
        endDrag(point);
      } else if (e.getKeyCode() == KeyEvent.VK_S && !e.isControlDown() && !e.isMetaDown()
          && !e.isAltDown() && presenter.snapToNearestPoint(point)) {
        endDrag(point);
      }
    }
    return true;
  }

  private void endDrag(Point point) {
    dragInProgress = false;
    autoscrollTimer.stop();
    KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(this);
    presenter.dragEnded(point);
    canvasPanel.setCursor(presenter.getCursorAt(point, false, false, false));
  }

  private void autoscroll() {
    if (previousTickLocation != null
        && previousTickLocation.distance(mouseLocation) <= AUTOSCROLL_HYSTERESIS) {
      Rectangle visibleRect = canvasPanel.getVisibleRect();
      Point point = getMousePoint();
      point.x = Math.max(visibleRect.x, Math.min(point.x, visibleRect.x + visibleRect.width));
      point.y = Math.max(visibleRect.y, Math.min(point.y, visibleRect.y + visibleRect.height));
      canvasPanel.autoscroll(point);
    }
    previousTickLocation = mouseLocation;
    dragToMouse();
  }

  private void dragToMouse() {
    Point point = getMousePoint();
    if (!point.equals(previousDragPoint)) {
      previousDragPoint = point;
      presenter.dragOver(point);
    }
  }

  private Point getMousePoint() {
    Point point = new Point(mouseLocation);
    SwingUtilities.convertPointFromScreen(point, canvasPanel);
    return point;
  }

  private void updateDragAction(InputEvent e) {
    int newDragAction = getDragAction(e);
    if (newDragAction != dragAction) {
      dragAction = newDragAction;
      presenter.dragActionChanged(dragAction);
    }
  }

  // apart from the command key, the same modifiers that the drag gesture recognizer uses to pick
  // the initial action
  private static int getDragAction(InputEvent e) {
    if (!isCtrlDown(e)) {
      return DnDConstants.ACTION_MOVE;
    }
    return e.isShiftDown() ? IPlugInPort.DND_TOGGLE_SNAP : IPlugInPort.DND_TOGGLE_STICKY;
  }

  private static boolean isCtrlDown(InputEvent e) {
    return e.isControlDown() || Utils.isMac() && e.isMetaDown();
  }
}
