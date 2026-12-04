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
package org.diylc;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.tree.TreePath;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.diylc.appframework.miscutils.ConfigurationManager;
import org.diylc.appframework.miscutils.InMemoryConfigurationManager;
import org.diylc.common.ComponentType;
import org.diylc.common.Favorite;
import org.diylc.common.Favorite.FavoriteType;
import org.diylc.common.IBlockProcessor;
import org.diylc.common.IPlugInPort;
import org.diylc.presenter.BuildingBlockManager;
import org.diylc.presenter.InstantiationManager;
import org.diylc.presenter.Presenter;
import org.diylc.serialization.ProjectFileManager;
import org.diylc.swing.plugins.tree.TreeNode;
import org.diylc.swing.plugins.tree.TreePanel;
import org.diylc.utils.FontScalingUtils;

/**
 * Renders the component tree, exactly as {@link TreePanel} draws it, into PNG images for the book:
 * one image with every category collapsed, and one image per category with that category expanded
 * and its rows split into columns, with the category folder above the first column. Up to
 * {@code columns} columns are used, each holding at least {@code minColumnItems} rows except the
 * last, which takes whatever remains. When every column can meet the minimum, the rows are spread
 * as evenly as possible. The folder counts toward neither. A category whose widest row is wider
 * than {@code wideColumnWidth} would make too wide an image that way, so it gets no more than
 * {@code wideColumns} columns, with the rows spread evenly however many that puts in each.
 *
 * <p>With {@code includeSpecialFolders}, the favorites, recently used and building blocks folders
 * get an image of their own too. They are filled from {@code favorites} and {@code recentlyUsed},
 * lists of component class names, where a recently used entry can also name a block as
 * {@code block:<name>}, and from the default building blocks.
 *
 * <p>Arguments: the path to the JSON configuration, and optionally an output directory that
 * overrides the one in the configuration. A relative output directory in the configuration is
 * resolved against the directory that holds the configuration file. See
 * {@code component-tree-images.sh} for the JVM flags it needs.
 *
 * @author Branislav Stojkovic
 */
public class ComponentTreeImageGenerator {

  private static final String OVERVIEW_FILE = "component-tree.png";
  private static final String CATEGORY_FILE_PREFIX = "component-tree-";

  private final Config config;
  private final File outputDirectory;

  private JFrame frame;
  private TreePanel treePanel;
  private JTree tree;
  private Set<String> categories;

  public ComponentTreeImageGenerator(Config config, File outputDirectory) {
    this.config = config;
    this.outputDirectory = outputDirectory;
  }

  public static void main(String[] args) throws Exception {
    if (args.length < 1) {
      System.out.println("Expected arguments: {config.json} {optional output directory}");
      System.exit(1);
    }
    File configFile = new File(args[0]).getAbsoluteFile();
    Config config = new ObjectMapper().readValue(configFile, Config.class);
    File outputDirectory;
    if (args.length > 1) {
      outputDirectory = new File(args[1]).getAbsoluteFile();
    } else {
      outputDirectory = new File(config.outputDirectory());
      if (!outputDirectory.isAbsolute()) {
        outputDirectory = new File(configFile.getParentFile(), config.outputDirectory());
      }
    }
    validate(config);

    TestConfiguration.initialize();
    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
    // row labels otherwise fill the whole wrap width, which hides where their content ends
    UIManager.put("Tree.textBackground", new Color(0, 0, 0, 0));
    FontScalingUtils.applyFontScaling();

    ComponentTreeImageGenerator generator =
        new ComponentTreeImageGenerator(config, outputDirectory.getCanonicalFile());
    try {
      SwingUtilities.invokeAndWait(() -> {
        try {
          generator.run();
        } catch (IOException e) {
          throw new IllegalStateException(e);
        }
      });
    } catch (InvocationTargetException e) {
      e.getCause().printStackTrace();
      System.exit(1);
    }
    System.exit(0);
  }

  private static void validate(Config config) {
    if (config.outputDirectory() == null) {
      throw new IllegalArgumentException("'outputDirectory' is missing from the configuration");
    }
    if (config.columns() < 1) {
      throw new IllegalArgumentException("'columns' must be at least 1");
    }
    if (config.minColumnItems() < 1) {
      throw new IllegalArgumentException("'minColumnItems' must be at least 1");
    }
  }

