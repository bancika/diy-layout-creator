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
package org.diylc.components.passive;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Point2D;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.diylc.TestConfiguration;
import org.diylc.components.transform.AngledComponentTransformer;
import org.diylc.core.Angle;
import org.diylc.core.measures.Current;
import org.diylc.core.measures.CurrentUnit;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.netlist.Node;
import org.diylc.presenter.DatasheetService;
import org.diylc.serialization.ProjectFileManager;
import org.diylc.utils.BomEntry;
import org.diylc.utils.BomMaker;
import org.junit.Before;
import org.junit.Test;

public class ToroidalTransformerTest {

  private static final double DELTA = 0.001;
  private static final double RADIUS = 200;

  private ToroidalTransformer transformer;

  @Before
  public void setUp() {
    TestConfiguration.initialize();
    transformer = new ToroidalTransformer();
    transformer.setDiameter(new Size(2d, SizeUnit.in));
    transformer.setView(ToroidalTransformer.View.TOP);
  }

  @Test
  public void everyLeadIsATerminalAndTheCenterIsNot() {
    setCoils("Primary @ 12: 0, 115, 230", "HT @ 5: 275, CT, 275");

    assertEquals(7, transformer.getControlPointCount());
    assertFalse(transformer.isControlPointSticky(0));
    assertEquals(null, transformer.getControlPointNodeName(0));
    assertEquals("Primary.0", transformer.getControlPointNodeName(1));
    assertEquals("Primary.230", transformer.getControlPointNodeName(3));
    assertEquals("HT.275A", transformer.getControlPointNodeName(4));
    assertEquals("HT.CT", transformer.getControlPointNodeName(5));
    assertEquals("HT.275B", transformer.getControlPointNodeName(6));
    for (int i = 1; i < 7; i++) {
      assertTrue(transformer.isControlPointSticky(i));
      assertEquals(RADIUS, transformer.getControlPoint(i).distance(0, 0), DELTA);
    }
  }

  @Test
  public void noTwoLeadsNameTheSameRail() {
    setCoils("Sec 1 @ 6: 0, CT 1, CT 2", "HT @ 5: 0, 15", "HT @ 5: 0, 15",
        "Aux @ 3: 5 (red), 5 (blue)");

    assertEquals("Sec_1.0", transformer.getControlPointNodeName(1));
    Set<String> rails = new HashSet<String>();
    for (int i = 1; i < transformer.getControlPointCount(); i++) {
      String name = transformer.getControlPointNodeName(i);
      assertTrue(name, rails.add(Node.railName(name)));
    }
  }

  @Test
  public void positionsReadClockwiseFromTheTop() {
    setCoils("A @ 12: 0, x, 1", "B @ 3: 0, x, 1", "C @ 6: 0, x, 1", "D @ 9: 0, x, 1");

    assertPoint(0, -RADIUS, 2);
    assertPoint(RADIUS, 0, 5);
    assertPoint(0, RADIUS, 8);
    assertPoint(-RADIUS, 0, 11);
    assertTrue(transformer.getControlPoint(1).getX() < transformer.getControlPoint(3).getX());
    assertTrue(transformer.getControlPoint(7).getX() > transformer.getControlPoint(9).getX());
  }

  @Test
  public void bottomViewMirrorsLeftToRight() {
    setCoils("A @ 12: 0, x, 1", "B @ 4: 0, x, 1", "C @ 9: 0, 1");
    Point2D[] top = points();

    transformer.setView(ToroidalTransformer.View.BOTTOM);

    for (int i = 0; i < top.length; i++) {
      assertPoint(-top[i].getX(), top[i].getY(), i);
    }
  }

  @Test
  public void angleTurnsBothViewsClockwise() {
    setCoils("A @ 12: 0, x, 1", "B @ 3: 0, x, 1");

    transformer.setAngle(Angle.of(90));
    assertPoint(RADIUS, 0, 2);
    assertPoint(0, RADIUS, 5);

    transformer.setView(ToroidalTransformer.View.BOTTOM);
    assertPoint(RADIUS, 0, 2);
    assertPoint(0, -RADIUS, 5);
  }

