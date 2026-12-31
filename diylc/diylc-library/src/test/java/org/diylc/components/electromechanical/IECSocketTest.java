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
package org.diylc.components.electromechanical;

import static org.junit.Assert.assertEquals;

import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.lang.reflect.Field;

import org.diylc.components.electromechanical.IECSocket.Mount;
import org.diylc.components.electromechanical.IECSocket.SocketType;
import org.junit.Test;

public class IECSocketTest {

  @Test
  public void onlyBoltOnSocketsHaveMountingHoles() {
    for (SocketType type : SocketType.values()) {
      IECSocket socket = new IECSocket();
      socket.setType(type);
      assertEquals(type.name(), 2, countHoles(socket));
      socket.setMount(Mount.PUSH_FIT);
      assertEquals(type.name(), 0, countHoles(socket));
    }
  }

  @Test
  public void mountDoesNotMoveTheLugs() {
    for (SocketType type : SocketType.values()) {
      IECSocket boltOn = new IECSocket();
      boltOn.setType(type);
      IECSocket pushFit = new IECSocket();
      pushFit.setType(type);
      pushFit.setMount(Mount.PUSH_FIT);
      for (int i = 0; i < boltOn.getControlPointCount(); i++) {
        assertEquals(boltOn.getControlPoint(i), pushFit.getControlPoint(i));
      }
    }
  }

  @Test
  public void socketsSavedWithoutAMountKeepTheirShape() throws Exception {
    assertEquals(Mount.BOLT_ON, savedWithoutMount(SocketType.PLAIN).getMount());
    assertEquals(Mount.BOLT_ON, savedWithoutMount(SocketType.FUSED).getMount());
    assertEquals(Mount.PUSH_FIT, savedWithoutMount(SocketType.FUSED_AND_SWITCHED).getMount());
  }

  @Test
  public void changingTheTypeKeepsTheMount() throws Exception {
    IECSocket socket = savedWithoutMount(SocketType.FUSED_AND_SWITCHED);
    socket.setType(SocketType.PLAIN);
    assertEquals(Mount.PUSH_FIT, socket.getMount());
  }

  private static IECSocket savedWithoutMount(SocketType type) throws Exception {
    IECSocket socket = new IECSocket();
    socket.setType(type);
    Field mount = IECSocket.class.getDeclaredField("mount");
    mount.setAccessible(true);
    mount.set(socket, null);
    return socket;
  }

  private static int countHoles(IECSocket socket) {
    Area flange = socket.getBody()[0];
    Rectangle2D bounds = flange.getBounds2D();
    int holes = 0;
    boolean inside = false;
    boolean pastEdge = false;
    for (double x = bounds.getMinX(); x < bounds.getMaxX(); x += 0.25) {
      boolean solid = flange.contains(new Point2D.Double(x, bounds.getCenterY() + 0.1));
      if (solid && pastEdge && !inside) {
        holes++;
      }
      inside = solid;
      pastEdge |= solid;
    }
    return holes;
  }
}
