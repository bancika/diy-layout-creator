/*
 * 
 * l * DIY Layout Creator (DIYLC). Copyright (c) 2009-2025 held jointly by the individual authors.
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
package org.diylc.presenter;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;
import org.diylc.appframework.miscutils.IConfigurationManager;
import org.diylc.appframework.simplemq.MessageDispatcher;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;
import com.thoughtworks.xstream.security.AnyTypePermission;

import org.diylc.common.BlockInstantiationMode;
import org.diylc.common.BuildingBlock;
import org.diylc.common.BuildingBlockPackage;
import org.diylc.common.ComponentType;
import org.diylc.common.EventType;
import org.diylc.common.Favorite;
import org.diylc.common.Favorite.FavoriteType;
import org.diylc.common.IBlockProcessor;
import org.diylc.common.IPlugInPort;
import org.diylc.common.IBlockProcessor.InvalidBlockException;
import org.diylc.components.composite.CompositeComponent;
import org.diylc.core.IDIYComponent;
import org.diylc.core.ISwitch;
import org.diylc.core.Project;
import org.diylc.serialization.ProjectFileManager;

/**
 * Keeps building blocks as {@code .diy} files in the blocks folder, one block per file named
 * after the block. The folder is the only place blocks live: it is scanned once at startup, and
 * changes made from within the application keep the list of names up to date.
 */
public class BuildingBlockManager {

  private static final Logger LOG = Logger.getLogger(BuildingBlockManager.class);

  private static final String BLOCKS_FILE_NAME = "import-defaults/blocks.xml";
  private static final String BLOCK_FILE_EXTENSION = ".diy";
  // characters that at least one supported platform does not allow in a file name
  private static final Pattern UNSAFE_FILE_NAME_CHARS =
      Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");
  // a leading dot hides the file, and Windows drops trailing dots and spaces
  private static final Pattern UNSAFE_FILE_NAME_ENDS = Pattern.compile("^[.\\s]+|[.\\s]+$");

  private IConfigurationManager<?> configManager;
  private ProjectFileManager projectFileManager;
  private InstantiationManager instantiationManager;
  private MessageDispatcher<EventType> messageDispatcher;
  private File blocksDirectory;
  private List<String> blockNames = new ArrayList<String>();

  public BuildingBlockManager(IConfigurationManager<?> configManager,
      ProjectFileManager projectFileManager, InstantiationManager instantiationManager,
      MessageDispatcher<EventType> messageDispatcher, File blocksDirectory) {
    super();
    this.configManager = configManager;
    this.projectFileManager = projectFileManager;
    this.instantiationManager = instantiationManager;
    this.messageDispatcher = messageDispatcher;
    this.blocksDirectory = blocksDirectory;
  }

  /**
   * Runs once at startup: reads the blocks folder, moves blocks still kept in the configuration
   * by an earlier version into it, and adds the factory blocks that are new since the last start.
   */
  public void initialize() {
    if (!blocksDirectory.isDirectory() && !blocksDirectory.mkdirs()) {
      LOG.error("Could not create the building blocks folder " + blocksDirectory);
      return;
    }
    scanBlocks();
    migrateConfigBlocks();
    importDefaultBlocks();
  }

  public List<String> getBlockNames() {
    return new ArrayList<String>(blockNames);
  }

  public File getBlockFile(String blockName) {
    return new File(blocksDirectory, blockName + BLOCK_FILE_EXTENSION);
  }

  void scanBlocks() {
    blockNames.clear();
    File[] files = blocksDirectory.listFiles();
    if (files != null) {
      for (File file : files) {
        String fileName = file.getName();
        if (file.isFile() && !fileName.startsWith(".")
            && fileName.endsWith(BLOCK_FILE_EXTENSION)) {
          blockNames.add(
              fileName.substring(0, fileName.length() - BLOCK_FILE_EXTENSION.length()));
        }
      }
    }
    Collections.sort(blockNames);
  }

