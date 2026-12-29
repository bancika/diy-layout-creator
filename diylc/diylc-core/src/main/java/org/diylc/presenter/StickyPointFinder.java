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
package org.diylc.presenter;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.diylc.core.IDIYComponent;

/**
 * Finds the sticky point that a dragged control point should snap to.
 * 
 * @author Branislav Stojkovic
 */
public class StickyPointFinder {

  /**
   * Finds the sticky point nearest to the specified location. Components that are being dragged are
   * not considered, and neither are the points that a dragged point cannot move to because another
   * point of the same component is already there.
   * 
   * @param location
   * @param threshold
   * @param draggedPoints
   * @param components
   * @return the nearest sticky point or null if there are none within the threshold
   */
  public static Point2D findNearest(Point2D location, double threshold,
      Map<IDIYComponent<?>, Set<Integer>> draggedPoints, List<IDIYComponent<?>> components) {
    Point2D nearest = null;
    double bestDistance = threshold;
    for (IDIYComponent<?> component : components) {
      if (draggedPoints.containsKey(component)) {
        continue;
      }
      for (int i = 0; i < component.getControlPointCount(); i++) {
        if (!component.isControlPointSticky(i)) {
          continue;
        }
        Point2D candidate = component.getControlPoint(i);
        double distance = location.distance(candidate);
        if (distance < bestDistance && !isOccupied(candidate, draggedPoints)) {
          bestDistance = distance;
          nearest = candidate;
        }
      }
    }
    return nearest;
  }

  private static boolean isOccupied(Point2D candidate,
      Map<IDIYComponent<?>, Set<Integer>> draggedPoints) {
    for (Map.Entry<IDIYComponent<?>, Set<Integer>> entry : draggedPoints.entrySet()) {
      IDIYComponent<?> component = entry.getKey();
      if (entry.getValue().stream().allMatch(component::canControlPointOverlap)) {
        continue;
      }
      for (int i = 0; i < component.getControlPointCount(); i++) {
        if (!entry.getValue().contains(i) && !component.canControlPointOverlap(i)
            && CalcUtils.pointsMatch(candidate, component.getControlPoint(i),
                ProjectRenderer.CONTROL_POINT_SIZE / 2.0)) {
          return true;
        }
      }
    }
    return false;
  }
}
