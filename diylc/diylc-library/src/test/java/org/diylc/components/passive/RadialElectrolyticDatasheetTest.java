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

import java.util.List;

import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.presenter.DatasheetService;
import org.junit.Assert;
import org.junit.Test;

public class RadialElectrolyticDatasheetTest {

  @Test
  public void modelSetsDiameterAndHeight() {
    String[] row = null;
    List<String[]> datasheet =
        DatasheetService.getInstance().loadDatasheet(RadialElectrolytic.class);
    for (String[] candidate : datasheet) {
      if (String.join(",", candidate).startsWith("Panasonic FC,35 V,1000 uF,")) {
        row = candidate;
      }
    }
    Assert.assertNotNull(row);

    RadialElectrolytic capacitor = new RadialElectrolytic();
    capacitor.applyModel(row);

    // a 12.5 x 25 mm can
    Assert.assertEquals(new Size(12.5d, SizeUnit.mm), capacitor.getLength());
    Assert.assertEquals(new Size(25d, SizeUnit.mm), capacitor.getHeight());
    Assert.assertEquals(new Size(5d, SizeUnit.mm), capacitor.getPinSpacing());
  }
}
