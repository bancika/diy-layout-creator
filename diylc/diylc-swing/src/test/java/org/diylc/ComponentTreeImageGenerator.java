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
import javax.swing.JFrame;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.tree.TreePath;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.diylc.appframework.miscutils.InMemoryConfigurationManager;
import org.diylc.presenter.Presenter;
import org.diylc.swing.plugins.tree.TreeNode;
import org.diylc.swing.plugins.tree.TreePanel;
import org.diylc.utils.FontScalingUtils;

/**
 * Renders the component tree, exactly as {@link TreePanel} draws it, into PNG images for the book:
 * one image with every category collapsed, and one image per category with that category expanded
 * and its rows split into columns. Each column holds at most {@code maxItems} rows, so the first
 * column is the category folder followed by {@code maxItems - 1} component types and every further
 * column holds up to {@code maxItems} component types.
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
    // the first column needs room for the folder and at least one component type
    if (config.defaultMaxItems() < 2) {
      throw new IllegalArgumentException("'defaultMaxItems' must be at least 2");
    }
    for (Map.Entry<String, Integer> e : config.categoryMaxItems().entrySet()) {
      if (e.getValue() == null || e.getValue() < 2) {
        throw new IllegalArgumentException(
            "'categoryMaxItems' for '" + e.getKey() + "' must be at least 2");
      }
    }
  }

  private void run() throws IOException {
    Presenter presenter = new Presenter(new MockView(), InMemoryConfigurationManager.getInstance());
    categories = new HashSet<String>(presenter.getVisibleComponentTypes().keySet());

    for (String category : config.categoryMaxItems().keySet()) {
      if (!categories.contains(category)) {
        System.out.println("Warning: 'categoryMaxItems' names an unknown category: " + category);
      }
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
    write(render(Collections.singletonList(overviewRows), overviewRows), OVERVIEW_FILE, written);

    Map<String, Integer> categoryRows = new LinkedHashMap<String, Integer>();
    for (int row = 0; row < tree.getRowCount(); row++) {
      String category = categoryAt(row);
      if (categories.contains(category)) {
        categoryRows.put(category, row);
      }
    }
    for (String category : categoryRows.keySet()) {
      collapseAll();
      int folderRow = categoryRows.get(category);
      tree.expandRow(folderRow);
      frame.validate();
      int childCount = tree.getModel().getChildCount(tree.getPathForRow(folderRow)
          .getLastPathComponent());

      List<Integer> rows = new ArrayList<Integer>();
      for (int row = folderRow; row <= folderRow + childCount; row++) {
        rows.add(row);
      }
      int maxItems = config.categoryMaxItems().getOrDefault(category, config.defaultMaxItems());
      List<List<Integer>> columns = new ArrayList<List<Integer>>();
      for (int i = 0; i < rows.size(); i += maxItems) {
        columns.add(rows.subList(i, Math.min(rows.size(), i + maxItems)));
      }
      write(render(columns, rows), CATEGORY_FILE_PREFIX + slug(category) + ".png", written);
    }

    removeStaleImages(written);
    frame.dispose();
    System.out.println("Wrote " + written.size() + " images to " + outputDirectory);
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
   * otherwise leave a gap far wider than {@code columnGap} after short names.
   */
  private BufferedImage render(List<List<Integer>> columns, List<Integer> allRows) {
    int rowWidth = 0;
    for (int row : allRows) {
      Rectangle bounds = tree.getRowBounds(row);
      rowWidth = Math.max(rowWidth, bounds.x + bounds.width);
    }
    rowWidth = Math.min(rowWidth, tree.getWidth());

    double scale = config.scale();
    List<BufferedImage> columnImages = new ArrayList<BufferedImage>();
    int contentWidth = 0;
    int contentHeight = 0;
    for (List<Integer> column : columns) {
      BufferedImage columnImage = renderColumn(column, rowWidth, scale);
      columnImages.add(columnImage);
      contentWidth += columnImage.getWidth();
      contentHeight = Math.max(contentHeight, columnImage.getHeight());
    }

    int padding = (int) Math.round(config.padding() * scale);
    int gap = (int) Math.round(config.columnGap() * scale);
    BufferedImage image = new BufferedImage(
        2 * padding + contentWidth + (columns.size() - 1) * gap, 2 * padding + contentHeight,
        BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = image.createGraphics();
    g2d.setColor(Color.decode(config.background()));
    g2d.fillRect(0, 0, image.getWidth(), image.getHeight());
    int x = padding;
    for (BufferedImage columnImage : columnImages) {
      g2d.drawImage(columnImage, x, padding, null);
      x += columnImage.getWidth() + gap;
    }
    g2d.dispose();
    return image;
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

  public record Config(String outputDirectory, int defaultMaxItems,
      Map<String, Integer> categoryMaxItems, int treeWidth, double scale, int padding,
      int columnGap, String background, boolean includeSpecialFolders) {

    public Config {
      if (categoryMaxItems == null) {
        categoryMaxItems = Collections.emptyMap();
      }
      if (treeWidth <= 0) {
        treeWidth = 290;
      }
      if (scale <= 0) {
        scale = 2;
      }
      if (background == null) {
        background = "#FFFFFF";
      }
    }
  }
}
