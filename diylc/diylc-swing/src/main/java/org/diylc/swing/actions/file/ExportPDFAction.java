package org.diylc.swing.actions.file;

import java.awt.event.ActionEvent;
import java.io.File;
import javax.swing.AbstractAction;

import org.diylc.swingframework.IDrawingProvider;
import org.diylc.swingframework.export.DrawingExporter;

import org.diylc.common.IPlugInPort;
import org.diylc.common.ITask;
import org.diylc.lang.LangUtil;
import org.diylc.swing.ActionFactory;
import org.diylc.swing.ISwingUI;
import org.diylc.swing.gui.DialogFactory;
import org.diylc.utils.IconLoader;
import org.diylc.swing.plugins.file.FileFilterEnum;

public class ExportPDFAction extends AbstractAction {

  private static final long serialVersionUID = 1L;

  private IDrawingProvider drawingProvider;
  private ISwingUI swingUI;
  private IPlugInPort plugInPort;
  private String defaultSuffix;

  public ExportPDFAction(IPlugInPort plugInPort, IDrawingProvider drawingProvider,
      ISwingUI swingUI, String defaultSuffix) {
    super();
    this.plugInPort = plugInPort;
    this.drawingProvider = drawingProvider;
    this.swingUI = swingUI;
    this.defaultSuffix = defaultSuffix;
    putValue(AbstractAction.NAME, "Export to PDF");
    putValue(AbstractAction.SMALL_ICON, IconLoader.FileText.getIcon());
  }

  @Override
  public void actionPerformed(ActionEvent e) {
    ActionFactory.LOG.info("ExportPDFAction triggered");

    File initialFile = null;
    String currentFile = plugInPort.getCurrentFileName();
    if (currentFile != null) {
      File cFile = new File(currentFile);
      initialFile =
          new File(cFile.getName().replaceAll("(?i)\\.diy", "") + defaultSuffix + ".pdf");
    }

    final File file = DialogFactory.getInstance().showSaveDialog(swingUI.getOwnerFrame(),
        FileFilterEnum.PDF.getFilter(), initialFile, FileFilterEnum.PDF.getExtensions()[0], null);
    if (file != null) {
      swingUI.executeBackgroundTask(new ITask<Void>() {

        @Override
        public Void doInBackground() throws Exception {
          ActionFactory.LOG.debug("Exporting to " + file.getAbsolutePath());
          DrawingExporter.getInstance().exportPDF(ExportPDFAction.this.drawingProvider, file);
          return null;
        }

        @Override
        public void complete(Void result) {}

        @Override
        public void failed(Exception e) {
          swingUI.showMessage(
              String.format(LangUtil.translate("Could not export to PDF. %s"), e.getMessage()),
              LangUtil.translate("Error"), ISwingUI.ERROR_MESSAGE);
        }
      }, true);
    }
  }
}