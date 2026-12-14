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
package org.diylc.components.connectivity;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.List;

import org.diylc.TestConfiguration;
import org.diylc.common.LineStyle;
import org.diylc.components.AbstractCurvedComponent.PointCount;
import org.diylc.components.passive.ResistorSymbol;
import org.diylc.core.IDIYComponent;
import org.diylc.core.Project;
import org.diylc.netlist.Group;
import org.diylc.netlist.Netlist;
import org.diylc.netlist.NetlistBuilder;
import org.diylc.netlist.NetlistException;
import org.junit.Before;
import org.junit.Test;

public class SchematicLineContinuityTest {

  private static final Point2D GAP_START = new Point2D.Double(100, 0);
  private static final Point2D GAP_END = new Point2D.Double(200, 0);

  @Before
  public void setUp() {
    TestConfiguration.initialize();
  }

  @Test
  public void testStraightLineJoinsSymbols() throws NetlistException {
    assertTrue(areResistorsJoined(straightLine()));
  }

  @Test
  public void testStraightLineWithArrowsAndDashesStillJoinsSymbols() throws NetlistException {
    StraightLine line = straightLine();
    line.setArrowStart(true);
    line.setArrowEnd(true);
    line.setStyle(LineStyle.DASHED);
    assertTrue(areResistorsJoined(line));
  }

  @Test
  public void testCurvedLineJoinsSymbols() throws NetlistException {
    assertTrue(areResistorsJoined(curvedLine()));
  }

  @Test
  public void testCurvedLineWithArrowsAndDotsStillJoinsSymbols() throws NetlistException {
    CurvedLine line = curvedLine();
    line.setArrowStart(true);
    line.setArrowEnd(true);
    line.setStyle(LineStyle.DOTTED);
    assertTrue(areResistorsJoined(line));
  }

  @Test
  public void testCurveHandlesDoNotConnect() {
    CurvedLine line = curvedLine();
    assertTrue(line.arePointsConnected(0, 3));
    assertFalse(line.arePointsConnected(0, 1));
    assertFalse(line.arePointsConnected(1, 2));
  }

  @Test
  public void testLineConnectsNothing() throws NetlistException {
    Line line = new Line();
    line.setControlPoint(GAP_START, 0);
    line.setControlPoint(GAP_END, 1);
    assertFalse(areResistorsJoined(line));
  }

  private static StraightLine straightLine() {
    StraightLine line = new StraightLine();
    line.setControlPoint(GAP_START, 0);
    line.setControlPoint(GAP_END, 1);
    return line;
  }

  private static CurvedLine curvedLine() {
    CurvedLine line = new CurvedLine();
    line.setPointCount(PointCount.FOUR);
    line.setControlPoint(GAP_START, 0);
    line.setControlPoint(new Point2D.Double(130, 40), 1);
    line.setControlPoint(new Point2D.Double(170, 40), 2);
    line.setControlPoint(GAP_END, 3);
    return line;
  }

  // R1 and R2 sit side by side with a gap that only the line under test can bridge
  private static boolean areResistorsJoined(IDIYComponent<?> line) throws NetlistException {
    ResistorSymbol r1 = createResistor(new Point2D.Double(0, 0), GAP_START);
    ResistorSymbol r2 = createResistor(GAP_END, new Point2D.Double(300, 0));

    Project project = new Project();
    project.getComponents().add(r1);
    project.getComponents().add(r2);
    project.getComponents().add(line);

    List<Netlist> netlists =
        NetlistBuilder.extractNetlists(false, project, Collections.emptyList());
    for (Group group : netlists.get(0).getGroups()) {
      boolean hasR1 = group.getNodes().stream()
          .anyMatch(node -> node.getComponent() == r1 && node.getPointIndex() == 1);
      boolean hasR2 = group.getNodes().stream()
          .anyMatch(node -> node.getComponent() == r2 && node.getPointIndex() == 0);
      if (hasR1 && hasR2) {
        return true;
      }
    }
    return false;
  }

  private static ResistorSymbol createResistor(Point2D start, Point2D end) {
    ResistorSymbol resistor = new ResistorSymbol();
    resistor.setControlPoint(start, 0);
    resistor.setControlPoint(end, 1);
    return resistor;
  }
}
