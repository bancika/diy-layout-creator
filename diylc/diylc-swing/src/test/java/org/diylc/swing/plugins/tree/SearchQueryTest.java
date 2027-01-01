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
package org.diylc.swing.plugins.tree;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class SearchQueryTest {

  @Test
  public void wordsMatchInAnyOrder() {
    assertTrue(matches("mallory 0.022uF", "Mallory 150", "400 V", "0.022 uF"));
    assertTrue(matches("0.022uF 400V mall", "Mallory 150", "400 V", "0.022 uF"));
    assertFalse(matches("mallory 0.022uF", "Mallory 150", "400 V", "0.1 uF"));
  }

  @Test
  public void valuesAreComparedAsNumbers() {
    for (String text : List.of("0.022uF", "0.022 uF", ".022uf", "0,022uF", "22nF", "22000 pF",
        "0.022\u00b5F")) {
      assertTrue(text, matches(text, "0.022 uF"));
    }
    assertTrue(matches("1kV", "1000 V"));
    assertFalse(matches("22uF", "220 uF"));
    assertFalse(matches("22uF", "0.022 uF"));
    assertFalse(matches("2uF", "2.2 uF"));
    assertFalse(matches("22uF", "22 V"));
  }

  @Test
  public void unfinishedWordsMatch() {
    assertTrue(matches("0.02", "0.022 uF"));
    assertTrue(matches("0.022u", "0.022 uF"));
    // read as volts and amps until the rest is typed
    assertTrue(matches("6v", "6V6GT"));
    assertTrue(matches("12a", "12AX7"));
  }

  @Test
  public void punctuationIsIgnored() {
    assertTrue(matches("el-34", "EL34"));
    assertTrue(matches("to92", "Transistor (TO-92)"));
    assertTrue(matches("dual opamp", "Op-Amp (Dual)"));
    assertTrue(matches("(rec", "(Recently Used)"));
  }

  @Test
  public void emptyQueryMatchesEverything() {
    assertTrue(new SearchQuery(null).isEmpty());
    assertTrue(matches(" ", "Resistor"));
  }

  private static boolean matches(String query, String... description) {
    return new SearchQuery(query).matches(List.of(description));
  }
}
