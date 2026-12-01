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
package org.diylc.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.awt.image.MultiResolutionImage;

import javax.swing.Icon;

import org.junit.Test;

import org.diylc.common.INetlistAnalyzer;

public class IconLoaderTest {

  @Test
  public void testEveryIconLoads() {
    for (IconLoader icon : IconLoader.values()) {
      assertNotNull(icon.name(), icon.getIcon());
    }
  }

  // SummarizeNetlistAction resolves these by name, and an unknown one takes the whole Analyze menu
  // down with it
  @Test
  public void testEveryNetlistAnalyzerIconExists() throws ReflectiveOperationException {
    for (INetlistAnalyzer analyzer : ReflectionUtils.getIndexedInstances(INetlistAnalyzer.class)) {
      assertNotNull(analyzer.getName(), Enum.valueOf(IconLoader.class, analyzer.getIconName()));
    }
  }

  @Test
  public void testSvgIconsPaintAtRequestedSize() {
    Icon icon = IconLoader.Copy.getIcon(32);
    assertEquals(32, icon.getIconWidth());
    assertEquals(32, icon.getIconHeight());
    assertTrue(IconLoader.Copy.getImage() instanceof MultiResolutionImage);

    BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
    icon.paintIcon(null, image.createGraphics(), 0, 0);
    boolean painted = false;
    for (int x = 0; x < 32 && !painted; x++) {
      for (int y = 0; y < 32 && !painted; y++) {
        painted = (image.getRGB(x, y) >>> 24) != 0;
      }
    }
    assertTrue("currentColor must be replaced or nothing is painted", painted);
  }

  @Test
  public void testCompactArcFlagsAreSeparated() {
    assertEquals("<path d=\"M 9 9.5a 3 2.5 0 0 1 6 0c 0 2 -2 2 -3 3.5\"/>",
        SvgIcon.separateArcFlags("<path d=\"M9 9.5a3 2.5 0 016 0c0 2-2 2-3 3.5\"/>"));
  }
}
