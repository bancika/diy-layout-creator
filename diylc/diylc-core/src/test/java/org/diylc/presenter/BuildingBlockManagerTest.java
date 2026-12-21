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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Point2D;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import org.diylc.appframework.simplemq.IMessageListener;
import org.diylc.appframework.simplemq.MessageDispatcher;
import org.diylc.common.BlockInstantiationMode;
import org.diylc.common.EventType;
import org.diylc.common.IBlockProcessor;
import org.diylc.common.IBlockProcessor.InvalidBlockException;
import org.diylc.common.IPlugInPort;
import org.diylc.components.composite.CompositeComponent;
import org.diylc.core.ISwitch;
import org.diylc.core.IDIYComponent;
import org.diylc.core.Project;
import org.diylc.serialization.ProjectFileManager;
import org.diylc.testcomponents.SwitchTestComponent;
import org.diylc.testcomponents.TwoPointTestComponent;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Exercises {@link BuildingBlockManager#loadBlock} in both {@link BlockInstantiationMode}s (see
 * design decision D10 and section 4.4 of {@code docs/plans/composite-building-blocks.md}), and
 * the blocks folder behind saving, deleting, importing and exporting blocks.
 */
public class BuildingBlockManagerTest {

  private static final String BLOCK_NAME = "TestBlock";

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  private MapConfigurationManager configManager;
  private ProjectFileManager projectFileManager;
  private BuildingBlockManager manager;
  private List<List<String>> changes = new ArrayList<List<String>>();

  @Before
  @SuppressWarnings("unchecked")
  public void setUp() throws Exception {
    configManager = new MapConfigurationManager();
    MessageDispatcher<EventType> messageDispatcher = new MessageDispatcher<EventType>(true);
    messageDispatcher.registerListener(new IMessageListener<EventType>() {

      @Override
      public EnumSet<EventType> getSubscribedEventTypes() {
        return EnumSet.of(EventType.BUILDING_BLOCKS_CHANGED);
      }

      @Override
      public void processMessage(EventType eventType, Object... params) {
        changes.add((List<String>) params[0]);
      }
    });
    projectFileManager = new ProjectFileManager(messageDispatcher);
    manager = new BuildingBlockManager(configManager, projectFileManager,
        new InstantiationManager(), messageDispatcher, folder.newFolder("blocks"));

    saveBlock(BLOCK_NAME,
        new TwoPointTestComponent("R1", new Point2D.Double(0, 0), new Point2D.Double(10, 0)),
        new TwoPointTestComponent("R2", new Point2D.Double(20, 0), new Point2D.Double(30, 0)));
    changes.clear();
  }

  @Test
  public void separateModeKeepsNamesTheProjectLeavesFree() throws InvalidBlockException {
    List<IDIYComponent<?>> result =
        manager.loadBlock(BLOCK_NAME, new ArrayList<IDIYComponent<?>>(), BlockInstantiationMode.SEPARATE);

    assertEquals(2, result.size());
    assertEquals("R1", result.get(0).getName());
    assertEquals("R2", result.get(1).getName());
    assertNotEquals(result.get(0).getId(), result.get(1).getId());
  }

  @Test
  public void separateModeRenamesOnlyWhatTheProjectAlreadyUses() throws InvalidBlockException {
    List<IDIYComponent<?>> existing = new ArrayList<IDIYComponent<?>>();
    existing.add(
        new TwoPointTestComponent("R1", new Point2D.Double(0, 0), new Point2D.Double(10, 0)));

    List<IDIYComponent<?>> result =
        manager.loadBlock(BLOCK_NAME, existing, BlockInstantiationMode.SEPARATE);

    assertEquals("TP1", result.get(0).getName());
    assertEquals("R2", result.get(1).getName());
  }