  private void run() throws IOException {
    Presenter presenter = new Presenter(new MockView(), InMemoryConfigurationManager.getInstance());
    categories = new HashSet<String>(presenter.getVisibleComponentTypes().keySet());
    if (config.includeSpecialFolders()) {
      populateSpecialFolders(presenter);
    }

    treePanel = new TreePanel(presenter, null);
    // tall enough that the scroll bar never shows, the way the panel looks when nothing overflows
    treePanel.setPreferredSize(new Dimension(config.treeWidth(), 20000));
    frame = new JFrame();
    frame.getContentPane().add(treePanel);
    frame.pack();
    tree = treePanel.getTree();

    if (!outputDirectory.isDirectory() && !outputDirectory.mkdirs()) {
      throw new IOException("Could not create " + outputDirectory);
    }
    Set<String> written = new HashSet<String>();

    collapseAll();
    List<Integer> overviewRows = new ArrayList<Integer>();
    for (int row = 0; row < tree.getRowCount(); row++) {
      if (config.includeSpecialFolders() || categories.contains(categoryAt(row))) {
        overviewRows.add(row);
      }
    }
    write(render(Collections.singletonList(overviewRows), overviewRows, true), OVERVIEW_FILE,
        written);

    Map<String, Integer> categoryRows = new LinkedHashMap<String, Integer>();
    for (int row = 0; row < tree.getRowCount(); row++) {
      String category = categoryAt(row);
      if (category != null && (config.includeSpecialFolders() || categories.contains(category))) {
        categoryRows.put(category, row);
      }
    }
    for (String category : categoryRows.keySet()) {
      collapseAll();
      int folderRow = categoryRows.get(category);
      int childCount = tree.getModel().getChildCount(tree.getPathForRow(folderRow)
          .getLastPathComponent());
      if (childCount == 0) {
        continue;
      }
      tree.expandRow(folderRow);
      frame.validate();

      List<Integer> rows = new ArrayList<Integer>();
      for (int row = folderRow; row <= folderRow + childCount; row++) {
        rows.add(row);
      }
      boolean wide = config.wideColumnWidth() > 0 && contentWidth(rows) > config.wideColumnWidth();
      List<List<Integer>> columns = splitIntoColumns(rows.subList(1, rows.size()), wide);
      columns.get(0).add(0, folderRow);
      write(render(columns, rows, false),
          CATEGORY_FILE_PREFIX + slug(category) + ".png", written);
    }

    removeStaleImages(written);
    frame.dispose();
    System.out.println("Wrote " + written.size() + " images to " + outputDirectory);
  }

  /**
   * Fills the special folders through the same configuration keys the application uses. The tree
   * reads them from {@link ConfigurationManager} when it is created, so this has to run before.
   * Only the blocks are imported, not the default variants, which would change the other images.
   */
  private void populateSpecialFolders(Presenter presenter) {
    Set<String> classNames = new HashSet<String>();
    for (List<ComponentType> types : presenter.getComponentTypes().values()) {
      for (ComponentType type : types) {
        classNames.add(type.getInstanceClass().getCanonicalName());
      }
    }
    ConfigurationManager configManager = ConfigurationManager.getInstance();
    new BuildingBlockManager(configManager, ProjectFileManager.xStreamSerializer,
        new InstantiationManager()).importDefaultBlocks();

    List<Favorite> favorites = new ArrayList<Favorite>();
    for (String className : config.favorites()) {
      checkComponentClass(classNames, className);
      favorites.add(new Favorite(FavoriteType.Component, className));
    }
    configManager.writeValue(IPlugInPort.FAVORITES_KEY, favorites);

    for (String identifier : config.recentlyUsed()) {
      if (!identifier.startsWith(IBlockProcessor.BLOCK_PREFIX)) {
        checkComponentClass(classNames, identifier);
      }
    }
    configManager.writeValue(IPlugInPort.RECENT_COMPONENTS_KEY,
        new ArrayList<String>(config.recentlyUsed()));
  }

  // the tree would otherwise fail on an unknown favorite, and silently skip a recent one
  private static void checkComponentClass(Set<String> classNames, String className) {
    if (!classNames.contains(className)) {
      throw new IllegalArgumentException("Unknown component class " + className);
    }
  }

