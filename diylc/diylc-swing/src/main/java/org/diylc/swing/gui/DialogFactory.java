/*
 * 
 * DIY Layout Creator (DIYLC). Copyright (c) 2009-2025 held jointly by the individual authors.
 * 
 * This file is part of DIYLC.
 * 
 * DIYLC is free software: you can redistribute it and/or modify it under the terms of the GNU
 * General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 * 
 * DIYLC is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
 * the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
 * Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License along with DIYLC. If not, see
 * <http://www.gnu.org/licenses/>.
 */
package org.diylc.swing.gui;

import java.awt.Component;
import java.awt.Dialog;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.Icon;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileFilter;
import org.apache.log4j.Logger;
import org.diylc.appframework.miscutils.ConfigurationManager;
import org.diylc.appframework.miscutils.Utils;
import org.diylc.swingframework.AboutDialog;
import org.diylc.swingframework.IFileChooserAccessory;
import org.diylc.swingframework.ProgressDialog;

import org.diylc.common.IPlugInPort;
import org.diylc.common.PropertyWrapper;
import org.diylc.lang.LangUtil;
import org.diylc.netlist.ParsedNetlistEntry;
import org.diylc.plugins.cloud.model.UserEntity;
import org.diylc.swing.gui.components.OverwritePromptFileChooser;
import org.diylc.swing.gui.editor.PropertyEditorDialog;
import org.diylc.swing.plugins.cloud.view.ChangePasswordDialog;
import org.diylc.swing.plugins.cloud.view.LoginDialog;
import org.diylc.swing.plugins.cloud.view.UploadDialog;
import org.diylc.swing.plugins.cloud.view.UserEditDialog;
import org.diylc.swing.plugins.edit.FindDialog;
import org.diylc.swing.plugins.file.BomDialog;
import org.diylc.swing.plugins.file.NetlistImportDialog;
import org.diylc.utils.BomEntry;

public class DialogFactory {

  private static final Logger LOG = Logger.getLogger(DialogFactory.class);

  private static DialogFactory instance;

  private static final String PATH_KEY = "lastPath";

  private static final Pattern FILE_PATTERN = Pattern.compile("\\*\\.[\\w*]+");

  public static DialogFactory getInstance() {
    if (instance == null) {
      instance = new DialogFactory();
    }
    return instance;
  }

  private JFrame mainFrame;
  private File lastDirectory;

  private DialogFactory() {}

  /**
   * Sets the frame to be used as dialog parent. This should be called prior to any other methods in
   * this class.
   * 
   * @param mainFrame
   */
  public void initialize(JFrame mainFrame) {
    this.mainFrame = mainFrame;
    String lastDirectoryPath = (String) ConfigurationManager.getInstance().readString(PATH_KEY, null);
    if (lastDirectoryPath != null) {
      lastDirectory = new File(lastDirectoryPath);
    }
  }

  public PropertyEditorDialog createPropertyEditorDialog(List<PropertyWrapper> properties, String title,
      boolean saveDefaults) {
    return createPropertyEditorDialog(mainFrame, properties, title, saveDefaults);
  }

  public PropertyEditorDialog createPropertyEditorDialog(JFrame owner, List<PropertyWrapper> properties, String title,
      boolean saveDefaults) {
    PropertyEditorDialog editor = new PropertyEditorDialog(owner, properties, title, saveDefaults);
    return editor;
  }

  public InfoDialog createInfoDialog(String tipKey) {
    return new InfoDialog(mainFrame, tipKey);
  }

  public BomDialog createBomDialog(List<BomEntry> bom, String initialFileName) {
    BomDialog dialog = new BomDialog(mainFrame, bom, initialFileName);
    return dialog;
  }

  public File showOpenDialog(FileFilter fileFilter, File initialFile, String defaultExtension,
      IFileChooserAccessory accessory) {
    try {
      JFileChooser openFileChooser = new JFileChooser();
      initializeFileChooser(openFileChooser, fileFilter, initialFile, defaultExtension, accessory,
          false);

      int result = openFileChooser.showOpenDialog(mainFrame);

      return processFileChooserResult(result, openFileChooser, defaultExtension);
    } catch (Exception | InternalError e) {
      return firstFile(showNativeFileDialog(mainFrame, fileFilter, initialFile, defaultExtension,
          false, false, e));
    }
  }
  
  public File showOpenDialog(Window owner, FileFilter fileFilter, File initialFile, String defaultExtension,
      IFileChooserAccessory accessory) {
    try {
      JFileChooser openFileChooser = new JFileChooser();
      initializeFileChooser(openFileChooser, fileFilter, initialFile, defaultExtension, accessory,
          false);

      int result = openFileChooser.showOpenDialog(owner);

      return processFileChooserResult(result, openFileChooser, defaultExtension);
    } catch (Exception | InternalError e) {
      return firstFile(showNativeFileDialog(owner, fileFilter, initialFile, defaultExtension, false,
          false, e));
    }
  }