  /**
   * Writes every block an earlier version kept in the configuration to its own file and clears
   * the configuration entry. Nothing is cleared unless every file was written, so a failed run is
   * simply repeated on the next start.
   */
  @SuppressWarnings("unchecked")
  void migrateConfigBlocks() {
    Map<String, List<IDIYComponent<?>>> configBlocks =
        (Map<String, List<IDIYComponent<?>>>) configManager.readObject(IBlockProcessor.BLOCKS_KEY,
            null);
    if (configBlocks == null) {
      return;
    }
    // sorted, so that names that clash once made safe for the file system are numbered the same
    // way on every run
    Map<String, List<IDIYComponent<?>>> sortedBlocks =
        new TreeMap<String, List<IDIYComponent<?>>>(configBlocks);
    Map<String, String> renamed = new HashMap<String, String>();
    List<String> written = new ArrayList<String>();
    for (Map.Entry<String, List<IDIYComponent<?>>> entry : sortedBlocks.entrySet()) {
      String name = uniqueName(toFileName(entry.getKey()));
      try {
        writeBlock(name, entry.getValue(), BlockInstantiationMode.COMPOSITE);
      } catch (IOException e) {
        LOG.error("Could not move building blocks out of the configuration", e);
        // the retry would otherwise find these names taken and number them
        for (String writtenName : written) {
          getBlockFile(writtenName).delete();
          blockNames.remove(writtenName);
        }
        return;
      }
      written.add(name);
      addBlockName(name);
      if (!name.equals(entry.getKey())) {
        renamed.put(entry.getKey(), name);
      }
    }
    renameReferences(renamed);
    configManager.writeValue(IBlockProcessor.BLOCKS_KEY, null);
    LOG.info(String.format("Moved %d building blocks from the configuration to %s",
        written.size(), blocksDirectory));
  }

  @SuppressWarnings("unchecked")
  void importDefaultBlocks() {
    try {
      InputStream inputStream = Presenter.class.getResourceAsStream("/" + BLOCKS_FILE_NAME);
      if (inputStream == null) {
        return;
      }
      BufferedInputStream in = new BufferedInputStream(inputStream);
      List<BuildingBlock> defaults =
          (List<BuildingBlock>) ProjectFileManager.xStreamSerializer.fromXML(in);
      in.close();
      importDefaultBlocks(defaults);
    } catch (Exception e) {
      LOG.error("Could not load default blocks", e);
    }
  }

  void importDefaultBlocks(List<BuildingBlock> defaults) {
    LocalDateTime importDate = (LocalDateTime) configManager
        .readObject(IPlugInPort.DEFAULT_BLOCKS_IMPORT_DATE_KEY, LocalDateTime.MIN);

    // as with variants, the import date is the latest date in the bundled file rather than the
    // clock, and never moves backwards
    LocalDateTime newImportDate = importDate;
    int importCount = 0;
    boolean failed = false;

    for (BuildingBlock block : defaults) {
      if (block.getCreatedOn() != null && block.getCreatedOn().isAfter(newImportDate)) {
        newImportDate = block.getCreatedOn();
      }
      if (block.getDeletedOn() != null && block.getDeletedOn().isAfter(newImportDate)) {
        newImportDate = block.getDeletedOn();
      }
      // a deletion stub keeps nothing but its name, so a missing createdOn only means an old
      // entry when the block has not been deleted
      boolean created = block.getCreatedOn() == null ? block.getDeletedOn() == null
          : importDate.compareTo(block.getCreatedOn()) < 0;
      // a withdrawn factory block is left alone: once copied, the file belongs to the user
      if (!created || block.getDeletedOn() != null) {
        continue;
      }
      String name = toFileName(block.getName());
      // a user who had the block before the import date existed keeps their copy, edited or
      // not, and one who deleted it gets it back once
      if (findExisting(name) == null) {
        try {
          writeBlock(name, block.getComponents(), block.getBlockMode());
          addBlockName(name);
          importCount++;
        } catch (IOException e) {
          LOG.error("Could not write default building block " + name, e);
          failed = true;
        }
      }
    }

    // the flag stays so that older versions, which know nothing else, do not import again
    configManager.writeValue(IPlugInPort.DEFAULT_BLOCKS_IMPORTED_KEY, true);
    // keeping the old date makes the next start try a block that could not be written again
    if (!failed) {
      configManager.writeValue(IPlugInPort.DEFAULT_BLOCKS_IMPORT_DATE_KEY, newImportDate);
    }
    if (importCount > 0) {
      LOG.info(String.format("Imported %d default building blocks", importCount));
    }
  }

