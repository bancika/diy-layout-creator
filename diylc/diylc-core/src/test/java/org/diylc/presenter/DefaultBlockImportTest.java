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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Point2D;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.diylc.appframework.simplemq.MessageDispatcher;
import org.diylc.common.BlockInstantiationMode;
import org.diylc.common.BuildingBlock;
import org.diylc.common.EventType;
import org.diylc.common.IPlugInPort;
import org.diylc.core.IDIYComponent;
import org.diylc.serialization.ProjectFileManager;
import org.diylc.testcomponents.TwoPointTestComponent;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Covers {@link BuildingBlockManager#importDefaultBlocks(List)}: factory blocks reach the blocks
 * folder by their {@code createdOn}, withdrawn ones stay where they are, and the recorded import
 * date comes from the bundled file rather than the clock.
 */
public class DefaultBlockImportTest {

  private static final LocalDateTime OLDER_RELEASE = LocalDateTime.of(2026, 1, 1, 0, 0);
  private static final LocalDateTime NEWER_RELEASE = LocalDateTime.of(2026, 6, 1, 0, 0);

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private MapConfigurationManager configManager;
  private ProjectFileManager projectFileManager;
  private BuildingBlockManager manager;

  @Before
  public void setUp() {
    configManager = new MapConfigurationManager();
    projectFileManager = new ProjectFileManager(new MessageDispatcher<EventType>(true));
    manager = createManager();
  }

  @Test
  public void freshInstallImportsEveryBlock() {
    manager.importDefaultBlocks(
        Arrays.asList(block("Old", OLDER_RELEASE), block("New", NEWER_RELEASE)));

    assertEquals(Arrays.asList("New", "Old"), manager.getBlockNames());
    assertTrue(manager.getBlockFile("Old").isFile());
    assertTrue(manager.getBlockFile("New").isFile());
    assertEquals(NEWER_RELEASE, importDate());
    assertTrue(configManager.readBoolean(IPlugInPort.DEFAULT_BLOCKS_IMPORTED_KEY, false));
  }

  @Test
  public void blocksImportedEarlierAreFoundByTheScanOnTheNextStart() {
    manager.importDefaultBlocks(Arrays.asList(block("Old", OLDER_RELEASE)));

    BuildingBlockManager restarted = createManager();
    restarted.initialize();

    assertTrue(restarted.getBlockNames().contains("Old"));
  }

  @Test
  public void blockOfANewerReleaseArrivesAfterAnOlderReleaseRanFirst() {
    manager.importDefaultBlocks(Arrays.asList(block("Old", OLDER_RELEASE)));
    manager.importDefaultBlocks(
        Arrays.asList(block("Old", OLDER_RELEASE), block("New", NEWER_RELEASE)));

    assertTrue(manager.getBlockNames().contains("New"));
    assertEquals(NEWER_RELEASE, importDate());
  }

  @Test
  public void olderReleaseRunAfterANewerOneLeavesTheImportDate() {
    manager.importDefaultBlocks(
        Arrays.asList(block("Old", OLDER_RELEASE), block("New", NEWER_RELEASE)));
    manager.importDefaultBlocks(Arrays.asList(block("Old", OLDER_RELEASE)));

    assertEquals(NEWER_RELEASE, importDate());
  }

  @Test
  public void factoryBlockDeletedByTheUserIsNotImportedAgain() {
    manager.importDefaultBlocks(Arrays.asList(block("Old", OLDER_RELEASE)));
    manager.deleteBlock("Old");

    manager.importDefaultBlocks(Arrays.asList(block("Old", OLDER_RELEASE)));

    assertFalse(manager.getBlockNames().contains("Old"));
    assertFalse(manager.getBlockFile("Old").exists());
  }

  @Test
  public void userBlockOfTheSameNameIsKeptWhateverItsCase() throws Exception {
    List<IDIYComponent<?>> own = components("MINE");
    manager.saveSelectionAsBlock("new", BlockInstantiationMode.COMPOSITE, own, own);

    manager.importDefaultBlocks(Arrays.asList(block("New", OLDER_RELEASE)));

    assertEquals(Arrays.asList("new"), manager.getBlockNames());
    assertEquals("MINE", readComponents("new").get(0).getName());
  }

  @Test
  public void factoryBlockKeepsTheWayItIsPlaced() throws Exception {
    BuildingBlock separate = block("Separate", OLDER_RELEASE);
    separate.setBlockMode(BlockInstantiationMode.SEPARATE);

    manager.importDefaultBlocks(Arrays.asList(separate, block("Single", OLDER_RELEASE)));

    assertEquals(BlockInstantiationMode.SEPARATE, manager.getBlockMode("Separate"));
    assertEquals(BlockInstantiationMode.COMPOSITE, manager.getBlockMode("Single"));
  }

  @Test
  public void withdrawnBlockStaysInTheFolder() {
    manager.importDefaultBlocks(Arrays.asList(block("Old", OLDER_RELEASE)));

    manager.importDefaultBlocks(Arrays.asList(withdrawn("Old", NEWER_RELEASE)));

    assertTrue(manager.getBlockNames().contains("Old"));
    assertTrue(manager.getBlockFile("Old").isFile());
    assertEquals(NEWER_RELEASE, importDate());
  }

  @Test
  public void blockCreatedAndWithdrawnSinceTheLastImportNeverArrives() {
    BuildingBlock shortLived = withdrawn("Short-lived", NEWER_RELEASE);
    shortLived.setCreatedOn(OLDER_RELEASE);

    manager.importDefaultBlocks(Arrays.asList(shortLived));

    assertFalse(manager.getBlockNames().contains("Short-lived"));
  }

  @Test
  public void nameThatIsNotAValidFileNameIsMadeSafe() {
    manager.importDefaultBlocks(Arrays.asList(block("TO-92 w/ 3 Leads", OLDER_RELEASE)));

    assertEquals(Arrays.asList("TO-92 w- 3 Leads"), manager.getBlockNames());
  }

  @Test
  public void blockThatCouldNotBeWrittenIsTriedAgainOnTheNextStart() throws Exception {
    // a folder in the way of the temporary file makes the write fail
    folder.newFolder("New.diy.temp");

    manager.importDefaultBlocks(Arrays.asList(block("New", NEWER_RELEASE)));

    assertFalse(manager.getBlockNames().contains("New"));
    assertEquals(null, importDate());
  }

  private BuildingBlockManager createManager() {
    return new BuildingBlockManager(configManager, projectFileManager, new InstantiationManager(),
        null, folder.getRoot());
  }

  private List<IDIYComponent<?>> readComponents(String blockName) throws Exception {
    return projectFileManager.readProjectFromFile(
        manager.getBlockFile(blockName).getAbsolutePath(), new ArrayList<String>())
        .getComponents();
  }

  private LocalDateTime importDate() {
    return (LocalDateTime) configManager.readObject(IPlugInPort.DEFAULT_BLOCKS_IMPORT_DATE_KEY,
        null);
  }

  private static List<IDIYComponent<?>> components(String name) {
    return new ArrayList<IDIYComponent<?>>(Arrays.asList(
        new TwoPointTestComponent(name, new Point2D.Double(0, 0), new Point2D.Double(10, 0))));
  }

  private static BuildingBlock block(String name, LocalDateTime createdOn) {
    BuildingBlock block = new BuildingBlock(name, components("R1"));
    block.setCreatedOn(createdOn);
    return block;
  }

  private static BuildingBlock withdrawn(String name, LocalDateTime deletedOn) {
    BuildingBlock block = new BuildingBlock(name, null);
    block.setDeletedOn(deletedOn);
    return block;
  }
}
