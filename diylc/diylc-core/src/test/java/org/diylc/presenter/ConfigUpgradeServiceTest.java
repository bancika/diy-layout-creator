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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.diylc.appframework.update.VersionNumber;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ConfigUpgradeServiceTest {

  private static final VersionNumber CURRENT_VERSION = new VersionNumber(6, 14, 0);

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private MapConfigurationManager configManager;
  private File configFile;

  @Before
  public void setUp() {
    configManager = new MapConfigurationManager();
    configFile = new File(folder.getRoot(), "config.xml");
  }

  @Test
  public void configWithoutVersionIsBackedUpAsPreCurrent() throws IOException {
    writeConfig("old");

    processVersionChange();

    assertFiles("config.xml", "config.xml.pre-6.14.0");
    assertEquals("old", read("config.xml.pre-6.14.0"));
    assertStoredVersion("6.14.0");
  }

  @Test
  public void configFromAnotherVersionIsBackedUpUnderThatVersion() throws IOException {
    writeConfig("old");
    configManager.writeValue(ConfigUpgradeService.VERSION_KEY, "6.13.0");

    processVersionChange();

    assertFiles("config.xml", "config.xml.6.13.0");
    assertStoredVersion("6.14.0");
  }

  @Test
  public void existingBackupsAreNotOverwritten() throws IOException {
    for (String content : new String[] {"first", "second", "third"}) {
      writeConfig(content);
      configManager.writeValue(ConfigUpgradeService.VERSION_KEY, "6.13.0");
      processVersionChange();
    }

    assertFiles("config.xml", "config.xml.6.13.0", "config.xml.6.13.0-2", "config.xml.6.13.0-3");
    assertEquals("first", read("config.xml.6.13.0"));
    assertEquals("second", read("config.xml.6.13.0-2"));
    assertEquals("third", read("config.xml.6.13.0-3"));
  }

  @Test
  public void sameVersionIsNotBackedUp() throws IOException {
    writeConfig("current");
    configManager.writeValue(ConfigUpgradeService.VERSION_KEY, "6.14.0");

    processVersionChange();

    assertFiles("config.xml");
  }

  @Test
  public void freshInstallOnlyRecordsTheVersion() {
    processVersionChange();

    assertFiles();
    assertStoredVersion("6.14.0");
  }

  @Test
  public void failedBackupIsRetriedOnTheNextStart() throws IOException {
    writeConfig("old");
    // the slash points the backup at a folder that does not exist
    configManager.writeValue(ConfigUpgradeService.VERSION_KEY, "missing/6.13.0");

    processVersionChange();

    assertFiles("config.xml");
    assertStoredVersion("missing/6.13.0");
  }

  private void processVersionChange() {
    new ConfigUpgradeService(configManager, configFile, CURRENT_VERSION).processVersionChange();
  }

  private void writeConfig(String content) throws IOException {
    Files.write(configFile.toPath(), content.getBytes(StandardCharsets.UTF_8));
  }

  private String read(String fileName) throws IOException {
    return new String(Files.readAllBytes(new File(folder.getRoot(), fileName).toPath()),
        StandardCharsets.UTF_8);
  }

  private void assertFiles(String... expected) {
    String[] actual = folder.getRoot().list();
    Arrays.sort(actual);
    assertArrayEquals(expected, actual);
  }

  private void assertStoredVersion(String expected) {
    assertEquals(expected, configManager.readString(ConfigUpgradeService.VERSION_KEY, null));
  }
}