  private List<List<Integer>> splitIntoColumns(List<Integer> rows, boolean wide) {
    int minItems = config.minColumnItems();
    int columnCount = Math.min(config.columns(), (rows.size() + minItems - 1) / minItems);
    boolean even = rows.size() / columnCount >= minItems;
    if (wide) {
      columnCount = Math.min(columnCount, config.wideColumns());
      even = true;
    }
    List<List<Integer>> columns = new ArrayList<List<Integer>>();
    int start = 0;
    for (int i = 0; i < columnCount; i++) {
      int size;
      if (i == columnCount - 1) {
        size = rows.size() - start;
      } else if (even) {
        // the remainder goes one row each to the leading columns
        size = rows.size() / columnCount + (i < rows.size() % columnCount ? 1 : 0);
      } else {
        size = minItems;
      }
      columns.add(new ArrayList<Integer>(rows.subList(start, start + size)));
      start += size;
    }
    return columns;
  }

  private String categoryAt(int row) {
    Object node = tree.getPathForRow(row).getLastPathComponent();
    if (node instanceof TreeNode && ((TreeNode) node).getComponentType() == null) {
      return ((TreeNode) node).getCategory();
    }
    return null;
  }

  private void collapseAll() {
    for (int row = tree.getRowCount() - 1; row >= 0; row--) {
      tree.collapseRow(row);
    }
    frame.validate();
  }

