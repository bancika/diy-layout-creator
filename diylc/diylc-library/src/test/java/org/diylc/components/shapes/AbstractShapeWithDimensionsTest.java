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
package org.diylc.components.shapes;

import static org.junit.Assert.assertEquals;

import java.awt.geom.Point2D;

import org.junit.Test;

import org.diylc.common.IComponentTransformer;
import org.diylc.components.shapes.AbstractShapeWithDimensions.ShapeSizingMode;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;

public class AbstractShapeWithDimensionsTest {

  private static final Size LENGTH = new Size(3d, SizeUnit.in);
  private static final Size WIDTH = new Size(2d, SizeUnit.in);
  private static final Point2D CENTER = new Point2D.Double(400, 300);

  @Test
  public void rotationSwapsTheExplicitDimensions() throws Exception {
    for (AbstractShapeWithDimensions shape : shapes()) {
      for (int direction : new int[] {1, -1}) {
        setExplicitSize(shape);

        rotate(shape, direction);

        assertEquals(WIDTH, shape.getLength());
        assertEquals(LENGTH, shape.getWidth());
        assertCorners(shape, WIDTH, LENGTH);
        // setting a dimension again must not turn the shape back
        shape.setLength(shape.getLength());
        assertCorners(shape, WIDTH, LENGTH);
      }
    }
  }

  @Test
  public void aShapeRotatedByAnEarlierVersionStillTurns() throws Exception {
    for (AbstractShapeWithDimensions shape : shapes()) {
      setExplicitSize(shape);
      // earlier versions turned the corners but left the dimensions as they were
      shape.setControlPoint(new Point2D.Double(0, 0), 0);
      shape.setControlPoint(
          new Point2D.Double(WIDTH.convertToPixels(), LENGTH.convertToPixels()), 1);

      rotate(shape, 1);

      assertEquals(LENGTH, shape.getLength());
      assertEquals(WIDTH, shape.getWidth());
      assertCorners(shape, LENGTH, WIDTH);
    }
  }

  private static AbstractShapeWithDimensions[] shapes() {
    return new AbstractShapeWithDimensions[] {new Rectangle(), new Ellipse()};
  }

  private static void setExplicitSize(AbstractShapeWithDimensions shape) {
    shape.setMode(ShapeSizingMode.Explicit);
    shape.setLength(LENGTH);
    shape.setWidth(WIDTH);
    shape.setLength(LENGTH);
  }

  private static void rotate(AbstractShapeWithDimensions shape, int direction) throws Exception {
    IComponentTransformer transformer = shape.getClass().getAnnotation(ComponentDescriptor.class)
        .transformer().getDeclaredConstructor().newInstance();
    transformer.rotate(shape, CENTER, direction);
  }

  private static void assertCorners(AbstractShapeWithDimensions shape, Size x, Size y) {
    Point2D first = shape.getControlPoint(0);
    Point2D second = shape.getControlPoint(1);
    assertEquals(x.convertToPixels(), Math.abs(second.getX() - first.getX()), 0.0001);
    assertEquals(y.convertToPixels(), Math.abs(second.getY() - first.getY()), 0.0001);
  }
}
