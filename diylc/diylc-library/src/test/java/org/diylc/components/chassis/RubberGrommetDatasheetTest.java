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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.presenter.DatasheetService;
import org.junit.Assert;
import org.junit.Test;

/**
 * Rows of the grommet datasheet and the one a new grommet starts from.
 */
public class RubberGrommetDatasheetTest {

  private static final double TOLERANCE = 1e-6;

  private static List<String[]> datasheet() {
    return DatasheetService.getInstance().loadDatasheet(RubberGrommet.class);
  }

  private static double inches(String text) {
    double total = 0;
    for (String part : text.replace(" in", "").split("-")) {
      String[] fraction = part.split("/");
      total += Double.parseDouble(fraction[0])
          / (fraction.length > 1 ? Double.parseDouble(fraction[1]) : 1);
    }
    return total;
  }

  @Test
  public void everyRowIsAGrommet() {
    Set<String> models = new HashSet<String>();
    for (String[] row : datasheet()) {
      Assert.assertEquals(String.join(",", row), 6, row.length);
      Assert.assertTrue(row[2], models.add(row[2]));
      RubberGrommet grommet = new RubberGrommet(row);
      Assert.assertEquals(row[2], grommet.getValueForDisplay());
      Size hole = grommet.getHoleDiameter();
      Assert.assertTrue(row[2], grommet.getInnerDiameter().compareTo(hole) < 0);
      Assert.assertTrue(row[2], grommet.getOuterDiameter().compareTo(hole) > 0);
    }
  }

  @Test
  public void holeIsListedUnderItsOwnSize() {
    for (String[] row : datasheet()) {
      Size hole = Size.parseSize(row[3]);
      if (hole.getUnit() == SizeUnit.in) {
        Assert.assertEquals(row[2], hole.getValue(), inches(row[1]), TOLERANCE);
      } else {
        Assert.assertEquals(row[2], row[3], row[1]);
      }
    }
  }

  @Test
  public void aNewGrommetIsTheDefaultModel() {
    String[] row = datasheet().stream().filter(r -> r[2].equals(RubberGrommet.DEFAULT_MODEL))
        .findFirst().get();
    RubberGrommet grommet = new RubberGrommet();
    RubberGrommet fromDatasheet = new RubberGrommet(row);

    Assert.assertEquals(fromDatasheet.getValue(), grommet.getValue());
    Assert.assertEquals(fromDatasheet.getHoleDiameter(), grommet.getHoleDiameter());
    Assert.assertEquals(fromDatasheet.getOuterDiameter(), grommet.getOuterDiameter());
    Assert.assertEquals(fromDatasheet.getInnerDiameter(), grommet.getInnerDiameter());
  }
}
