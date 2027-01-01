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
package org.diylc.components.chassis;

import java.awt.geom.Point2D;

import org.diylc.common.Display;
import org.diylc.components.HolePainter;
import org.diylc.components.electromechanical.DrillHole;
import org.diylc.components.shapes.AbstractShape;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.junit.Assert;
import org.junit.Test;

/**
 * The sizes that holes and cutouts show as their value, and the properties old files read as
 * null.
 */
public class HoleSizeLabelTest {

  private static final String DIAMETER = "\u00D8";
  private static final String TIMES = "\u00D7";

  private static double mm(double value) {
    return new Size(value, SizeUnit.mm).convertToPixels();
  }

  private static void drag(AbstractShape shape, double width,
      double height) {
    shape.setControlPoint(new Point2D.Double(0, 0), 0);
    shape.setControlPoint(new Point2D.Double(width, height), 1);
  }

  @Test
  public void chassisHoleShowsItsDiameterAsEntered() {
    ChassisHole hole = new ChassisHole();
    hole.setDiameter(new Size(0.375, SizeUnit.in));

    Assert.assertEquals(DIAMETER + "0.375 in", hole.getValueForDisplay());
  }

  @Test
  public void pcbDrillHoleShowsItsDiameter() {
    Assert.assertEquals(DIAMETER + "3 mm", new DrillHole().getValueForDisplay());
  }

  @Test
  public void grommetWithoutAPartNumberShowsItsMountingHoleDiameter() {
    RubberGrommet grommet = new RubberGrommet();
    grommet.setValue("");

    Assert.assertEquals(DIAMETER + "0.375 in", grommet.getValueForDisplay());
  }

  @Test
  public void roundEllipticalCutoutShowsADiameter() {
    EllipticalCutout cutout = new EllipticalCutout();
    drag(cutout, mm(22), mm(22));

    Assert.assertEquals(DIAMETER + "22 mm", cutout.getValueForDisplay());
  }

  @Test
  public void ovalEllipticalCutoutShowsWidthAndHeight() {
    EllipticalCutout cutout = new EllipticalCutout();
    drag(cutout, mm(30), mm(20));

    Assert.assertEquals("30 " + TIMES + " 20 mm", cutout.getValueForDisplay());
  }

  @Test
  public void rectangularCutoutShowsWidthAndHeight() {
    RectangularCutout cutout = new RectangularCutout();
    drag(cutout, mm(27.5), mm(19));

    Assert.assertEquals("27.5 " + TIMES + " 19 mm", cutout.getValueForDisplay());
  }

  @Test
  public void polygonalCutoutHasNoSize() {
    Assert.assertEquals("", new PolygonalCutout().getValueForDisplay());
  }

  @Test
  public void cutoutSizeInInches() {
    Assert.assertEquals("1 " + TIMES + " 0.5 in",
        HolePainter.formatSize(mm(25.4), mm(12.7), false));
    Assert.assertEquals(DIAMETER + "0.375 in", HolePainter.formatDiameter(mm(9.525), false));
  }

  @Test
  public void newHolesShowTheirSize() {
    Assert.assertEquals(Display.VALUE, new ChassisHole().getDisplay());
    Assert.assertEquals(Display.VALUE, new DrillHole().getDisplay());
    Assert.assertEquals(Display.VALUE, new RectangularCutout().getDisplay());
  }

  @Test
  public void holesFromOldFilesShowNothing() {
    DrillHole hole = new DrillHole();
    hole.setDisplay(null);
    EllipticalCutout cutout = new EllipticalCutout();
    cutout.setDisplay(null);

    Assert.assertEquals(Display.NONE, hole.getDisplay());
    Assert.assertEquals(Display.NONE, cutout.getDisplay());
  }

  @Test
  public void labelFollowsDisplay() {
    Assert.assertEquals("Hole1", HolePainter.getLabel(Display.NAME, "Hole1", "3 mm"));
    Assert.assertEquals("3 mm", HolePainter.getLabel(Display.VALUE, "Hole1", "3 mm"));
    Assert.assertEquals("Hole1<br>3 mm", HolePainter.getLabel(Display.BOTH, "Hole1", "3 mm"));
    Assert.assertNull(HolePainter.getLabel(Display.NONE, "Hole1", "3 mm"));
    Assert.assertNull(HolePainter.getLabel(Display.VALUE, "POLYC1", ""));
    Assert.assertEquals("POLYC1", HolePainter.getLabel(Display.BOTH, "POLYC1", ""));
  }

  @Test
  public void enclosureFromAnOldFileIsViewedFromInside() {
    ChassisPanel enclosure = new ChassisPanel();
    enclosure.setView(null);

    Assert.assertEquals(ChassisPanel.View.INSIDE, enclosure.getView());
  }
}