  public File showOpenDialog(FileFilter fileFilter, File initialFile, String defaultExtension,
      IFileChooserAccessory accessory, JFrame ownerFrame) {
    try {
      JFileChooser openFileChooser = new JFileChooser();
      initializeFileChooser(openFileChooser, fileFilter, initialFile, defaultExtension, accessory,
          false);

      int result = openFileChooser.showOpenDialog(ownerFrame);

      return processFileChooserResult(result, openFileChooser, defaultExtension);
    } catch (Exception | InternalError e) {
      return firstFile(showNativeFileDialog(ownerFrame, fileFilter, initialFile, defaultExtension,
          false, false, e));
    }
  }

  public File[] showOpenMultiDialog(FileFilter fileFilter, File initialFile, String defaultExtension,
      IFileChooserAccessory accessory, JFrame ownerFrame) {
    try {
      JFileChooser openFileChooser = new JFileChooser();
      initializeFileChooser(openFileChooser, fileFilter, initialFile, defaultExtension, accessory,
          true);

      int result = openFileChooser.showOpenDialog(ownerFrame);

      return processFileMultiChooserResult(result, openFileChooser, defaultExtension);
    } catch (Exception | InternalError e) {
      return showNativeFileDialog(ownerFrame, fileFilter, initialFile, defaultExtension, false,
          true, e);
    }
  }

  public File showSaveDialog(Window owner, FileFilter fileFilter, File initialFile, String defaultExtension,
      IFileChooserAccessory accessory) {
    try {
      JFileChooser saveFileChooser = new OverwritePromptFileChooser();
      initializeFileChooser(saveFileChooser, fileFilter, initialFile, defaultExtension, accessory,
          false);

      int result = saveFileChooser.showSaveDialog(owner);

      return processFileChooserResult(result, saveFileChooser, defaultExtension);
    } catch (Exception | InternalError e) {
      return firstFile(showNativeFileDialog(owner, fileFilter, initialFile, defaultExtension, true,
          false, e));
    }
  }

