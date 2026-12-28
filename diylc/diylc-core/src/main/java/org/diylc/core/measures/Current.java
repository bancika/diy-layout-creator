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
package org.diylc.core.measures;

public class Current extends AbstractMeasure<CurrentUnit> {

  private static final long serialVersionUID = 1L;

  public Current(Double value, CurrentUnit unit) {
    super(value, unit);
    // TODO Auto-generated constructor stub
  }

  @Override
  public Current clone() throws CloneNotSupportedException {
    return new Current(value, unit);
  }

  public static Current parseCurrent(String value) {
    String text = value.trim();
    // amperes come last, as the smaller units end in A too
    for (CurrentUnit unit : CurrentUnit.values()) {
      int unitStart = text.length() - unit.toString().length();
      if (unitStart > 0 && text.substring(unitStart).equalsIgnoreCase(unit.toString())) {
        return new Current(parse(text.substring(0, unitStart).trim()), unit);
      }
    }
    throw new IllegalArgumentException("Could not parse current: " + value);
  }
}
