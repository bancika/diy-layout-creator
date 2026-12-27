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
import java.awt.geom.Rectangle2D;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import org.diylc.TestConfiguration;
import org.diylc.common.IComponentTransformer;
import org.diylc.components.boards.AbstractBoard.BoardSizingMode;
import org.diylc.components.transform.ChassisPanelTransformer;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.serialization.ProjectFileManager;

public class ChassisPanelSizingTest {

  private static final double TOLERANCE = 1e-3;
  private static final Size LENGTH = new Size(3d, SizeUnit.in);
  private static final Size WIDTH = new Size(2d, SizeUnit.in);
  private static final double L = LENGTH.convertToPixels();
  private static final double W = WIDTH.convertToPixels();

  @Before
  public void setUp() {
    TestConfiguration.initialize();
  }

  @Test
  public void opposingPointsReportTheSizeBetweenTheCorners() {
    ChassisPanel enclosure = enclosureAt(100, 100);
    enclosure.setControlPoint(new Point2D.Double(100 + L, 100 + W), 1);

    Assert.assertEquals(BoardSizingMode.TwoPoints, enclosure.getMode());
    Assert.assertEquals(L, enclosure.getLength().convertToPixels(), TOLERANCE);
    Assert.assertEquals(W, enclosure.getWidth().convertToPixels(), TOLERANCE);
    Assert.assertEquals(VisibilityPolicy.WHEN_SELECTED,
        enclosure.getControlPointVisibilityPolicy(0));
  }

  @Test
  public void dimensionsSetBeforeTheModeResizeTheTopPanel() {
    ChassisPanel enclosure = enclosureAt(100, 100);
    enclosure.setLength(LENGTH);
    enclosure.setWidth(WIDTH);
    enclosure.setMode(BoardSizingMode.Explicit);

    assertTopPanel(enclosure, 100, 100, L, W);
    Assert.assertEquals(VisibilityPolicy.NEVER, enclosure.getControlPointVisibilityPolicy(0));
  }

  @Test
  public void dimensionsSetAfterTheModeResizeTheTopPanel() {
    ChassisPanel enclosure = explicitAt(100, 100);

    assertTopPanel(enclosure, 100, 100, L, W);
  }

  @Test
  public void aDimensionThatIsNotSetKeepsItsSize() {
    ChassisPanel enclosure = enclosureAt(100, 100);
    double width = enclosure.getTopPanel().getHeight();
    enclosure.setMode(BoardSizingMode.Explicit);
    enclosure.setLength(LENGTH);
    enclosure.setWidth(new Size(0d, SizeUnit.mm));

    assertTopPanel(enclosure, 100, 100, L, width);
  }

  @Test
  public void sidesFollowTheExplicitSize() {
    ChassisPanel enclosure = explicitAt(0, 0);
    double height = enclosure.getHeight().convertToPixels();

    Rectangle2D right = enclosure.getSidePanels()[3];

    assertRect(new Rectangle2D.Double(L, 0, height, W), right);
  }

  @Test
  public void rotationSwapsTheExplicitDimensions() {
    for (int direction : new int[] {1, -1}) {
      ChassisPanel enclosure = explicitAt(100, 100);
      Point2D center = new Point2D.Double(100 + L / 2, 100 + W / 2);

      new ChassisPanelTransformer().rotate(enclosure, center, direction);

      Assert.assertEquals(WIDTH, enclosure.getLength());
      Assert.assertEquals(LENGTH, enclosure.getWidth());
      assertTopPanel(enclosure, center.getX() - W / 2, center.getY() - L / 2, W, L);
    }
  }

  @Test
  public void mirroringKeepsTheExplicitDimensions() {
    ChassisPanel enclosure = explicitAt(100, 100);

    new ChassisPanelTransformer().mirror(enclosure, new Point2D.Double(0, 0),
        IComponentTransformer.HORIZONTAL);

    assertTopPanel(enclosure, -100 - L, 100, L, W);
  }

  @Test
  public void aModelSetsTheExplicitDimensions() {
    ChassisPanel enclosure = explicitAt(100, 100);

    enclosure.applyModel(new String[] {"1441", "Test", "10 in", "6 in", "2 in"});

    Assert.assertEquals(new Size(10d, SizeUnit.in), enclosure.getLength());
    Assert.assertEquals(new Size(6d, SizeUnit.in), enclosure.getWidth());
    assertTopPanel(enclosure, 100, 100, enclosure.getLength().convertToPixels(),
        enclosure.getWidth().convertToPixels());
  }

  @Test
  public void explicitSizeSurvivesSaving() {
    String xml = ProjectFileManager.xStreamSerializer.toXML(explicitAt(100, 100));

    ChassisPanel reloaded = (ChassisPanel) ProjectFileManager.xStreamSerializer.fromXML(xml);

    Assert.assertEquals(BoardSizingMode.Explicit, reloaded.getMode());
    Assert.assertEquals(LENGTH, reloaded.getLength());
    assertTopPanel(reloaded, 100, 100, L, W);
  }

  @Test
  public void anOldFileIsSizedByItsCorners() {
    ChassisPanel original = new ChassisPanel();
    original.setControlPoint(new Point2D.Double(L, W), 1);
    String xml = ProjectFileManager.xStreamSerializer.toXML(original)
        .replaceAll("\\s*<mode>[^<]*</mode>", "");
    Assert.assertFalse(xml, xml.contains("<mode"));
    Assert.assertFalse(xml, xml.contains("<length"));

    ChassisPanel reloaded = (ChassisPanel) ProjectFileManager.xStreamSerializer.fromXML(xml);

    Assert.assertEquals(BoardSizingMode.TwoPoints, reloaded.getMode());
    Assert.assertEquals(L, reloaded.getLength().convertToPixels(), TOLERANCE);
    assertTopPanel(reloaded, 0, 0, L, W);
  }

  private static ChassisPanel enclosureAt(double x, double y) {
    ChassisPanel enclosure = new ChassisPanel();
    Point2D second = enclosure.getControlPoint(1);
    enclosure.setControlPoint(new Point2D.Double(second.getX() + x, second.getY() + y), 1);
    enclosure.setControlPoint(new Point2D.Double(x, y), 0);
    return enclosure;
  }

  private static ChassisPanel explicitAt(double x, double y) {
    ChassisPanel enclosure = enclosureAt(x, y);
    enclosure.setMode(BoardSizingMode.Explicit);
    enclosure.setLength(LENGTH);
    enclosure.setWidth(WIDTH);
    return enclosure;
  }

  private static void assertTopPanel(ChassisPanel enclosure, double x, double y, double width,
      double height) {
    assertRect(new Rectangle2D.Double(x, y, width, height), enclosure.getTopPanel());
    Point2D first = enclosure.getControlPoint(0);
    Point2D second = enclosure.getControlPoint(1);
    Rectangle2D corners = new Rectangle2D.Double();
    corners.setFrameFromDiagonal(first, second);
    assertRect(enclosure.getTopPanel(), corners);
  }

  private static void assertRect(Rectangle2D expected, Rectangle2D actual) {
    Assert.assertEquals(expected.getX(), actual.getX(), TOLERANCE);
    Assert.assertEquals(expected.getY(), actual.getY(), TOLERANCE);
    Assert.assertEquals(expected.getWidth(), actual.getWidth(), TOLERANCE);
    Assert.assertEquals(expected.getHeight(), actual.getHeight(), TOLERANCE);
  }
}
