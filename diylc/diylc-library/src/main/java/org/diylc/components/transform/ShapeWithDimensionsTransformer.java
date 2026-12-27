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

import org.diylc.components.shapes.AbstractShapeWithDimensions;
import org.diylc.components.shapes.AbstractShapeWithDimensions.ShapeSizingMode;
import org.diylc.core.IDIYComponent;
import org.diylc.core.measures.Size;

public class ShapeWithDimensionsTransformer extends SimpleComponentTransformer {

  private static final double TOLERANCE = 0.01;

  @Override
  public void rotate(IDIYComponent<?> component, Point2D center, int direction) {
    super.rotate(component, center, direction);

    AbstractShapeWithDimensions shape = (AbstractShapeWithDimensions) component;
    Size length = shape.getLength();
    Size width = shape.getWidth();
    if (shape.getMode() != ShapeSizingMode.Explicit || length == null || width == null) {
      return;
    }
    // shapes rotated by earlier versions kept their dimensions, so another rotation makes the
    // corners match them again and they must not be swapped
    double x = Math.abs(shape.getControlPoint(1).getX() - shape.getControlPoint(0).getX());
    if (Math.abs(x - width.convertToPixels()) < TOLERANCE) {
      shape.setLength(width);
      shape.setWidth(length);
    }
  }
}
