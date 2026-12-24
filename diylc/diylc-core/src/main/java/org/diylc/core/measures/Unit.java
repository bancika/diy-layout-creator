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

public interface Unit {

  double getFactor();

  /**
   * The text that follows a value in a SPICE netlist. SPICE ignores case and reads the first letters
   * as a scale factor, so a unit whose display text would be read as a different scale overrides
   * this. For example, "M" means milli and mega is written "MEG".
   */
  default String getSpiceSuffix() {
    return toString();
  }
}
