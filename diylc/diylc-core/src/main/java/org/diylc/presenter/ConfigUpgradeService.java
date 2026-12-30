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
package org.diylc.presenter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import org.apache.log4j.Logger;

import org.diylc.appframework.miscutils.IConfigurationManager;
import org.diylc.appframework.update.VersionNumber;

/**
 * Keeps a copy of the configuration file each time a different version of the application is
 * started, so that users can go back to the settings they had before the upgrade.
 *
 * @author Branislav Stojkovic
 */
public class ConfigUpgradeService {

  private static final Logger LOG = Logger.getLogger(ConfigUpgradeService.class);

  public static final String VERSION_KEY = "diylcVersion";

  private final IConfigurationManager<?> configManager;
  private final File configFile;
  private final String currentVersion;

  public ConfigUpgradeService(IConfigurationManager<?> configManager, File configFile,
      VersionNumber currentVersion) {
    this.configManager = configManager;
    this.configFile = configFile;
    this.currentVersion = currentVersion.toString();
  }

  /**
   * Backs up the configuration file if it was last used by another version, then records the
   * current version in the configuration. Must be called after the configuration is loaded and
   * before anything is written to it.
   */
  public void processVersionChange() {
    String previousVersion = configManager.readString(VERSION_KEY, null);
    if (currentVersion.equals(previousVersion)) {
      return;
    }
    if (configFile.exists()) {
      try {
        File backupFile =
            findBackupFile(previousVersion == null ? "pre-" + currentVersion : previousVersion);
        Files.copy(configFile.toPath(), backupFile.toPath());
        LOG.info("Configuration backed up to " + backupFile.getAbsolutePath());
      } catch (IOException e) {
        // the version is left as it was, so the backup is attempted again on the next start
        LOG.error("Could not back up the configuration before upgrade", e);
        return;
      }
    }
    configManager.writeValue(VERSION_KEY, currentVersion);
  }

  /**
   * The backup stays next to the configuration file because auto-save deletes the oldest files from
   * the backup folder.
   */
  private File findBackupFile(String suffix) {
    String baseName = configFile.getName() + "." + suffix;
    File backupFile = new File(configFile.getParentFile(), baseName);
    int counter = 2;
    while (backupFile.exists()) {
      backupFile = new File(configFile.getParentFile(), baseName + "-" + counter);
      counter++;
    }
    return backupFile;
  }
}
