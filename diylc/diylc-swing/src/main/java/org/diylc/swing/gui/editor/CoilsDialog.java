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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import org.diylc.swingframework.ButtonDialog;

import org.diylc.components.passive.Coil;
import org.diylc.core.measures.Current;
import org.diylc.lang.LangUtil;

/**
 * Edits the coils of a transformer in a table with one row per coil.
 * 
 * @author Branislav Stojkovic
 */
public class CoilsDialog extends ButtonDialog {

  private static final long serialVersionUID = 1L;

  private static final int NAME_COLUMN = 0;
  private static final int POSITION_COLUMN = 1;
  private static final int LEADS_COLUMN = 2;
  private static final int CURRENT_COLUMN = 3;

  private final DefaultTableModel model;

  private Coil[] coils;
  private JPanel mainPanel;
  private JTable table;
  private JButton removeButton;
  private JButton upButton;
  private JButton downButton;

  public CoilsDialog(JFrame owner, Coil[] coils) {
    super(owner, LangUtil.translate("Coils"), new String[] {ButtonDialog.OK, ButtonDialog.CANCEL});
    this.coils = coils;
    this.model = new DefaultTableModel(new String[] {LangUtil.translate("Name"),
        LangUtil.translate("Position"), LangUtil.translate("Leads"),
        LangUtil.translate("Current")}, 0);
    for (Coil coil : coils) {
      model.addRow(new Object[] {coil.getName(), coil.getPosition(), coil.getLeadsAsText(),
          coil.getCurrentAsText()});
    }

    layoutGui();
    updateButtons();
  }

  /**
   * @return the coils as they were when OK was last pressed
   */
  public Coil[] getCoils() {
    return coils;
  }

  @Override
  protected JComponent getMainComponent() {
    if (mainPanel == null) {
      JScrollPane scrollPane = new JScrollPane(getTable());
      scrollPane.setPreferredSize(new Dimension(500, 180));

      JPanel tablePanel = new JPanel(new BorderLayout());
      tablePanel.add(scrollPane, BorderLayout.CENTER);
      tablePanel.add(createButtonRow(), BorderLayout.SOUTH);

      mainPanel = new JPanel(new BorderLayout(0, 4));
      mainPanel.add(tablePanel, BorderLayout.CENTER);
      mainPanel.add(new JLabel("<html>"
          + LangUtil.translate(
              "Position is the hour the leads leave the core at, seen from the top.")
          + "<br>"
          + LangUtil.translate(
              "Separate the leads with commas. Those between the first and the last are taps.")
          + "<br>"
          + LangUtil.translate(
              "Current is what the coil has to supply, such as 150mA or 1.67A. "
                  + "Leave it empty for a primary.")
          + "</html>"), BorderLayout.SOUTH);
      mainPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
    }
    return mainPanel;
  }

  private JTable getTable() {
    if (table == null) {
      table = new JTable(model);
      table.setFillsViewportHeight(true);
      table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      table.getTableHeader().setReorderingAllowed(false);
      table.setRowHeight(table.getRowHeight() + 6);
      Integer[] hours = IntStream.rangeClosed(1, Coil.HOURS).boxed().toArray(Integer[]::new);
      JComboBox<Integer> hourBox = new JComboBox<Integer>(hours);
      hourBox.setMaximumRowCount(Coil.HOURS);
      hourBox.setRenderer(new HourListCellRenderer());
      table.getColumnModel().getColumn(POSITION_COLUMN)
          .setCellEditor(new DefaultCellEditor(hourBox));
      table.getColumnModel().getColumn(POSITION_COLUMN)
          .setCellRenderer(new HourTableCellRenderer());
      table.getColumnModel().getColumn(NAME_COLUMN).setPreferredWidth(140);
      table.getColumnModel().getColumn(POSITION_COLUMN).setPreferredWidth(70);
      table.getColumnModel().getColumn(LEADS_COLUMN).setPreferredWidth(210);
      table.getColumnModel().getColumn(CURRENT_COLUMN).setPreferredWidth(80);
      table.getSelectionModel().addListSelectionListener(e -> updateButtons());
    }
    return table;
  }

