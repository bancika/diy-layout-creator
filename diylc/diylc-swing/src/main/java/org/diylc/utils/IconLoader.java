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
package org.diylc.utils;

import java.awt.Color;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;

import org.apache.log4j.Logger;

/**
 * Loads the icons used throughout the UI. A constant whose name has no extension is a
 * <a href="https://lucide.dev">Lucide</a> icon, named after it and vendored as SVG under
 * {@code /diylc-swing-icons/} by {@code fetch-lucide-icons.sh}; any other constant is an image
 * under {@code /diylc-swing-images/}, painted as a vector when it is an SVG.
 *
 * @author Branislav Stojkovic
 */
public enum IconLoader {

  Activity("activity"),
  AlignCenterHorizontal("align-center-horizontal"),
  AlignCenterVertical("align-center-vertical"),
  AlignEndHorizontal("align-end-horizontal"),
  AlignEndVertical("align-end-vertical"),
  AlignHorizontalDistributeCenter("align-horizontal-distribute-center"),
  AlignHorizontalSpaceBetween("align-horizontal-space-between"),
  AlignStartHorizontal("align-start-horizontal"),
  AlignStartVertical("align-start-vertical"),
  AlignVerticalDistributeCenter("align-vertical-distribute-center"),
  AlignVerticalSpaceBetween("align-vertical-space-between"),
  ArrowUpDown("arrow-up-down"),
  Barcode("barcode"),
  Blocks("blocks"),
  BookOpenText("book-open-text"),
  Box("box"),
  Brain("brain"),
  BringToFront("bring-to-front"),
  Bug("bug"),
  ChartSpline("chart-spline"),
  CircleQuestionMark("circle-question-mark"),
  ClipboardList("clipboard-list"),
  ClipboardPaste("clipboard-paste"),
  Cloud("cloud"),
  CloudCog("cloud-cog"),
  CloudDownload("cloud-download"),
  CloudUpload("cloud-upload"),
  Copy("copy"),
  DecimalsArrowRight("decimals-arrow-right"),
  Download("download"),
  Eye("eye"),
  Factory("factory"),
  File("file"),
  FileCode("file-code"),
  FileCog("file-cog"),
  FileDiff("file-diff"),
  FilePen("file-pen"),
  FileSearch("file-search"),
  FileSpreadsheet("file-spreadsheet"),
  FileText("file-text"),
  Flashlight("flashlight"),
  Folder("folder"),
  FolderCog("folder-cog"),
  FolderOpen("folder-open"),
  GapHorizontal("gap-horizontal"),
  Gauge("gauge"),
  GitBranchPlus("git-branch-plus"),
  Globe("globe"),
  GraphPath("graph-path"),
  GraphStar("graph-star"),
  Grid2x2X("grid-2x2-x"),
  Grid3x3("grid-3x3"),
  Group("group"),
  Guitar("guitar"),
  Hammer("hammer"),
  HandHeart("hand-heart"),
  IdCard("id-card"),
  Image("image"),
  ImageOff("image-off"),
  Import("import"),
  Info("info"),
  KeyRound("key-round"),
  LayerArrowDown("layer-arrow-down"),
  LayersPlus("layers-plus"),
  Lightbulb("lightbulb"),
  LightbulbOff("lightbulb-off"),
  Lock("lock"),
  LockOpen("lock-open"),
  LogOut("log-out"),
  Magnet("magnet"),
  Megaphone("megaphone"),
  MessagesSquare("messages-square"),
  Move("move"),
  MousePointer2("mouse-pointer-2"),
  NotebookText("notebook-text"),
  Package("package"),
  PackagePlus("package-plus"),
  Palette("palette"),
  Pin("pin"),
  PinOff("pin-off"),
  Printer("printer"),
  Puzzle("puzzle"),
  Redo2("redo-2"),
  RotateCcw("rotate-ccw"),
  RotateCcwClock("rotate-ccw-clock"),
  RotateCw("rotate-cw"),
  Ruler("ruler"),
  RulerDimensionLine("ruler-dimension-line"),
  Save("save"),
  Scissors("scissors"),
  ScrollText("scroll-text"),
  Search("search"),
  SendToBack("send-to-back"),
  Sheet("sheet"),
  Spline("spline"),
  SquareAxisDashedHorizontal("square-axis-dashed-horizontal"),
  SquareAxisDashedVertical("square-axis-dashed-vertical"),
  SquareDashedMousePointer("square-dashed-mouse-pointer"),
  SquarePen("square-pen"),
  Star("star"),
  StarOff("star-off"),
  SunMoon("sun-moon"),
  TextSearch("text-search"),
  Trash("trash"),
  TriangleExclamationPoint("triangle-exclamation-point"),
  Undo2("undo-2"),
  Ungroup("ungroup"),
  Unlink("unlink"),
  User("user"),
  UserPen("user-pen"),
  UserPlus("user-plus"),
  WandSparkles("wand-sparkles"),
  WholeWord("whole-word"),