  @Test
  public void compositeModeWrapsChildrenInASingleComponent() throws InvalidBlockException {
    List<IDIYComponent<?>> result =
        manager.loadBlock(BLOCK_NAME, new ArrayList<IDIYComponent<?>>(), BlockInstantiationMode.COMPOSITE);

    assertEquals(1, result.size());
    assertTrue(result.get(0) instanceof CompositeComponent);
    CompositeComponent composite = (CompositeComponent) result.get(0);

    assertEquals(BLOCK_NAME, composite.getBlockName());
    assertEquals("BLK1", composite.getName());
    assertEquals(4, composite.getControlPointCount());
  }

  @Test
  public void compositeModePreservesChildNamesUnlikeSeparateMode() throws InvalidBlockException {
    List<IDIYComponent<?>> result =
        manager.loadBlock(BLOCK_NAME, new ArrayList<IDIYComponent<?>>(), BlockInstantiationMode.COMPOSITE);
    CompositeComponent composite = (CompositeComponent) result.get(0);

    // children are namespaced under the composite's own name in the netlist, so their saved
    // names must survive untouched
    assertEquals("R1", composite.getChildComponents().get(0).getName());
    assertEquals("R2", composite.getChildComponents().get(1).getName());
  }

  @Test
  public void compositeModeGivesEachInstanceItsOwnNameButChildrenStayIdenticallyNamed()
      throws InvalidBlockException {
    List<IDIYComponent<?>> existing = new ArrayList<IDIYComponent<?>>();
    CompositeComponent first = (CompositeComponent) manager
        .loadBlock(BLOCK_NAME, existing, BlockInstantiationMode.COMPOSITE).get(0);
    existing.add(first);

    CompositeComponent second = (CompositeComponent) manager
        .loadBlock(BLOCK_NAME, existing, BlockInstantiationMode.COMPOSITE).get(0);

    assertNotEquals(first.getName(), second.getName());
    assertEquals(first.getChildComponents().get(0).getName(), second.getChildComponents().get(0).getName());
    // but the underlying child components must be distinct objects with distinct ids
    assertNotEquals(first.getChildComponents().get(0).getId(), second.getChildComponents().get(0).getId());
  }

  @Test(expected = InvalidBlockException.class)
  public void separateModeThrowsOnUnknownBlock() throws InvalidBlockException {
    manager.loadBlock("NoSuchBlock", new ArrayList<IDIYComponent<?>>(), BlockInstantiationMode.SEPARATE);
  }

  @Test(expected = InvalidBlockException.class)
  public void compositeModeThrowsOnUnknownBlock() throws InvalidBlockException {
    manager.loadBlock("NoSuchBlock", new ArrayList<IDIYComponent<?>>(), BlockInstantiationMode.COMPOSITE);
  }

  @Test
  public void deleteBlockRemovesTheFileAndStripsItFromTheRecentlyUsedList() {
    List<String> recent = new ArrayList<String>(Arrays.asList(
        IBlockProcessor.BLOCK_PREFIX + BLOCK_NAME, "org.diylc.components.SomeComponent"));
    configManager.writeValue(IPlugInPort.RECENT_COMPONENTS_KEY, recent);

    manager.deleteBlock(BLOCK_NAME);

    assertFalse(manager.getBlockFile(BLOCK_NAME).exists());
    assertFalse(manager.getBlockNames().contains(BLOCK_NAME));
    assertFalse(recent.contains(IBlockProcessor.BLOCK_PREFIX + BLOCK_NAME));
    assertTrue(recent.contains("org.diylc.components.SomeComponent"));
    assertEquals(1, changes.size());
  }

  @Test
  public void compositeModeToleratesAnInternalSwitchWithoutFailing() throws Exception {
    // Design decision D6: the composite is not ISwitch, so a block containing a switch must
    // still place successfully - it just won't switch (see BuildingBlockManager's log warning).
    saveBlock("SwitchBlock", new SwitchTestComponent("SW1"));

    List<IDIYComponent<?>> result = manager.loadBlock("SwitchBlock", new ArrayList<IDIYComponent<?>>(),
        BlockInstantiationMode.COMPOSITE);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertTrue(((CompositeComponent) result.get(0)).getChildComponents().get(0) instanceof ISwitch);
  }

