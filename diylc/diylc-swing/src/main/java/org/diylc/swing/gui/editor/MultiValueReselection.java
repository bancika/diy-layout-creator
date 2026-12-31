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
package org.diylc.swing.gui.editor;

import javax.swing.JComboBox;

import org.diylc.common.PropertyWrapper;

/**
 * Lets the user apply the value that a combo box already shows to all the selected components, by
 * picking it from the list again. Combo boxes do not report that as a change of the selected item.
 * 
 * @author Branislav Stojkovic
 */
class MultiValueReselection {

  private MultiValueReselection() {}

  static void install(JComboBox<?> comboBox, PropertyWrapper property, Runnable applySelection) {
    comboBox.addActionListener(e -> {
      // editable combo boxes also fire when Enter is pressed in the text field, which must not
      // overwrite values that the user did not pick
      if (!property.isUnique() && !property.isChanged() && comboBox.isPopupVisible()) {
        applySelection.run();
      }
    });
  }
}
