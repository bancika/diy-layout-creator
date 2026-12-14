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
package org.diylc.netlist;

import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

import org.diylc.core.IDIYComponent;
import org.diylc.core.ITopMountedPinComponent;
import org.diylc.presenter.Connection;
import org.diylc.presenter.ContinuityArea;
import org.diylc.testcomponents.OnePointTestComponent;

public class NetlistBuilderTest {

  @Test
  public void pointsAcrossACellBoundaryAreConnected() {
    // 522 snaps to 524 and 520 snaps to 520, yet the two are only 2px apart
    Assert.assertEquals(1, buildWire(new Point2D.Double(522, 620)).getGroups().size());
  }

  @Test
  public void pointsFurtherThanEpsAreNotConnected() {
    Assert.assertTrue(buildWire(new Point2D.Double(525, 620)).getGroups().isEmpty());
  }

  @Test
  public void pinsOnAContinuityAreaAreConnected() {
    OnePointTestComponent first =
        new OnePointTestComponent("First", "1", new Point2D.Double(100, 100));
    OnePointTestComponent second =
        new OnePointTestComponent("Second", "1", new Point2D.Double(300, 100));
    Assert.assertEquals(1, buildOnStrip(first, second, new ArrayList<>()).getGroups().size());
  }

  @Test
  public void topMountedPinsDoNotConnectToAContinuityArea() {
    // like the ICSP header of a board sitting on a breadboard row: the header is above the row
    TopMountedPinTestComponent topMounted =
        new TopMountedPinTestComponent("TopMounted", "1", new Point2D.Double(100, 100));
    OnePointTestComponent second =
        new OnePointTestComponent("Second", "1", new Point2D.Double(300, 100));
    Assert.assertTrue(buildOnStrip(topMounted, second, new ArrayList<>()).getGroups().isEmpty());
  }

  @Test
  public void topMountedPinsStillConnectToWiresEndingOnThem() {
    TopMountedPinTestComponent topMounted =
        new TopMountedPinTestComponent("TopMounted", "1", new Point2D.Double(100, 100));
    OnePointTestComponent far = new OnePointTestComponent("Far", "1", new Point2D.Double(800, 800));
    List<Connection> wire = Arrays.asList(
        new Connection(new Point2D.Double(100, 100), new Point2D.Double(800, 800), 0));
    Netlist netlist = buildOnStrip(topMounted, far, wire);
    Assert.assertEquals(1, netlist.getGroups().size());
    Assert.assertEquals(2, netlist.getGroups().iterator().next().getNodes().size());
  }

  private List<ContinuityArea> strip() {
    // a contact strip such as a breadboard row, under the points at (100, 100) and (300, 100)
    return Arrays.asList(new ContinuityArea(0, new Area(new Rectangle2D.Double(90, 95, 220, 10))));
  }

  private Netlist buildOnStrip(IDIYComponent<?> first, IDIYComponent<?> second,
      List<Connection> connections) {
    List<IDIYComponent<?>> components = Arrays.asList(first, second);
    List<Node> nodes = Arrays.asList(new Node(first, 0), new Node(second, 0));
    return NetlistBuilder.buildNetlist(components, nodes, strip(), connections);
  }

  private Netlist buildWire(Point2D pinPoint) {
    OnePointTestComponent pin = new OnePointTestComponent("Pin", "1", pinPoint);
    OnePointTestComponent far = new OnePointTestComponent("Far", "1", new Point2D.Double(800, 800));
    List<IDIYComponent<?>> components = Arrays.asList(pin, far);
    List<Node> nodes = Arrays.asList(new Node(pin, 0), new Node(far, 0));
    List<Connection> connections = Arrays.asList(
        new Connection(new Point2D.Double(520, 620), new Point2D.Double(800, 800), 0));
    return NetlistBuilder.buildNetlist(components, nodes, new ArrayList<>(), connections);
  }

  private static class TopMountedPinTestComponent extends OnePointTestComponent
      implements ITopMountedPinComponent {

    private static final long serialVersionUID = 1L;

    TopMountedPinTestComponent(String name, String nodeName, Point2D point) {
      super(name, nodeName, point);
    }

    @Override
    public boolean isControlPointTopMounted(int index) {
      return true;
    }
  }
}