  // images that are not Lucide icons: application icons, splash screens, animations and brand
  // artwork
  CloudBg("cloud_bg.png"),
  CloudDelete("cloud_delete.png"),
  CloudEdit("cloud_edit.png"),
  CloudWait("cloud_wait.png"),
  IconLarge("icon_large.png"),
  IconMedium("icon_medium.png"),
  IconSmall("icon_small.png"),
  Patreon("patreon.svg"),
  Spinning("spinning.gif"),
  Splash("splash.png"),
  SplashCeramic("splash_ceramic.png"),
  SplashElectrolytic("splash_electrolytic.png"),
  SplashFilm("splash_film.png"),
  SplashIC("splash_ic.png"),
  SplashResistor("splash_resistor.png");

  private static final Logger LOG = Logger.getLogger(IconLoader.class);

  private static final Color LIGHT_ICON_COLOR = new Color(0x333333);
  private static final Color DARK_ICON_COLOR = new Color(0xcccccc);
  private static final int DEFAULT_SIZE = 16;

  protected String name;
  private final Map<Integer, Icon> svgIcons = new ConcurrentHashMap<Integer, Icon>();

  private IconLoader(String name) {
    this.name = name;
  }

  public Icon getIcon() {
    return getIcon(DEFAULT_SIZE);
  }

  /**
   * @param size width and height in pixels; raster images are always returned at their own size
   */
  public Icon getIcon(int size) {
    if (isSvg()) {
      return svgIcons.computeIfAbsent(size, this::createSvgIcon);
    }
    URL imgURL = getClass().getResource("/diylc-swing-images/" + name);
    if (imgURL != null) {
      return new ImageIcon(imgURL, name);
    } else {
      LOG.error("Couldn't find file: " + name);
      return null;
    }
  }

  public Image getImage() {
    if (isSvg()) {
      ImageIcon icon = (ImageIcon) getIcon();
      return icon == null ? null : icon.getImage();
    }
    BufferedImage img = null;
    try {
      img = ImageIO.read(getClass().getResourceAsStream("/diylc-swing-images/" + name));
    } catch (IOException e) {
      LOG.error("Couldn't find file: " + name);
    }
    return img;
  }

  private boolean isSvg() {
    return isLucide() || name.endsWith(".svg");
  }

  private boolean isLucide() {
    return name.indexOf('.') < 0;
  }

  private Icon createSvgIcon(int size) {
    String path =
        isLucide() ? "/diylc-swing-icons/" + name + ".svg" : "/diylc-swing-images/" + name;
    URL url = getClass().getResource(path);
    if (url == null) {
      LOG.error("Couldn't find file: " + path);
      return null;
    }
    try {
      return new SvgIcon(url, LookAndFeelUtils.themeColor(LIGHT_ICON_COLOR, DARK_ICON_COLOR),
          size);
    } catch (Exception e) {
      LOG.error("Couldn't load icon " + name, e);
      return null;
    }
  }
}
