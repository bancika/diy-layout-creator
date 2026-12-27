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
package org.diylc.components.transform;

import java.awt.geom.Point2D;

import org.diylc.components.boards.AbstractBoard.BoardSizingMode;
import org.diylc.components.chassis.ChassisPanel;
import org.diylc.core.IDIYComponent;
import org.diylc.core.measures.Size;

public class ChassisPanelTransformer extends SimpleComponentTransformer {

  @Override
  public void rotate(IDIYComponent<?> component, Point2D center, int direction) {
    super.rotate(component, center, direction);

    ChassisPanel panel = (ChassisPanel) component;
    // in the other mode the dimensions follow the control points
    if (panel.getMode() == BoardSizingMode.Explicit) {
      Size length = panel.getLength();
      panel.setLength(panel.getWidth());
      panel.setWidth(length);
    }
  }
}