  @Test
  public void rotatingMovesTheLeadsAndKeepsThePositions() {
    setCoils("A @ 12: 0, 1", "B @ 4: 0, x, 1");
    transformer.setView(ToroidalTransformer.View.BOTTOM);
    transformer.setAngle(Angle.of(35));
    Point2D[] before = points();
    Point2D pivot = new Point2D.Double(500, 300);
    AngledComponentTransformer rotation = new AngledComponentTransformer();

    for (int turn = 0; turn < 4; turn++) {
      rotation.rotate(transformer, pivot, 1);
      Point2D[] rotated = points();
      transformer.updateControlPoints();
      for (int i = 0; i < rotated.length; i++) {
        assertPoint(rotated[i].getX(), rotated[i].getY(), i);
      }
      assertEquals(4, transformer.getCoils()[1].getPosition());
    }

    for (int i = 0; i < before.length; i++) {
      assertPoint(before[i].getX(), before[i].getY(), i);
    }
  }

  @Test
  public void coilsAtTheSamePositionSitSideBySide() {
    setCoils("A @ 12: 0, 1", "B @ 6: 0, 1", "C @ 12: 0, 1");
    double slot = transformer.getLeadSpacing().convertToPixels() / RADIUS;

    // A takes slots -2 and -1, C takes 1 and 2
    double[] slots = {-2, -1, 1, 2};
    int[] indexes = {1, 2, 5, 6};
    for (int i = 0; i < slots.length; i++) {
      assertPoint(Math.sin(slots[i] * slot) * RADIUS, -Math.cos(slots[i] * slot) * RADIUS,
          indexes[i]);
    }
  }

  @Test
  public void centerStaysWhileTheTransformerChanges() {
    transformer.setControlPoint(new Point2D.Double(300, 400), 0);

    setCoils("A @ 7: 0, 1, 2, 3, 4");
    transformer.setDiameter(new Size(100d, SizeUnit.mm));
    transformer.setView(ToroidalTransformer.View.BOTTOM);
    transformer.setAngle(Angle.of(45));

    assertPoint(300, 400, 0);
  }

  @Test
  public void coilsSurviveSaving() {
    setCoils("Primary @ 12: 0, 115, 230", "HT @ 5, 150mA: 275, CT, 275");

    ToroidalTransformer loaded = (ToroidalTransformer) ProjectFileManager.xStreamSerializer
        .fromXML(ProjectFileManager.xStreamSerializer.toXML(transformer));

    assertArrayEquals(transformer.getCoils(), loaded.getCoils());
    assertEquals(transformer.getControlPointCount(), loaded.getControlPointCount());
    for (int i = 0; i < loaded.getControlPointCount(); i++) {
      // coordinates are rounded when saved
      assertEquals(0, transformer.getControlPoint(i).distance(loaded.getControlPoint(i)), 0.02);
    }
  }

  @Test
  public void aCopyWithOtherCoilsDiffers() throws CloneNotSupportedException {
    ToroidalTransformer copy = (ToroidalTransformer) transformer.clone();
    assertTrue(transformer.equalsTo(copy));

    copy.setCoils(new Coil[] {Coil.parse("Primary @ 1: 0, 230")});

    assertFalse(transformer.equalsTo(copy));
    assertEquals(4, transformer.getCoils().length);
  }

  @Test
  public void bomListsIdenticalTransformersTogether() {
    transformer.setName("T1");
    setCoils("Primary @ 12: 0, 230", "HT @ 5, 150mA: 275, CT, 275");
    ToroidalTransformer same = new ToroidalTransformer();
    same.setName("T2");
    same.setCoils(transformer.getCoils());
    ToroidalTransformer other = new ToroidalTransformer();
    other.setName("T3");

    List<BomEntry> bom = BomMaker.getInstance().createBom(List.of(transformer, same, other));

    assertEquals(2, bom.size());
    assertEquals("T1, T2", bom.get(0).getName());
    assertEquals("50 VA; Primary 0-230 @12:00; HT 275-CT-275 150mA @5:00",
        bom.get(0).getValue());
  }