  // JFileChooser lists folders through the Windows shell and fails on machines where the shell
  // does not hand out some of its folders (e.g. Network), so fall back to the native dialog
  private File[] showNativeFileDialog(Window owner, FileFilter fileFilter, File initialFile,
      String defaultExtension, boolean save, boolean allowMultiSelect, Throwable chooserError) {
    LOG.warn("Could not show the file chooser, falling back to the native file dialog",
        chooserError);
    Window parent = owner == null ? mainFrame : owner;
    try {
      String title = LangUtil.translate(save ? "Save As" : "Open");
      int mode = save ? FileDialog.SAVE : FileDialog.LOAD;
      FileDialog dialog;
      if (parent instanceof Dialog) {
        dialog = new FileDialog((Dialog) parent, title, mode);
      } else {
        dialog = new FileDialog(parent instanceof Frame ? (Frame) parent : mainFrame, title, mode);
      }
      dialog.setFilenameFilter((dir, name) -> fileFilter.accept(new File(dir, name)));
      dialog.setMultipleMode(allowMultiSelect);

      File directory = initialFile != null && initialFile.getParentFile() != null
          ? initialFile.getParentFile() : lastDirectory;
      if (directory != null) {
        dialog.setDirectory(directory.getAbsolutePath());
      }
      if (initialFile != null) {
        dialog.setFile(initialFile.getName());
      } else if (Utils.isWindows()) {
        // Windows ignores the FilenameFilter but filters by a wildcard file name
        dialog.setFile(getFileNamePattern(fileFilter, defaultExtension));
      }

      dialog.setVisible(true);

      File[] files = dialog.getFiles();
      if (files.length == 0) {
        return null;
      }
      lastDirectory = files[0].getParentFile();
      ConfigurationManager.getInstance().writeValue(PATH_KEY, lastDirectory.getAbsolutePath());
      if (allowMultiSelect) {
        return files;
      }
      File file = files[0];
      if (!file.getName().contains(".")) {
        file = new File(file.getAbsolutePath() + "." + defaultExtension);
        // the native dialog asked about overwriting only the name without the extension
        if (save && file.exists() && JOptionPane.showConfirmDialog(parent,
            String.format(LangUtil.translate("%s already exists. Do you want to replace it?"),
                file.getAbsolutePath()),
            LangUtil.translate("Warning"), JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
          return null;
        }
      }
      return new File[] {file};
    } catch (Exception | InternalError e) {
      showFileChooserError(parent, e);
      return null;
    }
  }

  // filter descriptions list their wildcards, e.g. "Image Files (*.png, *.jpg, *.gif)"
  private String getFileNamePattern(FileFilter fileFilter, String defaultExtension) {
    List<String> patterns = new ArrayList<>();
    Matcher matcher = FILE_PATTERN.matcher(fileFilter.getDescription());
    while (matcher.find()) {
      patterns.add(matcher.group());
    }
    return patterns.isEmpty() ? "*." + defaultExtension : String.join(";", patterns);
  }

  private File firstFile(File[] files) {
    return files == null ? null : files[0];
  }

  private void showFileChooserError(Component owner, Throwable t) {
    LOG.error("Could not show the file dialog", t);
    JOptionPane.showMessageDialog(owner,
        String.format(LangUtil.translate("Could not open the file dialog. %s"), t),
        LangUtil.translate("Error"), JOptionPane.ERROR_MESSAGE);
  }

  private void initializeFileChooser(JFileChooser fileChooser, FileFilter fileFilter, File initialFile,
      String defaultExtension, IFileChooserAccessory accessory, boolean allowMultiSelect) {
    if (accessory != null) {
      accessory.install(fileChooser);
    }
    for (FileFilter filter : fileChooser.getChoosableFileFilters()) {
      fileChooser.removeChoosableFileFilter(filter);
    }
    if (fileChooser instanceof OverwritePromptFileChooser) {
      ((OverwritePromptFileChooser) fileChooser).setFileFilter(fileFilter, defaultExtension);
    } else {
      fileChooser.setFileFilter(fileFilter);
    }
    if (lastDirectory != null) {
      fileChooser.setCurrentDirectory(lastDirectory);
    }
    fileChooser.setSelectedFile(initialFile);
    if (allowMultiSelect)
      fileChooser.setMultiSelectionEnabled(true);
  }

  private File processFileChooserResult(int result, JFileChooser fileChooser, String defaultExtension) {
    fileChooser.setAccessory(null);
    if (result == JFileChooser.APPROVE_OPTION) {
      lastDirectory = fileChooser.getCurrentDirectory();
      ConfigurationManager.getInstance().writeValue(PATH_KEY, lastDirectory.getAbsolutePath());
      if (fileChooser.getSelectedFile().getName().contains(".")) {
        return fileChooser.getSelectedFile();
      } else {
        return new File(fileChooser.getSelectedFile().getAbsoluteFile() + "." + defaultExtension);
      }
    } else {
      return null;
    }
  }

  private File[] processFileMultiChooserResult(int result, JFileChooser fileChooser, String defaultExtension) {
    fileChooser.setAccessory(null);
    if (result == JFileChooser.APPROVE_OPTION) {
      lastDirectory = fileChooser.getCurrentDirectory();
      ConfigurationManager.getInstance().writeValue(PATH_KEY, lastDirectory.getAbsolutePath());
      return fileChooser.getSelectedFiles();
    } else {
      return null;
    }
  }

  public AboutDialog createAboutDialog(String appName, Icon icon, String version, String author, String url,
      String mail, String htmlContent) {
    AboutDialog dialog = new AboutDialog(mainFrame, appName, icon, version, author, url, mail, htmlContent);
    return dialog;
  }

  public UserEditDialog createUserEditDialog(UserEntity existingUser) {
    UserEditDialog dialog = new UserEditDialog(mainFrame, existingUser);
    return dialog;
  }

  public LoginDialog createLoginDialog() {
    LoginDialog dialog = new LoginDialog(mainFrame);
    return dialog;
  }
  
  public FindDialog createFindDialog() {
    FindDialog dialog = new FindDialog(mainFrame);
    return dialog;
  }

  public UploadDialog createUploadDialog(JFrame ownerFrame, IPlugInPort plugInPort, String[] categories,
      boolean isUpdate) {
    UploadDialog dialog = new UploadDialog(ownerFrame, plugInPort, categories, isUpdate);
    return dialog;
  }

  public ChangePasswordDialog createChangePasswordDialog() {
    ChangePasswordDialog dialog = new ChangePasswordDialog(mainFrame);
    return dialog;
  }

  public ProgressDialog createProgressDialog(String title, String[] buttonCaptions, String description,
      boolean useProgress) {
    ProgressDialog dialog = new ProgressDialog(mainFrame, title, buttonCaptions, description, useProgress);
    return dialog;
  }
  
  public NetlistImportDialog createNetlistImportDialog(IPlugInPort plugInPort, List<ParsedNetlistEntry> entries) {
    NetlistImportDialog dialog = new NetlistImportDialog(mainFrame, plugInPort, entries);
    return dialog;
  }
}
