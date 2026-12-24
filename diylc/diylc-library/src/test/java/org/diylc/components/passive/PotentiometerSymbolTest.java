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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;

import org.diylc.core.measures.Resistance;
import org.diylc.core.measures.ResistanceUnit;
import org.diylc.serialization.ProjectFileManager;

public class PotentiometerSymbolTest {

  @Test
  public void testLegacyTextIsConverted() {
    assertConverted("500K", 500, ResistanceUnit.K, Taper.LIN);
    assertConverted("1M", 1, ResistanceUnit.M, Taper.LIN);
    assertConverted("100\u03A9", 100, ResistanceUnit.R, Taper.LIN);
    assertConverted("4K7", 4.7, ResistanceUnit.K, Taper.LIN);
    assertConverted("A500K", 500, ResistanceUnit.K, Taper.LOG);
    assertConverted("B10K", 10, ResistanceUnit.K, Taper.LIN);
    assertConverted("A1M", 1, ResistanceUnit.M, Taper.LOG);
    assertConverted("1MA", 1, ResistanceUnit.M, Taper.LOG);
    assertConverted("5kB", 5, ResistanceUnit.K, Taper.LIN);
    assertConverted("4MC", 4, ResistanceUnit.M, Taper.REV_LOG);
    assertConverted("25KL", 25, ResistanceUnit.K, Taper.LIN);
    assertConverted("250K (A)", 250, ResistanceUnit.K, Taper.LOG);
    assertConverted("100K LOG", 100, ResistanceUnit.K, Taper.LOG);
    assertConverted("50k lin", 50, ResistanceUnit.K, Taper.LIN);
    assertConverted("4M Rev Log", 4, ResistanceUnit.M, Taper.REV_LOG);
    assertConverted("500K antilog", 500, ResistanceUnit.K, Taper.REV_LOG);
  }

  @Test
  public void testOtherTextStaysAsLabel() {
    for (String text : new String[] {"", "Volume", "100", "250k trim", "10K/25K", "2x500K"}) {
      PotentiometerSymbol symbol = load("<value>" + text + "</value>");
      assertNull(text, symbol.getValue());
      assertEquals(Taper.LIN, symbol.getTaper());
      assertEquals(text, symbol.getValueForDisplay());
    }
  }

  @Test
  public void testLabelKeepsOldTextUntilEdited() {
    PotentiometerSymbol symbol = load("<value>A500K</value>");
    symbol.setValue(symbol.getValue());
    symbol.setTaper(symbol.getTaper());
    assertEquals("A500K", symbol.getValueForDisplay());

    symbol.setValue(new Resistance(250d, ResistanceUnit.K));
    assertEquals("250K Log", symbol.getValueForDisplay());

    symbol = load("<value>A500K</value>");
    symbol.setTaper(Taper.LIN);
    assertEquals("500K Lin", symbol.getValueForDisplay());
  }

  @Test
  public void testClearedValueDoesNotComeBack() {
    PotentiometerSymbol symbol = load("<value>A500K</value>");
    symbol.setValue(null);
    assertNull(symbol.getValue());
    assertEquals("", symbol.getValueForDisplay());
  }

  @Test
  public void testRoundTrip() {
    PotentiometerSymbol symbol = new PotentiometerSymbol();
    symbol.setValue(new Resistance(1d, ResistanceUnit.M));
    symbol.setTaper(Taper.LOG);

    String xml = xStream().toXML(symbol);
    PotentiometerSymbol copy = (PotentiometerSymbol) xStream().fromXML(xml);
    assertFalse(xml, xml.contains("<value>"));
    assertEquals(symbol.getValue(), copy.getValue());
    assertEquals(Taper.LOG, copy.getTaper());
  }

  private static void assertConverted(String text, double value, ResistanceUnit unit, Taper taper) {
    PotentiometerSymbol symbol = load("<value>" + text + "</value>");
    assertEquals(text, new Resistance(value, unit), symbol.getValue());
    assertEquals(text, taper, symbol.getTaper());
    assertEquals(text, symbol.getValueForDisplay());
  }

  private static PotentiometerSymbol load(String fields) {
    return (PotentiometerSymbol) xStream().fromXML("<diylc.passive.PotentiometerSymbol>" + fields
        + "</diylc.passive.PotentiometerSymbol>");
  }

  private static XStream xStream() {
    XStream xStream = new XStream(new DomDriver("UTF-8"));
    ProjectFileManager.configure(xStream);
    return xStream;
  }
}