  @Test
  public void savedBlockIsAProjectFileNamedAfterTheBlock() throws Exception {
    Project project = projectFileManager.readProjectFromFile(
        manager.getBlockFile(BLOCK_NAME).getAbsolutePath(), new ArrayList<String>());

    assertEquals(BLOCK_NAME, project.getTitle());
    assertEquals(2, project.getComponents().size());
    assertEquals("R1", project.getComponents().get(0).getName());
  }

  @Test
  public void savingTheSameNameInAnotherCaseReplacesTheBlock() throws Exception {
    saveBlock("testblock", new TwoPointTestComponent("R9", new Point2D.Double(0, 0),
        new Point2D.Double(10, 0)));

    assertEquals(Arrays.asList("testblock"), manager.getBlockNames());
    assertEquals(Arrays.asList(Arrays.asList("testblock")), changes);
  }

  @Test
  public void savingANameThatIsNotAValidFileNameMakesItSafe() throws Exception {
    saveBlock("Amp: Pre/Post", new TwoPointTestComponent("R1", new Point2D.Double(0, 0),
        new Point2D.Double(10, 0)));

    assertTrue(manager.getBlockNames().contains("Amp- Pre-Post"));
  }

  @Test
  public void importedDiyFileBecomesABlockNamedAfterTheFile() throws Exception {
    File source = new File(folder.getRoot(), "Fuzz Face.diy");
    Project project = new Project();
    project.getComponents().add(
        new TwoPointTestComponent("Q1", new Point2D.Double(0, 0), new Point2D.Double(10, 0)));
    projectFileManager.writeProjectToFile(project, source.getAbsolutePath());

    assertEquals(1, manager.importBlocks(source.getAbsolutePath()));

    assertTrue(manager.getBlockNames().contains("Fuzz Face"));
    assertTrue(manager.getBlockFile("Fuzz Face").isFile());
    assertEquals(1, changes.size());
  }

  @Test(expected = IOException.class)
  public void fileThatIsNotAProjectIsNotImported() throws Exception {
    File source = folder.newFile("Broken.diy");

    try {
      manager.importBlocks(source.getAbsolutePath());
    } finally {
      assertFalse(manager.getBlockNames().contains("Broken"));
    }
  }

  @Test
  public void exportedPackageImportsUnderTheOwnersName() throws Exception {
    String packageFile = new File(folder.getRoot(), "package.xml").getAbsolutePath();
    manager.exportBlocks(Arrays.asList(BLOCK_NAME), "jane", packageFile);

    assertEquals(1, manager.importBlocks(packageFile));

    assertTrue(manager.getBlockNames().contains(BLOCK_NAME + " [jane]"));
  }

  @Test
  public void projectSavedInTheBlocksFolderBecomesABlock() {
    manager.projectSaved(manager.getBlockFile("From Editor").getAbsolutePath());
    manager.projectSaved(new File(folder.getRoot(), "Elsewhere.diy").getAbsolutePath());

    assertTrue(manager.getBlockNames().contains("From Editor"));
    assertFalse(manager.getBlockNames().contains("Elsewhere"));
    assertEquals(1, changes.size());
  }

  @Test
  public void findBlockNameMatchesTheNameTheBlockWouldBeSavedAs() throws Exception {
    saveBlock("Fuzz-Drive", new TwoPointTestComponent("R1", new Point2D.Double(0, 0),
        new Point2D.Double(10, 0)));

    assertEquals("Fuzz-Drive", manager.findBlockName("Fuzz/Drive"));
    assertEquals(BLOCK_NAME, manager.findBlockName("testblock"));
    assertEquals(null, manager.findBlockName("Tremolo"));
  }

