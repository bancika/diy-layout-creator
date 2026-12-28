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
package org.diylc.plugins.chatbot.service;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.diylc.TestConfiguration;
import org.diylc.components.passive.Coil;
import org.diylc.components.passive.ToroidalTransformer;
import org.diylc.presenter.ComponentProcessor;
import org.junit.Before;
import org.junit.Test;

public class AiPropertyApplierTest {

  private final List<String> warnings = new ArrayList<String>();
  private ToroidalTransformer transformer;

  @Before
  public void setUp() {
    TestConfiguration.initialize();
    transformer = new ToroidalTransformer();
  }

  @Test
  public void coilsAreReadFromText() {
    apply("Primary @ 12: 0, 115, 230 / HT @ 5: 275, CT, 275");

    assertEquals(new ArrayList<String>(), warnings);
    assertArrayEquals(new Coil[] {new Coil("Primary", 12, "0", "115", "230"),
        new Coil("HT", 5, "275", "CT", "275")}, transformer.getCoils());
  }

  @Test
  public void exportedCoilsReadBack() {
    Coil[] coils = transformer.getCoils();

    apply(ComponentCatalogGenerator.formatDefaultValue(coils));

    assertEquals(new ArrayList<String>(), warnings);
    assertArrayEquals(coils, transformer.getCoils());
  }

  @Test
  public void badCoilIsReportedAndChangesNothing() {
    Coil[] coils = transformer.getCoils();

    apply("Primary @ 15: 0, 230");

    assertEquals(1, warnings.size());
    assertTrue(warnings.get(0), warnings.get(0).contains("Coil position must be 1 to 12: 15"));
    assertArrayEquals(coils, transformer.getCoils());
  }

  private void apply(String coils) {
    new AiPropertyApplier(ComponentProcessor.getInstance(), warnings).apply(transformer,
        Map.of("Coils", coils));
  }
}