  public int importBlocks(String fileName) throws IOException {
    LOG.debug(String.format("importBlocks(%s)", fileName));
    File file = new File(fileName);
    if (file.getName().toLowerCase().endsWith(BLOCK_FILE_EXTENSION)) {
      importBlockFile(file);
      fireBlocksChanged();
      return 1;
    }

    BufferedInputStream in = new BufferedInputStream(new FileInputStream(fileName));
    BuildingBlockPackage pkg = (BuildingBlockPackage) projectFileManager.getXStream().fromXML(in);
    in.close();

    if (pkg == null || pkg.getBlocks().isEmpty()) {
      return 0;
    }

    for (Map.Entry<String, List<IDIYComponent<?>>> entry : pkg.getBlocks().entrySet()) {
      String name = toFileName(entry.getKey() + " [" + pkg.getOwner() + "]");
      removeDifferentlyCased(name);
      writeBlock(name, entry.getValue(), pkg.getBlockMode(entry.getKey()));
      addBlockName(name);
    }
    fireBlocksChanged();

    LOG.info(String.format("Loaded building blocks for %d components", pkg.getBlocks().size()));

    return pkg.getBlocks().size();
  }

  private void importBlockFile(File file) throws IOException {
    try {
      // reading it first keeps anything that is not a project out of the blocks folder
      projectFileManager.readProjectFromFile(file.getAbsolutePath(), new ArrayList<String>());
    } catch (Exception e) {
      throw new IOException(e.getMessage(), e);
    }
    String fileName = file.getName();
    String name =
        toFileName(fileName.substring(0, fileName.length() - BLOCK_FILE_EXTENSION.length()));
    removeDifferentlyCased(name);
    Files.copy(file.toPath(), getBlockFile(name).toPath(), StandardCopyOption.REPLACE_EXISTING);
    addBlockName(name);
  }

