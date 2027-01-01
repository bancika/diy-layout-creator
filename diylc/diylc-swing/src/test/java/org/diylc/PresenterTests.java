package org.diylc;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.dnd.DnDConstants;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import junit.framework.Assert;
import org.junit.Test;

import org.diylc.appframework.miscutils.ConfigurationManager;
import org.diylc.appframework.miscutils.InMemoryConfigurationManager;
import org.diylc.clipboard.ComponentTransferable;
import org.diylc.common.AlignmentMode;
import org.diylc.common.ComponentType;
import org.diylc.common.DrawOption;
import org.diylc.common.EventType;
import org.diylc.common.Favorite;
import org.diylc.common.IPlugIn;
import org.diylc.common.IPlugInPort;
import org.diylc.common.PCBLayer;
import org.diylc.components.boards.BlankBoard;
import org.diylc.components.chassis.ChassisPanel;
import org.diylc.components.connectivity.Jumper;
import org.diylc.components.connectivity.SolderPad;
import org.diylc.components.passive.Resistor;
import org.diylc.components.composite.CompositeComponent;
import org.diylc.core.BoardUndersideDisplay;
import org.diylc.core.ComponentGroup;
import org.diylc.core.IBoard;
import org.diylc.core.IDIYComponent;
import org.diylc.core.Project;
import org.diylc.core.Template;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.presenter.CanvasGeometry;
import org.diylc.presenter.Presenter;
import org.diylc.presenter.UndersideMirror;
import org.diylc.swing.ActionFactory;
import org.diylc.swing.actions.ComponentCategoryAction;
import org.diylc.swing.actions.ResetCategoriesAction;
import org.diylc.swing.plugins.tree.CustomTreeModel;
import org.diylc.swing.plugins.tree.TreeNode;

public class PresenterTests extends TestBase {
  
  @Test
  public void testComponentLoad() {
    Assert.assertTrue(presenter.getComponentTypes() != null && presenter.getComponentTypes().size() > 0);
  }

  @Test
  public void testTwoClickAdd() {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    Assert.assertEquals(1, presenter.getCurrentProject().getComponents().size());
  }
  
  @Test
  public void testOneClickAdd() {
    instantiateOneClick("Connectivity", "Solder Pad", new Point(1000, 1000));
    Assert.assertEquals(1, presenter.getCurrentProject().getComponents().size());
  }

