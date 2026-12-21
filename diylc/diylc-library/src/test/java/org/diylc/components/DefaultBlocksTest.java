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
package org.diylc.components;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.diylc.TestConfiguration;
import org.diylc.common.BlockInstantiationMode;
import org.diylc.common.BuildingBlock;
import org.diylc.components.composite.CompositeComponent;
import org.diylc.core.IDIYComponent;
import org.diylc.core.Project;
import org.diylc.netlist.Netlist;
import org.diylc.netlist.NetlistBuilder;
import org.diylc.serialization.ProjectFileManager;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Checks that {@code import-defaults/blocks.xml} loads as factory blocks, each either a full block
 * with its {@code createdOn} or a withdrawal stub carrying only its name and {@code deletedOn}, and
 * that every factory circuit is wired as its reviewed netlist says.
 */
public class DefaultBlocksTest {

  private static final String EXPECTED_NETLIST_FOLDER = "factory-blocks/";
  // characters that at least one supported platform does not allow in a file name
  private static final Pattern UNSAFE_FILE_NAME_CHARS = Pattern.compile("[\\\\/:*?\"<>|]");

  @BeforeClass
  public static void setUp() {
    TestConfiguration.initialize();
  }

  @Test
  public void everyFactoryBlockIsCompleteOrAStub() {
    List<BuildingBlock> blocks = loadBlocks();

    Assert.assertFalse(blocks.isEmpty());
    // block files are named after the blocks, and macOS and Windows compare file names without
    // case
    Set<String> names = new HashSet<String>();
    for (BuildingBlock block : blocks) {
      Assert.assertNotNull(block.getName());
      Assert.assertTrue("duplicate " + block.getName(),
          names.add(block.getName().toLowerCase(Locale.ROOT)));
      if (block.getDeletedOn() == null) {
        Assert.assertNotNull(block.getName(), block.getCreatedOn());
        Assert.assertNotNull(block.getName(), block.getComponents());
        Assert.assertFalse(block.getName(), block.getComponents().isEmpty());
        for (IDIYComponent<?> component : block.getComponents()) {
          Assert.assertFalse(block.getName(), component instanceof CompositeComponent);
        }
      } else {
        Assert.assertNull(block.getName(), block.getComponents());
      }
    }
  }

  /**
   * A block placed as separate components is a circuit, and its netlist in every switch position
   * must match {@code factory-blocks/<block name>.txt}, which was checked against the circuit the
   * block stands for. The failure message carries the block's actual netlist.
   */
  @Test
  public void everyFactoryCircuitHasItsReviewedNetlist() throws Exception {
    for (BuildingBlock block : loadBlocks()) {
      if (block.getDeletedOn() != null
          || block.getBlockMode() != BlockInstantiationMode.SEPARATE) {
        continue;
      }
      Assert.assertFalse(block.getName(),
          UNSAFE_FILE_NAME_CHARS.matcher(block.getName()).find());

      String actual = describeNetlists(block);
      String expected = readExpectedNetlist(block.getName());
      Assert.assertNotNull(String.format("%s has no %s%s.txt; its netlist is:%n%s",
          block.getName(), EXPECTED_NETLIST_FOLDER, block.getName(), actual), expected);
      Assert.assertEquals(block.getName(), expected, actual);
    }
  }

  @SuppressWarnings("unchecked")
  private static List<BuildingBlock> loadBlocks() {
    InputStream in = DefaultBlocksTest.class.getClassLoader()
        .getResourceAsStream("import-defaults/blocks.xml");
    Assert.assertNotNull("blocks.xml is not on the classpath", in);
    return (List<BuildingBlock>) ProjectFileManager.xStreamSerializer.fromXML(in);
  }

  private static String describeNetlists(BuildingBlock block) throws Exception {
    Project project = new Project();
    project.getComponents().addAll(block.getComponents());
    List<Netlist> netlists = new ArrayList<Netlist>(
        NetlistBuilder.extractNetlists(true, project, Collections.emptyList()));
    netlists.sort(Comparator.comparing(Netlist::getSwitchSetupString));
    return netlists.stream().map(Netlist::toString).collect(Collectors.joining("\n"));
  }

  private static String readExpectedNetlist(String blockName) throws IOException {
    InputStream in = DefaultBlocksTest.class.getClassLoader()
        .getResourceAsStream(EXPECTED_NETLIST_FOLDER + blockName + ".txt");
    if (in == null) {
      return null;
    }
    try {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
    } finally {
      in.close();
    }
  }
}