  private JPanel createButtonRow() {
    JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
    buttonRow.add(createButton("Add Coil", this::addCoil));
    removeButton = createButton("Remove Coil", this::removeCoil);
    buttonRow.add(removeButton);
    upButton = createButton("Move Up", () -> moveCoil(-1));
    buttonRow.add(upButton);
    downButton = createButton("Move Down", () -> moveCoil(1));
    buttonRow.add(downButton);
    return buttonRow;
  }

  private JButton createButton(String title, Runnable action) {
    JButton button = new JButton(LangUtil.translate(title));
    button.addActionListener(e -> {
      commitOpenCell();
      action.run();
      updateButtons();
    });
    return button;
  }

  private void addCoil() {
    int row = model.getRowCount();
    model.addRow(new Object[] {"Coil " + (row + 1), Coil.HOURS, "0, 1", ""});
    selectRow(row);
  }

  private void removeCoil() {
    int row = table.getSelectedRow();
    model.removeRow(row);
    if (model.getRowCount() > 0) {
      selectRow(Math.min(row, model.getRowCount() - 1));
    }
  }

  private void moveCoil(int offset) {
    int row = table.getSelectedRow();
    model.moveRow(row, row, row + offset);
    selectRow(row + offset);
  }

  private void selectRow(int row) {
    table.setRowSelectionInterval(row, row);
    table.scrollRectToVisible(table.getCellRect(row, 0, true));
  }

  private void updateButtons() {
    int row = table.getSelectedRow();
    removeButton.setEnabled(row >= 0);
    upButton.setEnabled(row > 0);
    downButton.setEnabled(row >= 0 && row < model.getRowCount() - 1);
  }

  private void commitOpenCell() {
    if (table.isEditing()) {
      table.getCellEditor().stopCellEditing();
    }
  }

  @Override
  protected boolean validateInput(String button) {
    if (!OK.equals(button)) {
      return true;
    }
    commitOpenCell();
    if (model.getRowCount() == 0) {
      showError(LangUtil.translate("Add at least one coil."));
      return false;
    }
    List<Coil> newCoils = new ArrayList<Coil>();
    for (int row = 0; row < model.getRowCount(); row++) {
      String name = model.getValueAt(row, NAME_COLUMN).toString().trim();
      String[] leads = Coil.parseLeads(model.getValueAt(row, LEADS_COLUMN).toString());
      if (name.isEmpty() || leads.length < Coil.MIN_LEADS) {
        selectRow(row);
        showError(name.isEmpty() ? LangUtil.translate("Every coil needs a name.")
            : String.format(LangUtil.translate("Coil \"%s\" needs at least two leads."), name));
        return false;
      }
      try {
        String current = model.getValueAt(row, CURRENT_COLUMN).toString().trim();
        newCoils.add(new Coil(name, (Integer) model.getValueAt(row, POSITION_COLUMN),
            current.isEmpty() ? null : Current.parseCurrent(current), leads));
      } catch (IllegalArgumentException e) {
        selectRow(row);
        showError(String.format(LangUtil.translate("Coil \"%s\" needs its current with a unit, "
            + "such as 150mA or 1.67A, or left empty."), name));
        return false;
      }
    }
    coils = newCoils.toArray(new Coil[0]);
    return true;
  }

  private void showError(String message) {
    JOptionPane.showMessageDialog(this, message, LangUtil.translate("Error"),
        JOptionPane.ERROR_MESSAGE);
  }

  private static String formatHour(Object hour) {
    return hour + ":00";
  }

  private static class HourTableCellRenderer extends DefaultTableCellRenderer {

    private static final long serialVersionUID = 1L;

    @Override
    protected void setValue(Object value) {
      setText(formatHour(value));
    }
  }

  private static class HourListCellRenderer extends DefaultListCellRenderer {

    private static final long serialVersionUID = 1L;

    @Override
    public Component getListCellRendererComponent(JList<?> list, Object value, int index,
        boolean isSelected, boolean cellHasFocus) {
      return super.getListCellRendererComponent(list, formatHour(value), index, isSelected,
          cellHasFocus);
    }
  }
}
