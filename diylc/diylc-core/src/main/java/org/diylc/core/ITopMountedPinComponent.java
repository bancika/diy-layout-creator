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
package org.diylc.core;

/**
 * Interface for components with pins mounted on top of the board, such as the ICSP header of an
 * Arduino Nano. A top-mounted pin connects to the wires and leads that end on it, but not to the
 * breadboard contacts, pads or copper underneath it, which it never reaches on the real part.
 * 
 * @author Branislav Stojkovic
 */
public interface ITopMountedPinComponent {

  /**
   * @param index control point index
   * @return true if the control point is a top-mounted pin
   */
  boolean isControlPointTopMounted(int index);
}