  @Test
  public void coilTextRoundTrips() {
    Coil coil = new Coil("Heater 1", 7, "0", "5", "6.3");

    assertEquals("Heater 1 @ 7: 0, 5, 6.3", coil.toString());
    assertEquals(coil, Coil.parse(coil.toString()));
    assertNotEquals(coil, Coil.parse("Heater 1 @ 8: 0, 5, 6.3"));
    assertNotEquals(coil, Coil.parse("Heater 1 @ 7, 3A: 0, 5, 6.3"));
  }

  @Test
  public void coilTextCarriesTheCurrent() {
    Coil coil = new Coil("HT", 5, new Current(150d, CurrentUnit.mA), "275", "CT", "275");

    assertEquals("HT @ 5, 150mA: 275, CT, 275", coil.toString());
    assertEquals(coil, Coil.parse(coil.toString()));
    assertEquals("1.67A", Coil.parse("Sec @ 6, 1.67 a: 0, 15").getCurrentAsText());
    assertEquals("", Coil.parse("Pri @ 12: 0, 115").getCurrentAsText());
  }

  @Test(expected = IllegalArgumentException.class)
  public void currentNeedsAUnit() {
    Coil.parse("HT @ 5, 150: 275, CT, 275");
  }

  @Test(expected = IllegalArgumentException.class)
  public void currentMustBePositive() {
    Coil.parse("HT @ 5, 0A: 275, CT, 275");
  }

  @Test(expected = IllegalArgumentException.class)
  public void coilNeedsTwoLeads() {
    Coil.parse("Heater @ 7: 0");
  }

  @Test(expected = IllegalArgumentException.class)
  public void coilNeedsAnHour() {
    Coil.parse("Heater @ 13: 0, 6.3");
  }

  @Test
  public void modelSetsRatingSizeAndCoils() {
    Set<String> models = new HashSet<String>();
    String[] row = null;
    for (String[] line : DatasheetService.getInstance().loadDatasheet(ToroidalTransformer.class)) {
      assertTrue(line[2], models.add(line[2]));
      if ("MCTA060/12".equals(line[2])) {
        row = line;
      }
    }
    assertEquals(65, models.size());

    setCoils("A @ 2: 0, 1", "B @ 5: 0, 1, 2", "C @ 8: 0, 1");
    transformer.applyModel(row);

    assertEquals(60, transformer.getCoreVA());
    assertEquals("MCTA060/12 60 VA; Pri 1 0-115 @2:00; Pri 2 0-115 @2:00; "
        + "Sec 1 0-12 2.5A @8:00; Sec 2 0-12 2.5A @8:00", transformer.getValueForDisplay());
    assertEquals(new Size(91.5d, SizeUnit.mm), transformer.getDiameter());
    assertEquals(new Size(70d, SizeUnit.mm), transformer.getPlateDiameter());
    assertEquals("Pri 1 @ 2: 0, 115", transformer.getCoils()[0].toString());
    assertEquals("Sec 2 @ 8, 2.5A: 0, 12", transformer.getCoils()[3].toString());
  }

  private void setCoils(String... coils) {
    Coil[] parsed = new Coil[coils.length];
    for (int i = 0; i < coils.length; i++) {
      parsed[i] = Coil.parse(coils[i]);
    }
    transformer.setCoils(parsed);
  }

  private Point2D[] points() {
    Point2D[] points = new Point2D[transformer.getControlPointCount()];
    for (int i = 0; i < points.length; i++) {
      points[i] = (Point2D) transformer.getControlPoint(i).clone();
    }
    return points;
  }

  private void assertPoint(double x, double y, int index) {
    assertEquals("x of " + index, x, transformer.getControlPoint(index).getX(), DELTA);
    assertEquals("y of " + index, y, transformer.getControlPoint(index).getY(), DELTA);
  }
}