  /**
   * Draws each list of rows as one column, side by side. Each column is trimmed to the right edge
   * of what it actually draws, because the rows reserve the full wrap width of the panel and would
   * otherwise leave a gap far wider than {@code columnGap} after short names. With
   * {@code withSearchField}, the search field is drawn above the first column, offset from it the
   * same way it is in the panel.
   */
  private BufferedImage render(List<List<Integer>> columns, List<Integer> allRows,
      boolean withSearchField) {
    int rowWidth = rowWidth(allRows);
    double scale = config.scale();
    // the folder row is shorter than a component row, so the columns after the first start level
    // with the first component below the folder rather than with the folder itself
    int followingColumnsY = 0;
    if (columns.size() > 1) {
      List<Integer> first = columns.get(0);
      followingColumnsY = (int) Math.round(
          (tree.getRowBounds(first.get(1)).y - tree.getRowBounds(first.get(0)).y) * scale);
    }
    List<BufferedImage> columnImages = new ArrayList<BufferedImage>();
    int contentWidth = 0;
    int contentHeight = 0;
    for (List<Integer> column : columns) {
      BufferedImage columnImage = renderColumn(column, rowWidth, scale);
      int columnY = columnImages.isEmpty() ? 0 : followingColumnsY;
      columnImages.add(columnImage);
      contentWidth += columnImage.getWidth();
      contentHeight = Math.max(contentHeight, columnY + columnImage.getHeight());
    }

    int padding = (int) Math.round(config.padding() * scale);
    int gap = (int) Math.round(config.columnGap() * scale);
    contentWidth += (columns.size() - 1) * gap;

    BufferedImage searchImage = null;
    int searchX = 0;
    int columnsX = 0;
    int columnsY = 0;
    if (withSearchField) {
      JTextField searchField = treePanel.getSearchField();
      searchImage = renderComponent(searchField, scale);
      // the first row is placed where it sits on screen relative to the search field, which
      // includes the scroll pane border between them
      Point rowOrigin = SwingUtilities.convertPoint(tree, 0,
          tree.getRowBounds(columns.get(0).get(0)).y, treePanel);
      int offsetX = (int) Math.round((searchField.getX() - rowOrigin.x) * scale);
      searchX = Math.max(0, offsetX);
      columnsX = Math.max(0, -offsetX);
      columnsY = (int) Math.round((rowOrigin.y - searchField.getY()) * scale);
      contentWidth = Math.max(columnsX + contentWidth, searchX + searchImage.getWidth());
      contentHeight += columnsY;
    }

    BufferedImage image = new BufferedImage(2 * padding + contentWidth,
        2 * padding + contentHeight, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = image.createGraphics();
    g2d.setColor(Color.decode(config.background()));
    g2d.fillRect(0, 0, image.getWidth(), image.getHeight());
    if (searchImage != null) {
      g2d.drawImage(searchImage, padding + searchX, padding, null);
    }
    int x = padding + columnsX;
    for (int i = 0; i < columnImages.size(); i++) {
      BufferedImage columnImage = columnImages.get(i);
      int columnY = i == 0 ? 0 : followingColumnsY;
      g2d.drawImage(columnImage, x, padding + columnsY + columnY, null);
      x += columnImage.getWidth() + gap;
    }
    g2d.dispose();
    return image;
  }

  private int rowWidth(List<Integer> rows) {
    int rowWidth = 0;
    for (int row : rows) {
      Rectangle bounds = tree.getRowBounds(row);
      rowWidth = Math.max(rowWidth, bounds.x + bounds.width);
    }
    return Math.min(rowWidth, tree.getWidth());
  }

  /**
   * The width, in unscaled tree pixels, of what the rows actually draw, which is what the widest
   * column holding them would measure.
   */
  private int contentWidth(List<Integer> rows) {
    return renderColumn(rows, rowWidth(rows), 1).getWidth();
  }

  private BufferedImage renderColumn(List<Integer> column, int rowWidth, double scale) {
    int top = tree.getRowBounds(column.get(0)).y;
    int height = columnHeight(column);
    BufferedImage image = new BufferedImage((int) Math.ceil(rowWidth * scale),
        (int) Math.ceil(height * scale), BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = image.createGraphics();
    g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    g2d.scale(scale, scale);
    g2d.clipRect(0, 0, rowWidth, height);
    g2d.translate(0, -top);
    // left transparent so that the trim below can find the drawn content, and so the configured
    // background shows through instead of the tree's own
    tree.setOpaque(false);
    tree.print(g2d);
    tree.setOpaque(true);
    g2d.dispose();

    int right = 0;
    for (int px = image.getWidth() - 1; px >= 0 && right == 0; px--) {
      for (int py = 0; py < image.getHeight(); py++) {
        if ((image.getRGB(px, py) >>> 24) != 0) {
          right = px + 1;
          break;
        }
      }
    }
    return image.getSubimage(0, 0, Math.max(1, right), image.getHeight());
  }

  private BufferedImage renderComponent(JComponent component, double scale) {
    BufferedImage image = new BufferedImage((int) Math.ceil(component.getWidth() * scale),
        (int) Math.ceil(component.getHeight() * scale), BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = image.createGraphics();
    g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    // the Aqua text field leaves a margin around its box for the focus ring, and on screen the
    // panel shows through it; without that the box's faint border vanishes against the page
    g2d.setColor(component.getParent().getBackground());
    g2d.fillRect(0, 0, image.getWidth(), image.getHeight());
    g2d.scale(scale, scale);
    component.print(g2d);
    g2d.dispose();
    return image;
  }

  private int columnHeight(List<Integer> column) {
    Rectangle first = tree.getRowBounds(column.get(0));
    Rectangle last = tree.getRowBounds(column.get(column.size() - 1));
    return last.y + last.height - first.y;
  }

  private void write(BufferedImage image, String fileName, Set<String> written)
      throws IOException {
    ImageIO.write(image, "png", new File(outputDirectory, fileName));
    written.add(fileName);
    System.out.println("Wrote " + fileName);
  }

  // a category that was renamed or removed would otherwise leave its old image behind
  private void removeStaleImages(Set<String> written) {
    File[] files = outputDirectory.listFiles();
    if (files == null) {
      return;
    }
    for (File file : files) {
      String name = file.getName();
      if (name.startsWith(CATEGORY_FILE_PREFIX) && name.endsWith(".png")
          && !written.contains(name)) {
        System.out.println("Removing stale " + name);
        file.delete();
      }
    }
  }

  private static String slug(String category) {
    return category.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
        .replaceAll("^-|-$", "");
  }

  public record Config(String outputDirectory, int columns, int minColumnItems, int treeWidth,
      double scale, int padding, int columnGap, String background, int wideColumnWidth,
      int wideColumns, boolean includeSpecialFolders, List<String> favorites,
      List<String> recentlyUsed) {

    public Config {
      if (treeWidth <= 0) {
        treeWidth = 290;
      }
      if (scale <= 0) {
        scale = 2;
      }
      if (wideColumns <= 0) {
        wideColumns = 2;
      }
      if (background == null) {
        background = "#FFFFFF";
      }
      if (favorites == null) {
        favorites = Collections.emptyList();
      }
      if (recentlyUsed == null) {
        recentlyUsed = Collections.emptyList();
      }
    }
  }
}