  @Test
  public void testChassisCompositeIsPlacedUnderExistingComponents() {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));

    CompositeComponent chassis = new CompositeComponent();
    chassis.initBlockName("Chassis");
    chassis.getChildComponents().add(new ChassisPanel());
    chassis.getChildComponents().add(new ChassisPanel());
    List<IDIYComponent<?>> clipboard = new ArrayList<IDIYComponent<?>>();
    clipboard.add(chassis);
    presenter.pasteComponents(new ComponentTransferable(clipboard, "Chassis"), false, true);
    presenter.mouseClicked(new Point(500, 500), MouseEvent.BUTTON1, false, false, false, 1);

    List<IDIYComponent<?>> components = presenter.getCurrentProject().getComponents();
    Assert.assertEquals(2, components.size());
    Assert.assertTrue(components.get(0) instanceof CompositeComponent);
  }

  @Test
  public void testNodeNameHover() {
    final String[] receivedTooltip = new String[1];
    final Point[] receivedPoint = new Point[1];

    org.diylc.common.IPlugIn testPlugin = new org.diylc.common.IPlugIn() {
      @Override
      public void connect(org.diylc.common.IPlugInPort plugInPort) {}

      @Override
      public java.util.EnumSet<org.diylc.common.EventType> getSubscribedEventTypes() {
        return java.util.EnumSet.of(org.diylc.common.EventType.NODE_NAME_HOVER_TOOLTIP);
      }

      @Override
      public void processMessage(org.diylc.common.EventType eventType, Object... params) {
        if (eventType == org.diylc.common.EventType.NODE_NAME_HOVER_TOOLTIP) {
          receivedTooltip[0] = params.length > 0 ? (String) params[0] : null;
          receivedPoint[0] = params.length > 1 ? (Point) params[1] : null;
        }
      }
    };
    presenter.installPlugin(() -> testPlugin);

    // Add first resistor at (1000, 1000) -> (1200, 1000)
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    Assert.assertEquals(1, presenter.getCurrentProject().getComponents().size());

    // Enable node names
    org.diylc.appframework.miscutils.InMemoryConfigurationManager.getInstance().writeValue(
        org.diylc.common.IPlugInPort.SHOW_NODE_NAME_TOOLTIPS_KEY, true);

    // Hover over point 1 (1000, 1000)
    presenter.mouseMoved(new Point(1000, 1000), false, false, false);
    Assert.assertEquals("<b>R1</b>: 1", receivedTooltip[0]);
    Assert.assertEquals(new Point(1000, 1000), receivedPoint[0]);

    // Hover over point 2 (1200, 1000)
    presenter.mouseMoved(new Point(1200, 1000), false, false, false);
    Assert.assertEquals("<b>R1</b>: 2", receivedTooltip[0]);

    // Add second resistor with pin 1 also at (1000, 1000)
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1000, 1200));
    Assert.assertEquals(2, presenter.getCurrentProject().getComponents().size());

    // Hover over point (1000, 1000) - should show both R2 and R1 separated by semicolon
    presenter.mouseMoved(new Point(1000, 1000), false, false, false);
    Assert.assertEquals("<b>R2</b>: 1; <b>R1</b>: 1", receivedTooltip[0]);

    // Hover away
    presenter.mouseMoved(new Point(0, 0), false, false, false);
    Assert.assertNull(receivedTooltip[0]);

    // Hover back over (1000, 1000)
    presenter.mouseMoved(new Point(1000, 1000), false, false, false);
    Assert.assertNotNull(receivedTooltip[0]);

    // Start drag - should hide tooltip
    presenter.dragStarted(new Point(1000, 1000), java.awt.dnd.DnDConstants.ACTION_MOVE, false, false);
    Assert.assertNull(receivedTooltip[0]);

    // End drag
    presenter.dragEnded(new Point(1000, 1000));

    // Disable node names config
    org.diylc.appframework.miscutils.InMemoryConfigurationManager.getInstance().writeValue(
        org.diylc.common.IPlugInPort.SHOW_NODE_NAME_TOOLTIPS_KEY, false);
    presenter.mouseMoved(new Point(1000, 1000), false, false, false);
    Assert.assertNull(receivedTooltip[0]);
  }

  @Test
  public void testCategoryVisibilityDefaults() {
    presenter.resetCategoryVisibility();
    Map<String, List<ComponentType>> all = presenter.getComponentTypes();
    Map<String, List<ComponentType>> visible = presenter.getVisibleComponentTypes();
    Assert.assertEquals(all.keySet(), visible.keySet());
    for (String category : all.keySet()) {
      Assert.assertTrue(presenter.isCategoryEnabled(category));
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  public void testDisableAndEnableCategory() {
    presenter.resetCategoryVisibility();

    final Set<String>[] lastEventDisabled = new Set[1];
    IPlugIn testPlugin = new IPlugIn() {
      @Override
      public void connect(IPlugInPort plugInPort) {}

      @Override
      public EnumSet<EventType> getSubscribedEventTypes() {
        return EnumSet.of(EventType.COMPONENT_CATEGORIES_CHANGED);
      }

      @Override
      public void processMessage(EventType eventType, Object... params) {
        if (eventType == EventType.COMPONENT_CATEGORIES_CHANGED && params.length > 0) {
          lastEventDisabled[0] = (Set<String>) params[0];
        }
      }
    };
    presenter.installPlugin(() -> testPlugin);

    // Disable "Tubes"
    presenter.setCategoryEnabled("Tubes", false);
    Assert.assertFalse(presenter.isCategoryEnabled("Tubes"));
    Assert.assertFalse(presenter.getVisibleComponentTypes().containsKey("Tubes"));
    Assert.assertTrue(presenter.getComponentTypes().containsKey("Tubes"));
    Assert.assertNotNull(lastEventDisabled[0]);
    Assert.assertTrue(lastEventDisabled[0].contains("Tubes"));

    // Also disable "Robotics"
    presenter.setCategoryEnabled("Robotics", false);
    Assert.assertFalse(presenter.isCategoryEnabled("Robotics"));
    Assert.assertFalse(presenter.getVisibleComponentTypes().containsKey("Robotics"));
    Assert.assertTrue(lastEventDisabled[0].contains("Robotics"));
    Assert.assertTrue(lastEventDisabled[0].contains("Tubes"));

    // Check config stores sorted list
    List<String> stored = (List<String>) InMemoryConfigurationManager.getInstance()
        .readObject(IPlugInPort.DISABLED_CATEGORIES_KEY, new ArrayList<String>());
    Assert.assertEquals(2, stored.size());
    Assert.assertEquals("Robotics", stored.get(0));
    Assert.assertEquals("Tubes", stored.get(1));

    // Re-enable "Tubes"
    presenter.setCategoryEnabled("Tubes", true);
    Assert.assertTrue(presenter.isCategoryEnabled("Tubes"));
    Assert.assertTrue(presenter.getVisibleComponentTypes().containsKey("Tubes"));
    Assert.assertFalse(lastEventDisabled[0].contains("Tubes"));
    Assert.assertTrue(lastEventDisabled[0].contains("Robotics"));

    // Reset all
    presenter.resetCategoryVisibility();
    Assert.assertTrue(presenter.isCategoryEnabled("Robotics"));
    Assert.assertTrue(presenter.isCategoryEnabled("Tubes"));
    Assert.assertTrue(lastEventDisabled[0].isEmpty());
  }

  @Test
  public void testComponentCategoryActions() {
    Presenter prodPresenter = new Presenter(view, ConfigurationManager.getInstance());
    prodPresenter.resetCategoryVisibility();

    ComponentCategoryAction catAction =
        ActionFactory.getInstance().createComponentCategoryAction(prodPresenter, "Tubes");
    Assert.assertEquals(true, catAction.getValue(javax.swing.AbstractAction.SELECTED_KEY));

    // Toggle off
    catAction.putValue(javax.swing.AbstractAction.SELECTED_KEY, false);
    catAction.actionPerformed(null);
    Assert.assertFalse(prodPresenter.isCategoryEnabled("Tubes"));

    // Reset via ResetCategoriesAction
    ResetCategoriesAction resetAction =
        ActionFactory.getInstance().createResetCategoriesAction(prodPresenter);
    resetAction.actionPerformed(null);
    Assert.assertTrue(prodPresenter.isCategoryEnabled("Tubes"));
    Assert.assertEquals(true, catAction.getValue(javax.swing.AbstractAction.SELECTED_KEY));
  }

  @Test
  public void testCustomTreeModelRefresh() {
    presenter.resetCategoryVisibility();
    CustomTreeModel treeModel = new CustomTreeModel(presenter);
    Assert.assertTrue(presenter.isCategoryEnabled("Tubes"));

    presenter.setCategoryEnabled("Tubes", false);
    treeModel.refresh();
    Assert.assertFalse(presenter.getVisibleComponentTypes().containsKey("Tubes"));

    presenter.resetCategoryVisibility();
    treeModel.refresh();
    Assert.assertTrue(presenter.getVisibleComponentTypes().containsKey("Tubes"));
  }

  @Test
  public void testTreeSearchFindsVariants() {
    Map<String, List<Template>> variants = new HashMap<String, List<Template>>();
    variants.put(SolderPad.class.getCanonicalName(), new ArrayList<Template>(
        List.of(new Template("My Turret Pad", new HashMap<String, Object>(), null))));
    InMemoryConfigurationManager.getInstance().writeValue(IPlugInPort.TEMPLATES_KEY, variants);
    CustomTreeModel treeModel = new CustomTreeModel(presenter);

    // datasheet model
    Assert.assertEquals(List.of("DIP IC"), searchTree(treeModel, "lm386"));
    // datasheet series
    Assert.assertEquals(List.of("Film Capacitor (Axial)"), searchTree(treeModel, "Mallory"));
    // saved variant
    Assert.assertEquals(List.of("Solder Pad"), searchTree(treeModel, "turret pad"));
    // data that the variants menu does not show, a tube pinout in this case
    Assert.assertEquals(List.of(), searchTree(treeModel, "g2_1"));
  }

  @Test
  public void testTreeSearchWithFavoriteBlock() {
    ConfigurationManager.getInstance().writeValue(IPlugInPort.FAVORITES_KEY,
        new ArrayList<Favorite>(List.of(new Favorite(Favorite.FavoriteType.Block, "My Fuzz"))));
    CustomTreeModel treeModel = new CustomTreeModel(presenter);

    Assert.assertEquals(List.of("My Fuzz"), searchTree(treeModel, "fuzz"));
    Assert.assertEquals(List.of("DIP IC"), searchTree(treeModel, "lm386"));
  }

  @Test
  public void testTreeRowPlacesTheOnlyMatchingVariant() {
    TreeNode row = findRow("lm386", "DIP IC");
    Assert.assertEquals("DIP IC - LM386", row.forDisplay());

    row.getClickListener().mouseClicked(null);
    presenter.mouseClicked(new Point(1000, 1000), MouseEvent.BUTTON1, false, false, false, 1);
    Assert.assertEquals("LM386",
        presenter.getCurrentProject().getComponents().get(0).getValue().toString());
  }

  @Test
  public void testTreeRowStaysPlainWhenTheSearchIsNotForOneVariant() {
    // several TL07x models
    Assert.assertNull(findRow("tl07", "DIP IC").getVariant());
    // the component itself matches, as well as some of its variants
    Assert.assertNull(findRow("ic", "DIP IC").getVariant());
    Assert.assertNull(findRow("", "DIP IC").getVariant());
  }

  @Test
  public void testTreeSearchMatchesEveryWordAgainstTheSamePart() {
    Assert.assertEquals("Film Capacitor (Axial) - Mallory 150, 400 V, 0.022 uF",
        findRow("22nF mallory 400v", "Film Capacitor (Axial)").forDisplay());
    Assert.assertEquals("DIP IC - LM386", findRow("ic LM-386", "DIP IC").forDisplay());

    CustomTreeModel treeModel = new CustomTreeModel(presenter);
    // both words are in the datasheet, but not on the same part
    Assert.assertEquals(List.of(), searchTree(treeModel, "lm386 timer"));
    Assert.assertEquals(List.of(), searchTree(treeModel, "lm368"));
  }

  private TreeNode findRow(String searchText, String componentName) {
    CustomTreeModel treeModel = new CustomTreeModel(presenter);
    treeModel.setSearchText(searchText);
    for (int i = 0; i < treeModel.getChildCount(treeModel.getRoot()); i++) {
      Object category = treeModel.getChild(treeModel.getRoot(), i);
      for (int j = 0; j < treeModel.getChildCount(category); j++) {
        TreeNode node = (TreeNode) treeModel.getChild(category, j);
        if (node.getComponentType() != null
            && node.getComponentType().getName().equals(componentName)) {
          return node;
        }
      }
    }
    throw new AssertionError("No row for " + componentName);
  }

  private static List<String> searchTree(CustomTreeModel treeModel, String text) {
    treeModel.setSearchText(text);
    List<String> found = new ArrayList<String>();
    for (int i = 0; i < treeModel.getChildCount(treeModel.getRoot()); i++) {
      Object category = treeModel.getChild(treeModel.getRoot(), i);
      for (int j = 0; j < treeModel.getChildCount(category); j++) {
        TreeNode node = (TreeNode) treeModel.getChild(category, j);
        found.add(node.getComponentType() == null ? node.toString()
            : node.getComponentType().getName());
      }
    }
    return found;
  }

  @Test
  public void testShiftDragLocksAxis() {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    IDIYComponent<?> resistor = presenter.getCurrentProject().getComponents().get(0);
    Point2D start = new Point2D.Double(resistor.getControlPoint(1).getX(), resistor.getControlPoint(1).getY());

    // hovering a control point of the selected component arms it for dragging
    presenter.mouseMoved(new Point(1200, 1000), false, false, false);
    presenter.dragStarted(new Point(1200, 1000), java.awt.dnd.DnDConstants.ACTION_MOVE, false, true);

    // mostly horizontal gesture locks the horizontal axis
    presenter.dragOver(new Point(1300, 1030));
    Assert.assertTrue(resistor.getControlPoint(1).getX() > start.getX());
    Assert.assertEquals(start.getY(), resistor.getControlPoint(1).getY());

    // the axis holds for the rest of the drag even when the cursor swings toward the vertical
    presenter.dragOver(new Point(1300, 1200));
    Assert.assertEquals(start.getY(), resistor.getControlPoint(1).getY());
    presenter.dragEnded(new Point(1300, 1200));
  }

  @Test
  public void testDragWithoutShiftIsFree() {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    IDIYComponent<?> resistor = presenter.getCurrentProject().getComponents().get(0);
    Point2D start = new Point2D.Double(resistor.getControlPoint(1).getX(), resistor.getControlPoint(1).getY());

    presenter.mouseMoved(new Point(1200, 1000), false, false, false);
    presenter.dragStarted(new Point(1200, 1000), java.awt.dnd.DnDConstants.ACTION_MOVE, false, false);
    presenter.dragOver(new Point(1300, 1100));
    Assert.assertTrue(resistor.getControlPoint(1).getX() > start.getX());
    Assert.assertTrue(resistor.getControlPoint(1).getY() > start.getY());
    presenter.dragEnded(new Point(1300, 1100));
  }

  @Test
  public void testDragWithoutSnappingFromTheStart() {
    assertFreeDrag(IPlugInPort.DND_TOGGLE_SNAP, true);
  }

  @Test
  public void testDisablingSnapDuringDrag() {
    assertFreeDrag(DnDConstants.ACTION_MOVE, false);
  }

  @Test
  public void testDisablingSnapReleasesLockedAxis() {
    assertFreeDrag(DnDConstants.ACTION_MOVE, true);
  }

  private void assertFreeDrag(int startAction, boolean shiftDown) {
    IDIYComponent<?> pad = addThreePads().get(0);
    Point2D before = (Point2D) pad.getControlPoint(0).clone();
    Point start = positionOf(pad);
    Point end = new Point(start.x + 7, start.y + 5);

    presenter.mouseMoved(start, false, shiftDown, false);
    presenter.dragStarted(start, startAction, false, shiftDown);
    presenter.dragActionChanged(IPlugInPort.DND_TOGGLE_SNAP);
    presenter.dragOver(end);
    presenter.dragEnded(end);

    double zoom = presenter.getZoomLevel();
    Assert.assertEquals(7 / zoom, pad.getControlPoint(0).getX() - before.getX(), 1);
    Assert.assertEquals(5 / zoom, pad.getControlPoint(0).getY() - before.getY(), 1);
  }

  @Test
  public void testSnapToNearestPoint() {
    placeSolderPad(new Point(1300, 1100));
    placeSolderPad(new Point(1340, 1100));
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    List<IDIYComponent<?>> components = presenter.getCurrentProject().getComponents();
    IDIYComponent<?> nearPad = components.get(1);
    IDIYComponent<?> resistor = components.get(2);

    // both pads are within the threshold, the one that was added later is closer
    Assert.assertTrue(dragAndSnap(new Point(1200, 1000), new Point(1324, 1112)));
    Assert.assertEquals(0, nearPad.getControlPoint(0).distance(resistor.getControlPoint(1)), 0.01);
  }

  @Test
  public void testSnapOnlyWithinThreshold() {
    placeSolderPad(new Point(1300, 1100));
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    List<IDIYComponent<?>> components = presenter.getCurrentProject().getComponents();
    IDIYComponent<?> pad = components.get(0);
    IDIYComponent<?> resistor = components.get(1);

    Assert.assertFalse(dragAndSnap(new Point(1200, 1000), new Point(1300, 1200)));
    Assert.assertEquals(100, pad.getControlPoint(0).distance(resistor.getControlPoint(1)), 0.01);
    Assert.assertFalse(presenter.snapToNearestPoint(new Point(1300, 1100)));
  }

  @Test
  public void testSnapSkipsPointTakenByOtherEnd() {
    placeSolderPad(new Point(1000, 1000));
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    List<IDIYComponent<?>> components = presenter.getCurrentProject().getComponents();
    IDIYComponent<?> pad = components.get(0);
    IDIYComponent<?> resistor = components.get(1);
    Assert.assertEquals(0, pad.getControlPoint(0).distance(resistor.getControlPoint(0)), 0.01);

    Assert.assertFalse(dragAndSnap(new Point(1200, 1000), new Point(1022, 1000)));
    Assert.assertEquals(20, resistor.getControlPoint(0).distance(resistor.getControlPoint(1)),
        0.01);
  }

  @Test
  public void testStretchThroughUndersideMirror() {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    IDIYComponent<?> resistor = presenter.getCurrentProject().getComponents().get(0);
    IBoard board = boardUnder(resistor);
    Point2D start = new Point2D.Double(resistor.getControlPoint(1).getX(),
        resistor.getControlPoint(1).getY());
    Point inMirror = toScreen(UndersideMirror.createTransform(board).transform(start, null));

    presenter.mouseMoved(inMirror, false, false, false);
    presenter.dragStarted(inMirror, java.awt.dnd.DnDConstants.ACTION_MOVE, false, false);
    presenter.dragOver(new Point(inMirror.x + 100, inMirror.y + 100));
    presenter.dragEnded(new Point(inMirror.x + 100, inMirror.y + 100));

    // the mirror is flipped vertically, so moving down in it moves the point up on the board
    Assert.assertTrue(resistor.getControlPoint(1).getX() > start.getX());
    Assert.assertTrue(resistor.getControlPoint(1).getY() < start.getY());
  }

  @Test
  public void testDragThroughUndersideMirror() {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    IDIYComponent<?> resistor = presenter.getCurrentProject().getComponents().get(0);
    IBoard board = boardUnder(resistor);
    Point2D start0 = new Point2D.Double(resistor.getControlPoint(0).getX(),
        resistor.getControlPoint(0).getY());
    Point2D start1 = new Point2D.Double(resistor.getControlPoint(1).getX(),
        resistor.getControlPoint(1).getY());
    // the hit test reads the areas recorded while drawing
    BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = img.createGraphics();
    presenter.drawCanvas(g2d, EnumSet.of(DrawOption.ZOOM), null, null);
    g2d.dispose();
    Point2D middle = new Point2D.Double((start0.getX() + start1.getX()) / 2, start0.getY());
    Point inMirror = toScreen(UndersideMirror.createTransform(board).transform(middle, null));

    presenter.mouseMoved(inMirror, false, false, false);
    presenter.dragStarted(inMirror, java.awt.dnd.DnDConstants.ACTION_MOVE, false, false);
    presenter.dragOver(new Point(inMirror.x + 100, inMirror.y + 100));
    presenter.dragEnded(new Point(inMirror.x + 100, inMirror.y + 100));

    Assert.assertTrue(resistor.getControlPoint(0).getX() > start0.getX());
    Assert.assertTrue(resistor.getControlPoint(0).getY() < start0.getY());
    Assert.assertEquals(resistor.getControlPoint(0).getY(), resistor.getControlPoint(1).getY());
    Assert.assertEquals(start1.getX() - start0.getX(),
        resistor.getControlPoint(1).getX() - resistor.getControlPoint(0).getX());
  }

  @Test
  public void testPlaceThroughUndersideMirror() {
    BlankBoard board = mirroredBoard();
    Rectangle2D region = UndersideMirror.getMirrorRegion(board);
    Point first = toScreen(new Point2D.Double(region.getMinX() + 100, region.getMinY() + 100));
    Point second = toScreen(new Point2D.Double(region.getMinX() + 200, region.getMinY() + 100));

    instantiateTwoClick("Passive", "Resistor", first, second);

    Resistor resistor = (Resistor) presenter.getCurrentProject().getComponents().get(1);
    Assert.assertEquals(PCBLayer._1, resistor.getBoardSide());
    // created where the mirror shows it, which is on the board itself
    Assert.assertTrue(board.getBoardRectangle().contains(resistor.getControlPoint(0)));
    Assert.assertTrue(board.getBoardRectangle().contains(resistor.getControlPoint(1)));
  }

  @Test
  public void testPlaceUnsidedPartThroughUndersideMirror() {
    BlankBoard board = mirroredBoard();
    Rectangle2D region = UndersideMirror.getMirrorRegion(board);
    Point inMirror = toScreen(new Point2D.Double(region.getCenterX(), region.getCenterY()));
    ComponentType eyeletType = presenter.getComponentTypes().get("Connectivity").stream()
        .filter(x -> x.getName().equals("Eyelet")).findFirst().get();

    presenter.setNewComponentTypeSlot(eyeletType, null, null, false);
    presenter.mouseMoved(inMirror, false, false, false);
    presenter.mouseClicked(inMirror, MouseEvent.BUTTON1, false, false, false, 1);

    IDIYComponent<?> eyelet = presenter.getCurrentProject().getComponents().get(1);
    Assert.assertTrue(board.getBoardRectangle().contains(eyelet.getControlPoint(0)));
  }

  @Test
  public void testDropFromComponentTreeIntoUndersideMirror() {
    BlankBoard board = mirroredBoard();
    Rectangle2D region = UndersideMirror.getMirrorRegion(board);
    Point inMirror = toScreen(new Point2D.Double(region.getCenterX(), region.getCenterY()));
    ComponentType resistorType = presenter.getComponentTypes().get("Passive").stream()
        .filter(x -> x.getName().equals("Resistor")).findFirst().get();

    // what the component tree and the canvas drop target do for a drag and drop
    presenter.setNewComponentTypeSlot(resistorType, null, null, true);
    presenter.dragOver(inMirror);
    presenter.dragEnded(inMirror);

    Assert.assertEquals(2, presenter.getCurrentProject().getComponents().size());
    Resistor resistor = (Resistor) presenter.getCurrentProject().getComponents().get(1);
    Assert.assertEquals(PCBLayer._1, resistor.getBoardSide());
    Assert.assertTrue(board.getBoardRectangle().contains(resistor.getControlPoint(0)));
  }

  @Test
  public void testBoardIsNotSelectableThroughItsUndersideMirror() {
    BlankBoard board = mirroredBoard();
    drawProject();
    Rectangle2D region = UndersideMirror.getMirrorRegion(board);
    Point inMirror = toScreen(new Point2D.Double(region.getCenterX(), region.getCenterY()));

    Assert.assertTrue(presenter.findComponentsAt(inMirror, false).isEmpty());
    presenter.mouseClicked(inMirror, MouseEvent.BUTTON1, false, false, false, 1);
    Assert.assertTrue(presenter.getSelectedComponents().isEmpty());
  }

  @Test
  public void testBoardIsNotDraggedThroughItsUndersideMirror() {
    BlankBoard board = mirroredBoard();
    drawProject();
    Rectangle2D region = UndersideMirror.getMirrorRegion(board);
    Rectangle2D before = board.getBoardRectangle();
    // selected on the board itself, then dragged by its picture in the mirror
    Point onBoard = toScreen(new Point2D.Double(before.getCenterX(), before.getCenterY()));
    presenter.mouseClicked(onBoard, MouseEvent.BUTTON1, false, false, false, 1);
    Assert.assertTrue(presenter.getSelectedComponents().contains(board));
    Point inMirror = toScreen(new Point2D.Double(region.getCenterX(), region.getCenterY()));

    presenter.mouseMoved(inMirror, false, false, false);
    presenter.dragStarted(inMirror, java.awt.dnd.DnDConstants.ACTION_MOVE, false, false);
    presenter.dragOver(new Point(inMirror.x + 100, inMirror.y + 100));
    presenter.dragEnded(new Point(inMirror.x + 100, inMirror.y + 100));

    Assert.assertEquals(before, board.getBoardRectangle());
  }

  // the hit tests read the areas recorded while drawing
  private void drawProject() {
    BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = img.createGraphics();
    presenter.drawCanvas(g2d, EnumSet.of(DrawOption.ZOOM), null, null);
    g2d.dispose();
  }

  // a board with its underside mirror below it, with nothing on it yet
  private BlankBoard mirroredBoard() {
    BlankBoard board = new BlankBoard();
    board.setControlPoint(new Point2D.Double(100, 100), 0);
    board.setControlPoint(new Point2D.Double(700, 500), 1);
    board.setUndersideDisplay(BoardUndersideDisplay.BELOW);
    presenter.getCurrentProject().getComponents().add(board);
    return board;
  }

  // a board reaching 200px past the component on every side, with its underside mirror below it;
  // the component stays selected
  @Test
  public void testDragThroughUndersideMirrorIgnoresPartsTheMirrorDoesNotShow() {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    IDIYComponent<?> resistor = presenter.getCurrentProject().getComponents().get(0);
    IBoard board = boardUnder(resistor);
    // a jumper drawn over the resistor with both ends off the board, so the mirror does not show it
    double y = resistor.getControlPoint(0).getY();
    Jumper jumper = new Jumper();
    jumper.setControlPoint(new Point2D.Double(board.getBoardRectangle().getMinX() - 100, y), 0);
    jumper.setControlPoint(new Point2D.Double(board.getBoardRectangle().getMaxX() + 100, y), 1);
    presenter.getCurrentProject().getComponents().add(jumper);
    Point2D jumperStart =
        new Point2D.Double(jumper.getControlPoint(0).getX(), jumper.getControlPoint(0).getY());
    Point2D resistorStart =
        new Point2D.Double(resistor.getControlPoint(0).getX(), resistor.getControlPoint(0).getY());
    BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g2d = img.createGraphics();
    presenter.drawCanvas(g2d, EnumSet.of(DrawOption.ZOOM), null, null);
    g2d.dispose();
    Point2D middle = new Point2D.Double(
        (resistor.getControlPoint(0).getX() + resistor.getControlPoint(1).getX()) / 2,
        resistor.getControlPoint(0).getY());
    Point inMirror = toScreen(UndersideMirror.createTransform(board).transform(middle, null));

    presenter.mouseMoved(inMirror, false, false, false);
    presenter.dragStarted(inMirror, java.awt.dnd.DnDConstants.ACTION_MOVE, false, false);
    presenter.dragOver(new Point(inMirror.x + 100, inMirror.y + 100));
    presenter.dragEnded(new Point(inMirror.x + 100, inMirror.y + 100));

    Assert.assertTrue(resistor.getControlPoint(0).getX() > resistorStart.getX());
    Assert.assertEquals(jumperStart, jumper.getControlPoint(0));
  }

  @Test
  public void testNodeNameHoverThroughUndersideMirror() {
    final String[] receivedTooltip = new String[1];
    IPlugIn testPlugin = new IPlugIn() {
      @Override
      public void connect(IPlugInPort plugInPort) {}

      @Override
      public EnumSet<EventType> getSubscribedEventTypes() {
        return EnumSet.of(EventType.NODE_NAME_HOVER_TOOLTIP);
      }

      @Override
      public void processMessage(EventType eventType, Object... params) {
        receivedTooltip[0] = params.length > 0 ? (String) params[0] : null;
      }
    };
    presenter.installPlugin(() -> testPlugin);
    InMemoryConfigurationManager.getInstance()
        .writeValue(IPlugInPort.SHOW_NODE_NAME_TOOLTIPS_KEY, true);
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    IDIYComponent<?> resistor = presenter.getCurrentProject().getComponents().get(0);
    IBoard board = boardUnder(resistor);
    Point inMirror = toScreen(
        UndersideMirror.createTransform(board).transform(resistor.getControlPoint(1), null));

    presenter.mouseMoved(inMirror, false, false, false);

    Assert.assertEquals("<b>R1</b>: 2", receivedTooltip[0]);
  }

  private IBoard boardUnder(IDIYComponent<?> component) {
    Point2D first = component.getControlPoint(0);
    Point2D last = component.getControlPoint(component.getControlPointCount() - 1);
    BlankBoard board = new BlankBoard();
    board.setControlPoint(new Point2D.Double(first.getX() - 200, first.getY() - 200), 0);
    board.setControlPoint(new Point2D.Double(last.getX() + 200, last.getY() + 200), 1);
    board.setUndersideDisplay(BoardUndersideDisplay.BELOW);
    presenter.getCurrentProject().getComponents().add(0, board);
    return board;
  }

  private void placeSolderPad(Point point) {
    presenter.setNewComponentTypeSlot(presenter.getComponentTypes().get("Connectivity").stream()
        .filter(x -> x.getName().equals("Solder Pad")).findFirst().get(), null, null, false);
    // a component placed with a single click follows the cursor
    presenter.mouseMoved(point, false, false, false);
    presenter.mouseClicked(point, MouseEvent.BUTTON1, false, false, false, 1);
  }

  private boolean dragAndSnap(Point from, Point to) {
    presenter.mouseMoved(from, false, false, false);
    presenter.dragStarted(from, java.awt.dnd.DnDConstants.ACTION_MOVE, false, false);
    presenter.dragOver(to);
    boolean snapped = presenter.snapToNearestPoint(to);
    presenter.dragEnded(to);
    return snapped;
  }

  // the inverse of the zoom and extra-space scaling the presenter applies to mouse points
  private Point toScreen(Point2D modelPoint) {
    double zoom = presenter.getZoomLevel();
    double extraSpace = InMemoryConfigurationManager.getInstance()
        .readBoolean(IPlugInPort.EXTRA_SPACE_KEY, true)
            ? CanvasGeometry.getExtraSpace(presenter.getCurrentProject())
            : 0;
    return new Point((int) Math.round((modelPoint.getX() + extraSpace) * zoom),
        (int) Math.round((modelPoint.getY() + extraSpace) * zoom));
  }

  @Test
  public void testShiftLocksAxisWhilePlacing() {
    Map<String, List<ComponentType>> componentTypes = presenter.getComponentTypes();
    ComponentType resistorType = componentTypes.get("Passive").stream()
        .filter(x -> x.getName().equals("Resistor")).findFirst().get();
    presenter.setNewComponentTypeSlot(resistorType, null, null, false);
    presenter.mouseClicked(new Point(1000, 1000), IPlugInPort.BUTTON1, false, false, false, 1);
    presenter.mouseMoved(new Point(1030, 1200), false, true, false);
    presenter.mouseClicked(new Point(1030, 1200), IPlugInPort.BUTTON1, false, true, false, 1);

    Assert.assertEquals(1, presenter.getCurrentProject().getComponents().size());
    IDIYComponent<?> resistor = presenter.getCurrentProject().getComponents().get(0);
    Assert.assertEquals(resistor.getControlPoint(0).getX(), resistor.getControlPoint(1).getX());
    Assert.assertTrue(resistor.getControlPoint(1).getY() > resistor.getControlPoint(0).getY());
  }

  @Test
  public void testRotatingWhilePastingLeavesOriginalsAlone() {
    IDIYComponent<?> original = addTwoPadsAndSelectFirst();
    Point2D originalPoint = original.getControlPoint(0);
    pasteTwoPads();

    Assert.assertTrue(presenter.keyPressed(IPlugInPort.VK_RIGHT, false, false, true));
    presenter.mouseClicked(new Point(500, 500), MouseEvent.BUTTON1, false, false, false, 1);

    Assert.assertEquals(originalPoint, original.getControlPoint(0));
    assertPastedOffset(0, 200);
  }

  @Test
  public void testRotatingWhilePastingGoesBothWays() {
    pasteTwoPads();

    presenter.keyPressed(IPlugInPort.VK_LEFT, false, false, true);
    presenter.mouseClicked(new Point(500, 500), MouseEvent.BUTTON1, false, false, false, 1);

    assertPastedOffset(0, -200);
  }

  @Test
  public void testRotatedPasteFollowsTheMouse() {
    pasteTwoPads();

    presenter.rotateSelection(1);
    presenter.mouseMoved(new Point(800, 800), false, false, false);
    presenter.rotateSelection(1);
    presenter.mouseClicked(new Point(800, 800), MouseEvent.BUTTON1, false, false, false, 1);

    assertPastedOffset(-200, 0);
  }

  @Test
  public void testRightClickRotatesPaste() {
    pasteTwoPads();

    presenter.mouseClicked(new Point(500, 500), MouseEvent.BUTTON3, false, false, false, 1);
    presenter.mouseClicked(new Point(500, 500), MouseEvent.BUTTON1, false, false, false, 1);

    assertPastedOffset(0, 200);
  }

  private void pasteTwoPads() {
    presenter.mouseMoved(new Point(500, 500), false, false, false);
    List<IDIYComponent<?>> clipboard = new ArrayList<IDIYComponent<?>>();
    for (int i = 0; i < 2; i++) {
      SolderPad pad = new SolderPad();
      pad.setControlPoint(new Point2D.Double(1000 + 200 * i, 1000), 0);
      clipboard.add(pad);
    }
    presenter.pasteComponents(new ComponentTransferable(clipboard, "Pads"), false, true);
  }

  private void assertPastedOffset(double dx, double dy) {
    List<IDIYComponent<?>> components = presenter.getCurrentProject().getComponents();
    Point2D first = components.get(components.size() - 2).getControlPoint(0);
    Point2D second = components.get(components.size() - 1).getControlPoint(0);
    Assert.assertEquals(dx, second.getX() - first.getX(), 0.01);
    Assert.assertEquals(dy, second.getY() - first.getY(), 0.01);
  }

  @Test
  public void testUndoKeepsSelection() {
    IDIYComponent<?> selected = addTwoPadsAndSelectFirst();
    Project undoState = presenter.getCurrentProject().clone();

    presenter.loadProject(undoState, false, null);

    IDIYComponent<?> restored = presenter.getSelectedComponents().iterator().next();
    Assert.assertEquals(1, presenter.getSelectedComponents().size());
    Assert.assertEquals(selected.getId(), restored.getId());
    Assert.assertNotSame(selected, restored);
    Assert.assertSame(undoState.getComponents().get(0), restored);
  }

  @Test
  public void testUndoDropsComponentsThatNoLongerExist() {
    addTwoPadsAndSelectFirst();
    Project undoState = presenter.getCurrentProject().clone();
    undoState.getComponents().remove(0);

    presenter.loadProject(undoState, false, null);

    Assert.assertTrue(presenter.getSelectedComponents().isEmpty());
  }

  @Test
  public void testUndoDropsLockedComponents() {
    addTwoPadsAndSelectFirst();
    Project undoState = presenter.getCurrentProject().clone();
    undoState.getLockedComponents().add(undoState.getComponents().get(0));

    presenter.loadProject(undoState, false, null);

    Assert.assertTrue(presenter.getSelectedComponents().isEmpty());
  }

  @Test
  public void testUndoSelectsWholeRestoredGroup() {
    addTwoPadsAndSelectFirst();
    Project undoState = presenter.getCurrentProject().clone();
    undoState.getGroupsEx().add(
        ComponentGroup.from(new HashSet<IDIYComponent<?>>(undoState.getComponents()), null));

    presenter.loadProject(undoState, false, null);

    Assert.assertEquals(2, presenter.getSelectedComponents().size());
  }

  @Test
  public void testOpeningProjectClearsSelection() {
    addTwoPadsAndSelectFirst();

    presenter.loadProject(presenter.getCurrentProject().clone(), true, null);

    Assert.assertTrue(presenter.getSelectedComponents().isEmpty());
  }

  @Test
  public void testSelectionKeepsClickOrder() {
    List<IDIYComponent<?>> pads = addThreePads();

    clickPads(pads, 2, 0, 1);
    Assert.assertSame(pads.get(2), firstSelected());

    // toggling the first one off and on again moves it to the end
    presenter.mouseClicked(positionOf(pads.get(2)), MouseEvent.BUTTON1, true, false, false, 1);
    presenter.mouseClicked(positionOf(pads.get(2)), MouseEvent.BUTTON1, true, false, false, 1);
    Assert.assertEquals(3, presenter.getSelectedComponents().size());
    Assert.assertSame(pads.get(0), firstSelected());
  }

  @Test
  public void testReselectingKeepsSelectionOrder() {
    List<IDIYComponent<?>> pads = addThreePads();
    presenter.setSelection(List.of(pads.get(2)), false);

    presenter.setSelection(new HashSet<IDIYComponent<?>>(pads), false);

    Assert.assertSame(pads.get(2), firstSelected());
  }

  @Test
  public void testClickedGroupMemberIsSelectedFirst() {
    List<IDIYComponent<?>> pads = addThreePads();
    Project project = presenter.getCurrentProject();
    project.getGroupsEx().add(ComponentGroup.from(pads, null));
    presenter.loadProject(project, true, null);
    drawProject();

    clickPads(pads, 1);

    Assert.assertEquals(3, presenter.getSelectedComponents().size());
    Assert.assertSame(pads.get(1), firstSelected());
  }

  @Test
  public void testUndoKeepsSelectionOrder() {
    List<IDIYComponent<?>> pads = addThreePads();
    clickPads(pads, 2, 0, 1);

    presenter.loadProject(presenter.getCurrentProject().clone(), false, null);

    Assert.assertEquals(pads.get(2).getId(), ((IDIYComponent<?>) firstSelected()).getId());
  }

  @Test
  public void testDuplicateKeepsProjectAndSelectionOrder() {
    List<IDIYComponent<?>> pads = addThreePads();
    clickPads(pads, 2, 0, 1);

    presenter.duplicateSelection();

    List<IDIYComponent<?>> components = presenter.getCurrentProject().getComponents();
    Assert.assertEquals(6, components.size());
    Assert.assertSame(components.get(5), firstSelected());
    for (int i = 0; i < 2; i++) {
      Assert.assertTrue(components.get(3 + i).getControlPoint(0).getX()
          < components.get(4 + i).getControlPoint(0).getX());
    }
  }

  @Test
  public void testAlignUsesFirstSelectedComponent() {
    List<IDIYComponent<?>> pads = addThreePads();
    clickPads(pads, 1, 0, 2);
    double y = pads.get(1).getControlPoint(0).getY();
    Assert.assertTrue(pads.get(0).getControlPoint(0).getY() < y);

    presenter.alignSelection(AlignmentMode.TOP);

    for (IDIYComponent<?> pad : pads) {
      Assert.assertEquals(y, pad.getControlPoint(0).getY(), 0.01);
    }
  }

  private List<IDIYComponent<?>> addThreePads() {
    for (int i = 0; i < 3; i++) {
      SolderPad pad = new SolderPad();
      pad.setControlPoint(new Point2D.Double(200 + i * 200, 200 + i * 100), 0);
      presenter.getCurrentProject().getComponents().add(pad);
    }
    drawProject();
    return new ArrayList<IDIYComponent<?>>(presenter.getCurrentProject().getComponents());
  }

  private void clickPads(List<IDIYComponent<?>> pads, int... indices) {
    for (int i = 0; i < indices.length; i++) {
      presenter.mouseClicked(positionOf(pads.get(indices[i])), MouseEvent.BUTTON1, i > 0, false,
          false, 1);
    }
  }

  private Point positionOf(IDIYComponent<?> component) {
    return toScreen(component.getControlPoint(0));
  }

  private Object firstSelected() {
    return presenter.getMutualSelectionProperties().get(0).getOwnerObject();
  }

  private IDIYComponent<?> addTwoPadsAndSelectFirst() {
    instantiateOneClick("Connectivity", "Solder Pad", new Point(1000, 1000));
    instantiateOneClick("Connectivity", "Solder Pad", new Point(1400, 1000));
    IDIYComponent<?> first = presenter.getCurrentProject().getComponents().get(0);
    presenter.setSelection(List.of(first), false);
    return first;
  }

  @Test
  public void testMovingCommonNodeMovesStuckLead() {
    assertStuckPointFollows(true);
  }

  @Test
  public void testMovingStuckComponentMovesCommonNode() {
    assertStuckPointFollows(false);
  }

  private void assertStuckPointFollows(boolean moveCommonNode) {
    instantiateTwoClick("Passive", "Resistor", new Point(1000, 1000), new Point(1200, 1000));
    instantiateOneClick("Misc", "Common Node", new Point(1000, 1000));
    IDIYComponent<?> resistor = null;
    IDIYComponent<?> commonNode = null;
    for (IDIYComponent<?> c : presenter.getCurrentProject().getComponents()) {
      if (c instanceof Resistor) {
        resistor = c;
      } else {
        commonNode = c;
      }
    }
    commonNode.setControlPoint(resistor.getControlPoint(0), 0);
    IDIYComponent<?> moved = moveCommonNode ? commonNode : resistor;
    IDIYComponent<?> following = moveCommonNode ? resistor : commonNode;
    double startY = following.getControlPoint(0).getY();

    presenter.setSelection(List.of(moved), false);
    presenter.nudgeSelection(new Size(0d, SizeUnit.in), new Size(1d, SizeUnit.in), true);

    Assert.assertTrue(moved.getControlPoint(0).getY() > startY);
    Assert.assertEquals(moved.getControlPoint(0).getY(), following.getControlPoint(0).getY(), 0.01);
  }

//  @Test
//  public void testLoadVariants() {
//    try {
//      ComponentType resistorType = presenter.getComponentTypes().get("Passive").stream().filter(x -> x.getName().equals("Resistor")).findAny().get();
//      List<Template> variantsFor = presenter.getVariantsFor(resistorType);
//      Assert.assertEquals(0, variantsFor.size());
//      presenter.importVariants("./test/resources/variants_test.xml");
//      variantsFor = presenter.getVariantsFor(resistorType);
//      Assert.assertTrue(!variantsFor.isEmpty());
//    } catch (IOException e) {
//      Assert.fail(e.getMessage());
//    }
//  }
//
//  @Test
//  public void testLoadBlocks() {
//    try {
//      int blocks = presenter.importBlocks("./test/resources/blocks_test.xml");
//      Assert.assertTrue(blocks > 0);
//    } catch (IOException e) {
//      Assert.fail(e.getMessage());
//    }
//  }
}
