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

import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.diylc.swingframework.ButtonDialog;

import org.diylc.common.PropertyWrapper;
import org.diylc.components.passive.Coil;
import org.diylc.lang.LangUtil;
import org.diylc.utils.Constants;

/**
 * Shows a summary of the coils of a transformer and opens {@link CoilsDialog} when clicked.
 * 
 * @author Branislav Stojkovic
 */
public class CoilsEditor extends JLabel {

  private static final long serialVersionUID = 1L;

  private final PropertyWrapper property;

  public CoilsEditor(final PropertyWrapper property) {
    super();
    this.property = property;

    setHorizontalAlignment(SwingConstants.CENTER);
    setBorder(BorderFactory.createEtchedBorder());
    if (!property.isUnique()) {
      setOpaque(true);
      setBackground(Constants.MULTI_VALUE_COLOR);
    }
    updateText();

    if (property.isReadOnly()) {
      setEnabled(false);
      return;
    }
    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    setToolTipText(LangUtil.translate("Click to edit"));
    addMouseListener(new MouseAdapter() {

      @Override
      public void mouseClicked(MouseEvent e) {
        editCoils();
      }
    });
  }

  private void editCoils() {
    JFrame owner = (JFrame) SwingUtilities.getAncestorOfClass(JFrame.class, this);
    CoilsDialog dialog = new CoilsDialog(owner, (Coil[]) property.getValue());
    dialog.setLocationRelativeTo(this);
    dialog.setVisible(true);
    if (ButtonDialog.OK.equals(dialog.getSelectedButtonCaption())) {
      property.setChanged(true);
      property.setValue(dialog.getCoils());
      setOpaque(false);
      updateText();
      repaint();
    }
  }

  private void updateText() {
    Coil[] coils = (Coil[]) property.getValue();
    int leadCount = Arrays.stream(coils).mapToInt(Coil::getLeadCount).sum();
    setText(String.format(LangUtil.translate("%s coil(s), %s lead(s)"), coils.length, leadCount));
  }
}
