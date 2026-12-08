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
import org.diylc.components.passive.ResistorSymbol;
import org.diylc.core.Project;
import org.diylc.netlist.Group;
import org.diylc.netlist.Netlist;
import org.diylc.netlist.NetlistBuilder;
import org.diylc.netlist.NetlistException;
import org.junit.Before;
import org.junit.Test;

public class LineContinuityTest {

  @Before
  public void setUp() {
    TestConfiguration.initialize();
  }

  @Test
  public void testSolidLineConnectsItsEnds() {
    assertTrue(new Line().arePointsConnected(0, 1));
  }

  @Test
  public void testArrowedLineConnectsNothing() {
    Line start = new Line();
    start.setArrowStart(true);
    assertFalse(start.arePointsConnected(0, 1));

    Line end = new Line();
    end.setArrowEnd(true);
    assertFalse(end.arePointsConnected(0, 1));
  }

  @Test
  public void testDashedAndDottedLinesConnectNothing() {
    Line dashed = new Line();
    dashed.setStyle(LineStyle.DASHED);
    assertFalse(dashed.arePointsConnected(0, 1));

    Line dotted = new Line();
    dotted.setStyle(LineStyle.DOTTED);
    assertFalse(dotted.arePointsConnected(0, 1));
  }

  @Test
  public void testSolidLineJoinsSymbolsInTheNetlist() throws NetlistException {
    assertTrue(areResistorsJoined(new Line()));
  }

  @Test
  public void testArrowedLineLeavesSymbolsApartInTheNetlist() throws NetlistException {
    Line line = new Line();
    line.setArrowEnd(true);
    assertFalse(areResistorsJoined(line));
  }

  // R1 and R2 sit side by side with a gap that only the line bridges
  private static boolean areResistorsJoined(Line line) throws NetlistException {
    ResistorSymbol r1 = createResistor(new Point2D.Double(0, 0), new Point2D.Double(100, 0));
    ResistorSymbol r2 = createResistor(new Point2D.Double(200, 0), new Point2D.Double(300, 0));
    line.setControlPoint(new Point2D.Double(100, 0), 0);
    line.setControlPoint(new Point2D.Double(200, 0), 1);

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
