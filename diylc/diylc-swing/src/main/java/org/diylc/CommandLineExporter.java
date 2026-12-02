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
package org.diylc;

import java.io.File;
import java.util.Arrays;

import org.apache.log4j.Logger;

import org.diylc.appframework.miscutils.ConfigurationManager;
import org.diylc.swingframework.export.DrawingExporter;

import org.diylc.common.DummyView;
import org.diylc.core.IView;
import org.diylc.presenter.Presenter;
import org.diylc.presenter.ValueNotationBinder;
import org.diylc.swing.plugins.file.ProjectDrawingProvider;

/**
 * Runs the <code>--export</code> command line mode: loads the project named by the first argument
 * and writes it to the PNG or PDF file named by the last one, without building the main window.
 * Messages the presenter would show in a dialog go to the log instead, so a script is never left
 * waiting on one.
 *
 * @author Branislav Stojkovic
 */
public class CommandLineExporter {

  private static final Logger LOG = Logger.getLogger(CommandLineExporter.class);

  public static final int EXIT_OK = 0;
  public static final int EXIT_ERROR = -1;

  /**
   * @return the process exit code
   */
  public static int export(String[] args) {
    String exportFile = args[args.length - 1];
    if (exportFile.startsWith("--")) {
      LOG.error("No output file provided");
      return EXIT_ERROR;
    }
    String lowerCaseName = exportFile.toLowerCase();
    boolean png = lowerCaseName.endsWith(".png");
    if (!png && !lowerCaseName.endsWith(".pdf")) {
      LOG.error("Unsupported output file type. Only PDF and PNG are currently supported");
      return EXIT_ERROR;
    }
    boolean forceMode = Arrays.stream(args).anyMatch(x -> "--force".equalsIgnoreCase(x));
    if (new File(exportFile).exists()) {
      if (forceMode) {
        LOG.info("Replacing existing file.");
      } else {
        LOG.error("File already exists. Use --force flag to overwrite existing files "
            + "or change export file name.");
        return EXIT_ERROR;
      }
    }

    ExportView view = new ExportView();
    ConfigurationManager configManager = ConfigurationManager.getInstance();
    Presenter presenter = new Presenter(view, configManager);
    ValueNotationBinder.bind(configManager, presenter::refresh);
    presenter.loadProjectFromFile(args[0]);
    if (view.hasError()) {
      return EXIT_ERROR;
    }

    try {
      ProjectDrawingProvider drawingProvider =
          new ProjectDrawingProvider(presenter, false, false, false, true);
      if (png) {
        DrawingExporter.getInstance().exportPNG(drawingProvider, new File(exportFile));
      } else {
        DrawingExporter.getInstance().exportPDF(drawingProvider, new File(exportFile));
      }
    } catch (Exception e) {
      LOG.error("Could not export to " + exportFile, e);
      return EXIT_ERROR;
    }
    LOG.info("Done.");
    return EXIT_OK;
  }

  private static class ExportView extends DummyView {

    private boolean error;

    @Override
    public void showMessage(String message, String title, int messageType) {
      // the presenter formats its messages for a dialog
      String text = message.replace("<br>", " ").replaceAll("<[^>]*>?", "").trim();
      if (messageType == IView.ERROR_MESSAGE) {
        error = true;
        LOG.error(text);
      } else {
        LOG.warn(text);
      }
    }

    boolean hasError() {
      return error;
    }
  }
}