  public void exportBlocks(List<String> names, String owner, String fileName)
      throws IOException {
    Map<String, List<IDIYComponent<?>>> blocks = new HashMap<String, List<IDIYComponent<?>>>();
    BuildingBlockPackage pkg = new BuildingBlockPackage(blocks, owner);
    for (String name : names) {
      try {
        Project project = readBlockProject(name);
        blocks.put(name, project.getComponents());
        pkg.setBlockMode(name, project.getBlockMode());
      } catch (InvalidBlockException e) {
        throw new IOException("Could not read building block " + name, e);
      }
    }
    BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(fileName));
    ProjectFileManager.xStreamSerializer.toXML(pkg, out);
    out.close();
  }

  /**
   * @param mode {@link BlockInstantiationMode#GROUP} clones every component individually, ready
   *        to be pasted as an auto-grouped set of independent components. Each keeps the name it
   *        was saved with unless the project already uses it, and then gets the next free one.
   *        {@link BlockInstantiationMode#COMPOSITE} clones the components and wraps them in a
   *        single {@link CompositeComponent}, returned as the only element of the result list.
   */
  @SuppressWarnings("unchecked")
  public List<IDIYComponent<?>> loadBlock(String blockName,
      List<IDIYComponent<?>> existingComponents, BlockInstantiationMode mode)
      throws InvalidBlockException {
    LOG.debug(String.format("loadBlock(%s, %s)", blockName, mode));
    Collection<IDIYComponent<?>> components = readBlockProject(blockName).getComponents();
    // clear potential control point every time!
    instantiationManager.setPotentialControlPoint(null);

    if (mode == BlockInstantiationMode.GROUP) {
      // a name such as "Volume" given in the block means something, so it survives placement
      // whenever the project leaves it free
      List<IDIYComponent<?>> clones = new ArrayList<IDIYComponent<?>>();
      List<IDIYComponent<?>> testComponents = new ArrayList<IDIYComponent<?>>(existingComponents);
      Set<String> takenNames = new HashSet<String>();
      for (IDIYComponent<?> existing : existingComponents) {
        takenNames.add(existing.getName());
      }
      for (IDIYComponent<?> c : components)
        try {
          IDIYComponent<?> clone = c.clone();
          if (clone.getName() == null || takenNames.contains(clone.getName())) {
            clone.setName(instantiationManager.createUniqueName(ComponentProcessor.getInstance()
                .extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) clone.getClass()),
                testComponents));
          }
          takenNames.add(clone.getName());
          clone.setId(UUID.randomUUID());
          testComponents.add(clone);
          clones.add(clone);
        } catch (CloneNotSupportedException e) {
          LOG.error("Could not clone component: " + c);
        }
      return clones;
    }

    // COMPOSITE mode: clone components keeping their saved names. Those names surface in the
    // composite's terminal names when pins clash (e.g. "BLK1.R1.1"), so running them through
    // createUniqueName against the whole project would produce meaningless drift and make two
    // instances of the same block resolve different netlist labels.
    List<IDIYComponent<?>> childClones = new ArrayList<IDIYComponent<?>>();
    for (IDIYComponent<?> c : components) {
      try {
        IDIYComponent<?> clone = c.clone();
        clone.setId(UUID.randomUUID());
        childClones.add(clone);
      } catch (CloneNotSupportedException e) {
        LOG.error("Could not clone component: " + c);
      }
      // CompositeComponent does not implement ISwitch (see design decision D6): a switch placed
      // inside a composite still draws and exposes its terminals, but contributes no switching
      // behavior to the netlist. Flag it so this silent difference from group mode isn't a
      // surprise.
      if (c instanceof ISwitch) {
        LOG.warn(String.format(
            "Building block \"%s\" contains a switch (%s). Its switching behavior will not be "
                + "reflected in the netlist when instantiated as a single component.",
            blockName, c.getName()));
      }
    }

    CompositeComponent composite = new CompositeComponent();
    composite.getChildComponents().addAll(childClones);
    composite.initBlockName(blockName);
    composite.setId(UUID.randomUUID());
    ComponentType compositeType =
        ComponentProcessor.getInstance().extractComponentTypeFrom(CompositeComponent.class);
    composite.setName(instantiationManager.createUniqueName(compositeType, existingComponents));

    return Collections.singletonList((IDIYComponent<?>) composite);
  }

  public void saveSelectionAsBlock(String blockName, BlockInstantiationMode mode,
      Collection<IDIYComponent<?>> selectedComponents, List<IDIYComponent<?>> allComponents)
      throws IOException {
    LOG.debug(String.format("saveSelectionAsBlock(%s)", blockName));
    List<IDIYComponent<?>> blockComponents = new ArrayList<IDIYComponent<?>>(selectedComponents);
    Collections.sort(blockComponents, new Comparator<IDIYComponent<?>>() {

      @Override
      public int compare(IDIYComponent<?> o1, IDIYComponent<?> o2) {
        return Integer.valueOf(allComponents.indexOf(o1)).compareTo(allComponents.indexOf(o2));
      }
    });

    if (System.getProperty("org.diylc.WriteStaticBlocks", "false").equalsIgnoreCase("true")) {
      BuildingBlock defaultBlock = new BuildingBlock(blockName, blockComponents);
      defaultBlock.setCreatedOn(LocalDateTime.now().withNano(0));
      defaultBlock.setBlockMode(mode);
      List<BuildingBlock> defaultBlocks = new ArrayList<BuildingBlock>();
      defaultBlocks.add(defaultBlock);
      try {
        BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(BLOCKS_FILE_NAME));
        XStream xStream = new XStream(new DomDriver());
        xStream.addPermission(AnyTypePermission.ANY);
        xStream.toXML(defaultBlocks, out);
        out.close();
        LOG.info("Saved default blocks");
      } catch (IOException e) {
        LOG.error("Could not save default blocks", e);
      }
    } else {
      String name = toFileName(blockName);
      removeDifferentlyCased(name);
      writeBlock(name, blockComponents, mode);
      addBlockName(name);
      fireBlocksChanged();
    }
  }

  public BlockInstantiationMode getBlockMode(String blockName) throws InvalidBlockException {
    return readBlockProject(blockName).getBlockMode();
  }

  /**
   * Rewrites only the mode, so that a block edited in the editor keeps everything else it was
   * saved with.
   */
  public void setBlockMode(String blockName, BlockInstantiationMode mode) throws IOException {
    Project project;
    try {
      project = readBlockProject(blockName);
    } catch (InvalidBlockException e) {
      throw new IOException("Could not read building block " + blockName, e);
    }
    project.setBlockMode(mode);
    projectFileManager.writeProjectToFile(project, getBlockFile(blockName).getAbsolutePath());
  }

  public void deleteBlock(String blockName) {
    LOG.debug(String.format("deleteBlock(%s)", blockName));
    File file = getBlockFile(blockName);
    if (file.exists() && !file.delete()) {
      LOG.error("Could not delete building block file " + file);
      return;
    }
    blockNames.remove(blockName);
    removeFromRecent(blockName);
    fireBlocksChanged();
  }

  /**
   * Adds a block saved from the editor to the list, typically one opened for editing and saved
   * under another name in the blocks folder.
   */
  public void projectSaved(String fileName) {
    if (!isBlockFile(fileName)) {
      return;
    }
    String name = new File(fileName).getName();
    String blockName = name.substring(0, name.length() - BLOCK_FILE_EXTENSION.length());
    if (!blockNames.contains(blockName)) {
      addBlockName(blockName);
      fireBlocksChanged();
    }
  }

  public boolean isBlockFile(String fileName) {
    File file = new File(fileName).getAbsoluteFile();
    return file.getName().endsWith(BLOCK_FILE_EXTENSION)
        && blocksDirectory.getAbsoluteFile().equals(file.getParentFile());
  }

  /**
   * Makes a block name usable as a file name on every supported platform.
   */
  static String toFileName(String blockName) {
    String name = UNSAFE_FILE_NAME_CHARS.matcher(blockName).replaceAll("-");
    name = UNSAFE_FILE_NAME_ENDS.matcher(name).replaceAll("");
    return name.isEmpty() ? "Block" : name;
  }

  private Project readBlockProject(String blockName) throws InvalidBlockException {
    try {
      return projectFileManager
          .readProjectFromFile(getBlockFile(blockName).getAbsolutePath(), new ArrayList<String>());
    } catch (Exception e) {
      LOG.error("Could not read building block " + blockName, e);
      throw new InvalidBlockException();
    }
  }

  private void writeBlock(String name, Collection<IDIYComponent<?>> components,
      BlockInstantiationMode mode) throws IOException {
    Project project = new Project();
    project.setTitle(name);
    project.setBlockMode(mode);
    if (components != null) {
      project.getComponents().addAll(components);
    }
    project.setFileVersion(Presenter.getCurrentVersion());
    projectFileManager.writeProjectToFile(project, getBlockFile(name).getAbsolutePath());
  }

  public String findBlockName(String blockName) {
    return findExisting(toFileName(blockName));
  }

  // file names are compared without case, because macOS and Windows do
  private String findExisting(String name) {
    for (String blockName : blockNames) {
      if (blockName.equalsIgnoreCase(name)) {
        return blockName;
      }
    }
    return null;
  }

  private String uniqueName(String name) {
    String candidate = name;
    int i = 2;
    while (findExisting(candidate) != null) {
      candidate = name + " (" + i++ + ")";
    }
    return candidate;
  }

  // replacing "Preamp" with "preamp" must not leave both behind on a case-sensitive file system
  private void removeDifferentlyCased(String name) {
    String existing = findExisting(name);
    if (existing != null && !existing.equals(name)) {
      getBlockFile(existing).delete();
      blockNames.remove(existing);
    }
  }

  private void addBlockName(String name) {
    if (!blockNames.contains(name)) {
      blockNames.add(name);
      Collections.sort(blockNames);
    }
  }

  private void fireBlocksChanged() {
    if (messageDispatcher != null) {
      messageDispatcher.dispatchMessage(EventType.BUILDING_BLOCKS_CHANGED, getBlockNames());
    }
  }

  // the recently used list, the favorites and the keyboard shortcuts all refer to blocks by name
  @SuppressWarnings("unchecked")
  private void renameReferences(Map<String, String> renamed) {
    if (renamed.isEmpty()) {
      return;
    }
    List<String> recent =
        (List<String>) configManager.readObject(IPlugInPort.RECENT_COMPONENTS_KEY, null);
    if (recent != null) {
      for (int i = 0; i < recent.size(); i++) {
        recent.set(i, renameIdentifier(recent.get(i), renamed));
      }
      configManager.writeValue(IPlugInPort.RECENT_COMPONENTS_KEY, recent);
    }

    List<Favorite> favorites =
        (List<Favorite>) configManager.readObject(IPlugInPort.FAVORITES_KEY, null);
    if (favorites != null) {
      for (int i = 0; i < favorites.size(); i++) {
        Favorite favorite = favorites.get(i);
        if (favorite.getType() == FavoriteType.Block
            && renamed.containsKey(favorite.getName())) {
          favorites.set(i, new Favorite(FavoriteType.Block, renamed.get(favorite.getName())));
        }
      }
      configManager.writeValue(IPlugInPort.FAVORITES_KEY, favorites);
    }

    Map<String, String> shortcuts =
        (Map<String, String>) configManager.readObject(IPlugInPort.COMPONENT_SHORTCUT_KEY, null);
    if (shortcuts != null) {
      for (Map.Entry<String, String> entry : shortcuts.entrySet()) {
        entry.setValue(renameIdentifier(entry.getValue(), renamed));
      }
      configManager.writeValue(IPlugInPort.COMPONENT_SHORTCUT_KEY, shortcuts);
    }
  }

  private static String renameIdentifier(String identifier, Map<String, String> renamed) {
    if (identifier != null && identifier.startsWith(IBlockProcessor.BLOCK_PREFIX)) {
      String newName =
          renamed.get(identifier.substring(IBlockProcessor.BLOCK_PREFIX.length()));
      if (newName != null) {
        return IBlockProcessor.BLOCK_PREFIX + newName;
      }
    }
    return identifier;
  }

  // drop the block from the recently used list too, so it doesn't linger as a dead entry
  @SuppressWarnings("unchecked")
  private void removeFromRecent(String blockName) {
    List<String> recent =
        (List<String>) configManager.readObject(IPlugInPort.RECENT_COMPONENTS_KEY, null);
    if (recent != null && recent.remove(IBlockProcessor.BLOCK_PREFIX + blockName)) {
      configManager.writeValue(IPlugInPort.RECENT_COMPONENTS_KEY, recent);
    }
  }
}