  @Test
  public void blockSavedAsSeparateComponentsIsPlacedThatWay() throws Exception {
    List<IDIYComponent<?>> list = Arrays.<IDIYComponent<?>>asList(
        new TwoPointTestComponent("R1", new Point2D.Double(0, 0), new Point2D.Double(10, 0)));
    manager.saveSelectionAsBlock("Separate", BlockInstantiationMode.SEPARATE, list, list);

    assertEquals(BlockInstantiationMode.SEPARATE, manager.getBlockMode("Separate"));
    assertEquals(BlockInstantiationMode.COMPOSITE, manager.getBlockMode(BLOCK_NAME));
  }

  @Test
  public void blockPlacedAsASingleComponentIsWrittenAsBefore() throws Exception {
    String xml = new String(Files.readAllBytes(manager.getBlockFile(BLOCK_NAME).toPath()),
        StandardCharsets.UTF_8);

    assertFalse(xml.contains("blockMode"));
  }

  @Test
  public void changingTheModeKeepsTheRestOfTheBlock() throws Exception {
    manager.setBlockMode(BLOCK_NAME, BlockInstantiationMode.SEPARATE);

    Project project = projectFileManager.readProjectFromFile(
        manager.getBlockFile(BLOCK_NAME).getAbsolutePath(), new ArrayList<String>());
    assertEquals(BlockInstantiationMode.SEPARATE, project.getBlockMode());
    assertEquals(BLOCK_NAME, project.getTitle());
    assertEquals(2, project.getComponents().size());

    manager.setBlockMode(BLOCK_NAME, BlockInstantiationMode.COMPOSITE);

    assertEquals(BlockInstantiationMode.COMPOSITE, manager.getBlockMode(BLOCK_NAME));
  }

  @Test
  public void exportedPackageCarriesTheMode() throws Exception {
    manager.setBlockMode(BLOCK_NAME, BlockInstantiationMode.SEPARATE);
    String packageFile = new File(folder.getRoot(), "package.xml").getAbsolutePath();
    manager.exportBlocks(Arrays.asList(BLOCK_NAME), "jane", packageFile);

    manager.importBlocks(packageFile);

    assertEquals(BlockInstantiationMode.SEPARATE, manager.getBlockMode(BLOCK_NAME + " [jane]"));
  }

  @Test
  public void blockFileOpensInAVersionThatDoesNotKnowTheMode() throws Exception {
    manager.setBlockMode(BLOCK_NAME, BlockInstantiationMode.SEPARATE);
    Path file = manager.getBlockFile(BLOCK_NAME).toPath();
    // an older version knows no such field, which is what renaming it here reproduces
    String xml = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    assertTrue(xml.contains("<blockMode>SEPARATE</blockMode>"));
    Files.write(file, xml.replace("blockMode>", "unknownField>").getBytes(StandardCharsets.UTF_8));

    List<String> warnings = new ArrayList<String>();
    Project project = projectFileManager.readProjectFromFile(file.toString(), warnings);

    assertEquals(2, project.getComponents().size());
    assertEquals(1, warnings.size());
  }

  @Test
  public void onlyDiyFilesDirectlyInTheBlocksFolderAreBlockFiles() {
    assertTrue(manager.isBlockFile(manager.getBlockFile("Anything").getAbsolutePath()));
    assertFalse(manager.isBlockFile(new File(folder.getRoot(), "Project.diy").getAbsolutePath()));
    assertFalse(manager.isBlockFile(
        new File(manager.getBlockFile(BLOCK_NAME).getParentFile(), "notes.txt").getAbsolutePath()));
  }

  private void saveBlock(String name, IDIYComponent<?>... components) throws Exception {
    List<IDIYComponent<?>> list = Arrays.<IDIYComponent<?>>asList(components);
    manager.saveSelectionAsBlock(name, BlockInstantiationMode.COMPOSITE, list, list);
  }
}
