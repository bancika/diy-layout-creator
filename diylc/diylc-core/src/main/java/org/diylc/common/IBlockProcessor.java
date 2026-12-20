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
package org.diylc.common;

import java.io.IOException;
import java.util.List;

public interface IBlockProcessor {

  /**
   * Where building blocks were kept before they moved to {@code .diy} files in the blocks folder.
   * Read once at startup to move them over, and cleared afterwards.
   */
  public static final String BLOCKS_KEY = "buildingBlocks";
  public static final String DEFAULT_BLOCKS_IMPORTED_KEY = "defaultBlocksImported";
  public static final String DEFAULT_BLOCKS_IMPORT_DATE_KEY = "defaultBlocksImportDate";

  /**
   * Prefix that marks a string as a reference to a building block rather than a component class
   * name. Used wherever components and blocks share a single identifier list, such as keyboard
   * shortcuts ({@code COMPONENT_SHORTCUT_KEY}) and the recently used list
   * ({@link org.diylc.common.IPlugInPort#RECENT_COMPONENTS_KEY}). A block identifier looks like
   * {@code "block:My Block Name"}.
   */
  public static final String BLOCK_PREFIX = "block:";

  /**
   * Names of the building blocks in the blocks folder, sorted. The folder is scanned once at
   * startup, so files added or removed outside the application show up after a restart.
   */
  List<String> getBlockNames();

  /**
   * Absolute path of the {@code .diy} file that holds the given block.
   */
  String getBlockFileName(String blockName);

  /**
   * @return the existing block that a block saved or imported under the given name would replace,
   *         once the name is made safe for the file system and compared without case as macOS and
   *         Windows compare file names, or null when there is none
   */
  String findBlockName(String blockName);

  /**
   * @param mode how a click places the block from now on
   */
  void saveSelectionAsBlock(String blockName, BlockInstantiationMode mode) throws IOException;

  /**
   * Loads the block the way a click places it, as stored in the block file. Blocks that store
   * nothing are placed as a single component.
   */
  void loadBlock(String blockName) throws InvalidBlockException;

  /**
   * Loads the block in the given {@link BlockInstantiationMode}, whatever the block stores.
   */
  void loadBlock(String blockName, BlockInstantiationMode mode) throws InvalidBlockException;

  /**
   * @return how a click places the block
   */
  BlockInstantiationMode getBlockMode(String blockName) throws InvalidBlockException;

  /**
   * Changes how a click places the block, rewriting the block file.
   */
  void setBlockMode(String blockName, BlockInstantiationMode mode) throws IOException;

  void deleteBlock(String blockName);
  
  /**
   * Imports either a {@code .diy} file, which becomes one block named after the file, or an
   * {@code .xml} package written by {@link #exportBlocks(List, String, String)}.
   *
   * @return the number of blocks imported
   */
  int importBlocks(String fileName) throws IOException;

  void exportBlocks(List<String> blockNames, String owner, String fileName) throws IOException;

  public class BlockAlreadyExistsException extends Exception {

    private static final long serialVersionUID = 1L;

  }

  public class InvalidBlockException extends Exception {

    private static final long serialVersionUID = 1L;

  }
}
