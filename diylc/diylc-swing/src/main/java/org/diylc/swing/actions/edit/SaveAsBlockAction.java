package org.diylc.swing.actions.edit;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.ButtonGroup;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import org.diylc.appframework.miscutils.ConfigurationManager;
import org.diylc.common.BlockInstantiationMode;
import org.diylc.common.IBlockProcessor;
import org.diylc.common.IBlockProcessor.InvalidBlockException;
import org.diylc.common.IPlugInPort;
import org.diylc.lang.LangUtil;
import org.diylc.swing.ActionFactory;
import org.diylc.utils.IconLoader;

public class SaveAsBlockAction extends AbstractAction {

  private static final long serialVersionUID = 1L;

  /** How many recently used building blocks to offer in the name drop-down. */
  private static final int MAX_RECENT_BLOCKS = 10;

  private IPlugInPort plugInPort;

  public SaveAsBlockAction(IPlugInPort plugInPort) {
    super();
    this.plugInPort = plugInPort;
    putValue(AbstractAction.NAME, "Save as Building Block");
    putValue(AbstractAction.SMALL_ICON, IconLoader.PackagePlus.getIcon());
  }

  @Override
  public void actionPerformed(ActionEvent e) {
    ActionFactory.LOG.info("Save as building block triggered");

    JComboBox<String> nameBox =
        new JComboBox<String>(getRecentBlockNames().toArray(new String[0]));
    nameBox.setEditable(true);
    // Start empty so an existing block is never overwritten by accident. The drop-down still
    // offers the most recently used blocks (most recent first), so a user editing a block can
    // pick its name back with a single click instead of retyping it.
    nameBox.setSelectedItem("");

    JPanel panel = new JPanel(new BorderLayout(5, 5));
    panel.add(new JLabel(LangUtil.translate("Block name:")), BorderLayout.NORTH);
    panel.add(nameBox, BorderLayout.CENTER);

    final JRadioButton singleButton =
        new JRadioButton(LangUtil.translate("Single component"), true);
    final JRadioButton separateButton =
        new JRadioButton(LangUtil.translate("Separate components"));
    ButtonGroup modeGroup = new ButtonGroup();
    modeGroup.add(singleButton);
    modeGroup.add(separateButton);
    JPanel modePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
    modePanel.add(new JLabel(LangUtil.translate("Place as:")));
    modePanel.add(singleButton);
    modePanel.add(separateButton);
    panel.add(modePanel, BorderLayout.SOUTH);

    // picking an existing block to overwrite starts from the way that block is placed now
    nameBox.addActionListener(new ActionListener() {

      @Override
      public void actionPerformed(ActionEvent e) {
        Object selected = nameBox.getSelectedItem();
        String existing =
            selected == null ? null : plugInPort.findBlockName(selected.toString().trim());
        if (existing == null) {
          return;
        }
        try {
          if (plugInPort.getBlockMode(existing) == BlockInstantiationMode.SEPARATE) {
            separateButton.setSelected(true);
          } else {
            singleButton.setSelected(true);
          }
        } catch (InvalidBlockException ex) {
          // an unreadable block is replaced with whatever is chosen
        }
      }
    });

    // Loop so that declining the overwrite prompt returns to the name dialog (with whatever was
    // typed still in it) rather than cancelling the whole action.
    while (true) {
      int result = JOptionPane.showConfirmDialog(null, panel,
          LangUtil.translate("Save as Building Block"),
          JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
      if (result != JOptionPane.OK_OPTION)
        return;

      // getEditor().getItem() captures in-progress typing as well as a picked item
      Object selected = nameBox.getEditor().getItem();
      String blockName = selected == null ? null : selected.toString().trim();
      if (blockName == null || blockName.isEmpty())
        return;

      String existing = plugInPort.findBlockName(blockName);
      if (existing != null) {
        int overwrite = JOptionPane.showConfirmDialog(null,
            String.format(
                LangUtil.translate("A building block named \"%s\" already exists. Overwrite it?"),
                existing),
            LangUtil.translate("Save as Building Block"), JOptionPane.YES_NO_CANCEL_OPTION,
            JOptionPane.WARNING_MESSAGE);
        if (overwrite == JOptionPane.NO_OPTION)
          continue; // back to the name dialog
        if (overwrite != JOptionPane.YES_OPTION)
          return; // Cancel or dialog closed
      }

      try {
        plugInPort.saveSelectionAsBlock(blockName, separateButton.isSelected()
            ? BlockInstantiationMode.SEPARATE : BlockInstantiationMode.COMPOSITE);
      } catch (IOException ex) {
        ActionFactory.LOG.error("Could not save building block " + blockName, ex);
        JOptionPane.showMessageDialog(null,
            String.format(LangUtil.translate("Could not save building block: %s"),
                ex.getMessage()),
            LangUtil.translate("Error"), JOptionPane.ERROR_MESSAGE);
      }
      return;
    }
  }

  @SuppressWarnings("unchecked")
  private List<String> getRecentBlockNames() {
    List<String> recent = (List<String>) ConfigurationManager.getInstance()
        .readObject(IPlugInPort.RECENT_COMPONENTS_KEY, null);
    List<String> blockNames = new ArrayList<String>();
    if (recent != null) {
      for (String identifier : recent) {
        if (identifier.startsWith(IBlockProcessor.BLOCK_PREFIX)) {
          blockNames.add(identifier.substring(IBlockProcessor.BLOCK_PREFIX.length()));
          if (blockNames.size() >= MAX_RECENT_BLOCKS)
            break;
        }
      }
    }
    return blockNames;
  }
}
