/*
 * 
l * DIY Layout Creator (DIYLC). Copyright (c) 2009-2025 held jointly by the individual authors.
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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.dnd.DnDConstants;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;
import org.apache.log4j.Logger;
import org.diylc.appframework.miscutils.IConfigListener;
import org.diylc.appframework.miscutils.IConfigurationManager;
import org.diylc.appframework.miscutils.Utils;
import org.diylc.appframework.simplemq.MessageDispatcher;
import org.diylc.appframework.update.Version;
import org.diylc.appframework.update.VersionNumber;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;
import com.thoughtworks.xstream.security.AnyTypePermission;

import org.diylc.clipboard.ComponentTransferable;
import org.diylc.common.*;
import org.diylc.core.*;
import org.diylc.core.annotations.IAutoCreator;
import org.diylc.core.gerber.GerberExporter;
import org.diylc.core.measures.ResizeDimensions;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.filter.IComponentFilter;
import org.diylc.filter.IMirroringFilter;
import org.diylc.lang.LangUtil;
import org.diylc.netlist.INetlistParser;
import org.diylc.netlist.Netlist;
import org.diylc.netlist.AbstractNetlistAnalyzer;
import org.diylc.netlist.NetlistBuilder;
import org.diylc.netlist.NetlistException;
import org.diylc.plugins.chatbot.service.ChatbotService;
import org.diylc.plugins.cloud.service.CloudService;
import org.diylc.plugins.compare.service.CompareService;
import org.diylc.serialization.ProjectFileManager;
import org.diylc.test.DIYTest;
import org.diylc.test.Snapshot;
import org.diylc.utils.Constants;
import org.diylc.utils.ReflectionUtils;

/**
 * The main presenter class, contains core app logic and drawing routines.
 * 
 * @author Branislav Stojkovic
 */
public class Presenter implements IPlugInPort {

  private static final String REACHED_BOTTOM =
      LangUtil.translate("Selected component(s) have reached the bottom of their layer. Do you want to force the selection to the back?");
  private static final String SEND_SELECTION_TO_BACK = LangUtil.translate("Send Selection to Back");
  private static final String SAVE_AS_VARIANT = LangUtil.translate("Save as Variant");
  private static final String VARIANT_EXISTS = LangUtil.translate("A variant with that name already exists. Overwrite?");
  private static final String ROTATE_CHANGE =
      LangUtil.translate("Selection contains components that cannot be rotated. Do you want to exclude them?");
  private static final String MIRRORING_CHANGE =
      LangUtil.translate("Mirroring operation will change the circuit. Do you want to continue?");
  private static final String MIRROR_SELECTION = LangUtil.translate("Mirror Selection");
  private static final String ROTATE_SELECTION = LangUtil.translate("Rotate Selection");
  private static final String CANNOT_MIRROR =
      LangUtil.translate("Selection contains components that cannot be mirrored. Do you want to exclude them?");
  private static final String BRING_SELECTION_TO_FRONT = LangUtil.translate("Bring Selection to Front");
  private static final String REACHED_TOP =
      LangUtil.translate("Selected component(s) have reached the top of their layer. Do you want to force the selection to the top?");
  private static final String WARNING = LangUtil.translate("Warning");
  private static final String UNSAVED_CHANGES = LangUtil.translate("There are unsaved changes. Would you like to save them?");
  private static final String ERROR_SLOT = LangUtil.translate("Could not set component type slot. Check log for details.");
  private static final String ERROR_SAVE = LangUtil.translate("Could not save the project to file. Check the log for details.");
  private static final String ERROR_CREATE = LangUtil.translate("Could not create component. Check log for details.");
  private static final String ERROR_EDIT = LangUtil.translate("Error occurred while editing selection. Check the log for details.");
  private static final String ERROR_NEW = LangUtil.translate("Could not create a new file. Check the log for details.");
  private static final String ERROR = LangUtil.translate("Error");
  private static final String APPLY_ERROR = LangUtil.translate("Could not apply changes. Check the log for details.");
  private static final String APPLY_SELECTION_ERROR =
      LangUtil.translate("Could not apply changes to the selection. Check the log for details.");
  private static final String GROUP_NAME_PROMPT = LangUtil.translate("Enter group name:");
  private static final String GROUP_COMPONENTS = LangUtil.translate("Group Components");

  private static final Logger LOG = Logger.getLogger(Presenter.class);

  public static final Double[] ZOOM_LEVELS =
      {0.25d, 0.3333d, 0.5d, 0.6667d, 0.75d, 1d, 1.25d, 1.5d, 2d, 2.5d, 3d};

  private static VersionNumber CURRENT_VERSION = null;

  public static final String DEFAULTS_KEY_PREFIX = "default.";

  public static final List<IDIYComponent<?>> EMPTY_SELECTION = Collections.emptyList();

  public static final int ICON_SIZE = 32;

  private static final int MAX_RECENT_FILES = 20;

  // screen pixels the cursor has to travel with shift held before the dominant direction is
  // picked, so that hand jitter right after pressing shift does not choose the axis
  private static final int AXIS_LOCK_THRESHOLD = 4;
  // how far a dragged control point can snap to a sticky point, in screen pixels; about 1cm of the
  // project at 100% zoom
  private static final int SNAP_THRESHOLD = 80;

  private Project currentProject;

  // Maps component class names to ComponentType objects.
  private List<IPlugIn> plugIns;

  // in the order of selection, as align and edit work relative to the first selected component
  private Set<IDIYComponent<?>> selectedComponents;
  // Maps components that have at least one dragged point to set of indices
  // that designate which of their control points are being dragged.
  private Map<IDIYComponent<?>, Set<Integer>> controlPointMap;
  private GroupAndLockIndex groupAndLockIndex;

  // Utilities
  // private Cloner cloner;
  // the canvas's own, which records areas as it paints, and one for exports, which records nothing
  private ProjectRenderer canvasRenderer;
  private ProjectRenderer exportRenderer;
  private ViewState viewState;
  private ComponentAreaIndex areaIndex;
  private ContinuityModel continuityModel;
  private ProjectFileManager projectFileManager;
  private InstantiationManager instantiationManager;
  private VariantManager variantManager;
  private BuildingBlockManager buildingBlockManager;
  private AlignmentManager alignmentManager;

  private Rectangle selectionRect;

  private final IView view;
  private IConfigurationManager<?> configManager;

  private MessageDispatcher<EventType> messageDispatcher;

  // Layers
  // private Set<ComponentLayer> lockedLayers;
  // private Set<ComponentLayer> visibleLayers;

  // D&D
  private boolean dragInProgress = false;
  // Previous mouse location, not scaled for zoom factor.
  private Point2D previousDragPoint = null;
  private Project preDragProject = null;
  private int dragAction;
  private Point2D previousScaledPoint;
  // Shift held when a drag starts constrains it to the horizontal or vertical line through the
  // drag start point for the whole drag. The state is not followed mid-drag because native DnD on
  // macOS keeps reporting the modifiers captured at the start.
  private Point2D dragStartPoint = null;
  private boolean dragShiftDown = false;
  private AxisLock lockedAxis = null;
  // false when whole components are dragged by their body
  private boolean draggingControlPoint = false;
  // The board whose Underside Display mirror a drag started in. Every point of that drag is
  // reflected through it, so the drag acts on the components themselves; null for a drag in the
  // main view.
  private IBoard dragMirrorBoard = null;
  // the board whose mirror the control points in controlPointMap were found through
  private IBoard hoverMirrorBoard = null;
  // the board whose Underside Display mirror the component in the slot is being placed through;
  // null when it is placed in the main view
  private IBoard placementMirrorBoard = null;

  private DIYTest test = null;

  private OperationMode operationMode;

  private String lastHoveredNodeText = null;
  
  public Presenter(IView view, IConfigurationManager<?> configManager) {
    this(view, configManager, false);
  }

  public Presenter(IView view, IConfigurationManager<?> configManager, boolean importVariantsAndBlocks) {
    this(view, configManager, importVariantsAndBlocks, new MessageDispatcher<EventType>(true));
  }

  // New constructor for testing
  protected Presenter(IView view, IConfigurationManager<?> configManager, boolean importVariantsAndBlocks, MessageDispatcher<EventType> messageDispatcher) {
    super();
    this.view = view;
    this.configManager = configManager;
    this.messageDispatcher = messageDispatcher;
    plugIns = new ArrayList<IPlugIn>();
    selectedComponents = new LinkedHashSet<IDIYComponent<?>>();
    groupAndLockIndex = new GroupAndLockIndex();
    currentProject = new Project();
    viewState = new ViewState(messageDispatcher, configManager);
    areaIndex = new ComponentAreaIndex();
    continuityModel = new ContinuityModel(areaIndex, this::recordMissingAreas);
    canvasRenderer = new ProjectRenderer(areaIndex, continuityModel);
    exportRenderer = new ProjectRenderer(null, null);
    projectFileManager = new ProjectFileManager(messageDispatcher);
    instantiationManager = new InstantiationManager();
    variantManager = new VariantManager(configManager, projectFileManager.getXStream());
    buildingBlockManager = new BuildingBlockManager(configManager, projectFileManager,
        instantiationManager, messageDispatcher,
        new File(Utils.getUserDataDirectory("diylc"), "blocks"));
    alignmentManager = new AlignmentManager();

    if (importVariantsAndBlocks) {
      variantManager.upgradeVariants(getComponentTypes());
      variantManager.importDefaultVariants();
      buildingBlockManager.initialize();
    }

    configManager.addConfigListener(IPlugInPort.SHOW_NODE_NAME_TOOLTIPS_KEY, new IConfigListener() {
      @Override
      public void valueChanged(String key, Object value) {
        lastHoveredNodeText = null;
        messageDispatcher.dispatchMessage(EventType.NODE_NAME_HOVER_TOOLTIP, null, null);
      }
    });

    configManager.addConfigListener(IPlugInPort.DISABLED_CATEGORIES_KEY, new IConfigListener() {
      @Override
      public void valueChanged(String key, Object value) {
        messageDispatcher.dispatchMessage(EventType.COMPONENT_CATEGORIES_CHANGED,
            getDisabledCategories());
      }
    });
  }

  public void installPlugin(Supplier<IPlugIn> plugInSupplier) {
    try {
      IPlugIn plugIn = plugInSupplier.get();
//      LOG.info(String.format("installPlugin(%s)", plugIn.getClass().getSimpleName()));
      plugIns.add(plugIn);
      plugIn.connect(this);
      messageDispatcher.registerListener(plugIn);
    } catch (Exception e) {
      LOG.error("Error while installing plugin", e);
    }
  }

  public void dispose() {
    for (IPlugIn plugIn : plugIns) {
      messageDispatcher.unregisterListener(plugIn);
    }
  }

  // IPlugInPort

  @Override
  public java.lang.Double[] getAvailableZoomLevels() {
    return ZOOM_LEVELS;
  }

  @Override
  public double getZoomLevel() {
    return viewState.getZoomLevel();
  }

  @Override
  public void setZoomLevel(double zoomLevel) {
    if (viewState.getZoomLevel() == zoomLevel) {
      return;
    }
//    LOG.info(String.format("setZoomLevel(%s)", zoomLevel));
    viewState.setZoomLevel(zoomLevel);
  }

  @Override
  public Cursor getCursorAt(Point point, boolean ctrlDown, boolean shiftDown, boolean altDown) {
    // Only change the cursor if we're not making a new component.
    if (operationMode == OperationMode.HIGHLIGHT_CONNECTED_AREAS || altDown) {
      return Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR);
    }

    if (instantiationManager.getComponentTypeSlot() == null) {
      // Scale point to remove zoom factor.
      Point2D scaledPoint = scalePoint(point);
      if (controlPointMap != null && !controlPointMap.isEmpty()) {
        return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
      }
      if (scaledPoint != null && !findComponentsAtScaled(scaledPoint, false).isEmpty()) {
        return Cursor.getPredefinedCursor(Cursor.HAND_CURSOR);
      }
    }

    return Cursor.getDefaultCursor();
  }

  @Override
  public Dimension getCanvasDimensions(boolean useZoom, boolean includeExtraSpace) {
    return CanvasGeometry.getCanvasDimensions(currentProject, useZoom ? viewState.getZoomLevel()
        : 1 / Constants.PIXEL_SIZE, includeExtraSpace);
  }

  @Override
  public Project getCurrentProject() {
    return currentProject;
  }

  @Override
  public void loadProject(Project project, boolean freshStart, String filename) {
    LOG.info(String.format("loadProject(%s, %s)", project.getTitle(), freshStart));
    Set<IDIYComponent<?>> oldSelection = selectedComponents;
    this.currentProject = project;
    placementMirrorBoard = null;
    groupAndLockIndex.invalidate();
    areaIndex.clear();
    continuityModel.clear();
    DrawingCache.Instance.clear();
    updateSelection(EMPTY_SELECTION);
    messageDispatcher.dispatchMessage(EventType.PROJECT_LOADED, project, freshStart, filename);
    if (!freshStart) {
      // listeners can only resolve the new components once they have received the project
      updateSelection(SelectionRestorer.restore(oldSelection, project, groupAndLockIndex));
    }
    messageDispatcher.dispatchMessage(EventType.REPAINT);
    messageDispatcher.dispatchMessage(EventType.LAYER_STATE_CHANGED, currentProject.getLockedLayers());
    messageDispatcher.dispatchMessage(EventType.LAYER_VISIBILITY_CHANGED, currentProject.getHiddenLayers());
  }

  @Override
  public void createNewProject() {
    LOG.info("createNewFile()");
    try {
      Project project = new Project();
      instantiationManager.fillWithDefaultProperties(project, null);
      loadProject(project, true, null);
      projectFileManager.startNewFile();      
    } catch (Exception e) {
      LOG.error("Could not create new file", e);
      view.showMessage(ERROR_NEW, ERROR, IView.ERROR_MESSAGE);
    }
  }

  @Override
  public void loadProjectFromFile(String fileName) {
    LOG.info(String.format("loadProjectFromFile(%s)", fileName));
    List<String> warnings = null;
    try {
      warnings = new ArrayList<String>();
      Project project = (Project) projectFileManager.deserializeProjectFromFile(fileName, warnings);
      loadProject(project, true, fileName);
      projectFileManager.fireFileStatusChanged();
      if (!warnings.isEmpty()) {
        StringBuilder builder = new StringBuilder("<html>File was opened, but there were some issues with it:<br><br>");
        for (String warning : warnings) {
          builder.append(warning);
          builder.append("<br>");
        }
        builder.append("</html");
        view.showMessage(builder.toString(), WARNING, IView.WARNING_MESSAGE);
      }
      addToRecentFiles(fileName);
    } catch (Exception ex) {
      LOG.error("Could not load file", ex);
      String errorMessage = "Could not open file " + fileName + ". Check the log for details.";
      if (warnings != null && !warnings.isEmpty()) {
        errorMessage += " Possible reasons are:\n\n";
        for (String warn : warnings) {
          errorMessage += warn;
          errorMessage += "\n";
        }
      }
      view.showMessage(errorMessage, ERROR, IView.ERROR_MESSAGE);
    }
  }

  @SuppressWarnings("unchecked")
  private void addToRecentFiles(String fileName) {
    // blocks are reached from the component tree and the toolbox, and would only push projects
    // off the list
    if (buildingBlockManager.isBlockFile(fileName)) {
      return;
    }
    List<String> recentFiles = (List<String>) configManager.readObject(RECENT_FILES_KEY, null);
    if (recentFiles == null)
      recentFiles = new ArrayList<String>();
    recentFiles.remove(fileName);
    recentFiles.add(0, fileName);
    while (recentFiles.size() > MAX_RECENT_FILES)
      recentFiles.remove(recentFiles.size() - 1);
    configManager.writeValue(RECENT_FILES_KEY, recentFiles);
  }

  @Override
  public boolean allowFileAction() {
    if (projectFileManager.isModified()) {
      int response =
          view.showConfirmDialog(UNSAVED_CHANGES, WARNING,
              IView.YES_NO_CANCEL_OPTION, IView.WARNING_MESSAGE);      
      if (response == IView.YES_OPTION) {
        if (this.getCurrentFileName() == null) {
          File file = view.promptFileSave();
          if (file == null) {
            return false;
          }
          saveProjectToFile(file.getAbsolutePath(), false);
        } else {
          saveProjectToFile(this.getCurrentFileName(), false);
        }
      }
      return response != IView.CANCEL_OPTION && response >= 0;
    }
    return true;
  }

  @Override
  public void saveProjectToFile(String fileName, boolean isBackup) {
    LOG.info(String.format("saveProjectToFile(%s)", fileName));
    try {
      currentProject.setFileVersion(getCurrentVersion());
      projectFileManager.serializeProjectToFile(currentProject, fileName, isBackup);
      if (!isBackup) {
        addToRecentFiles(fileName);
        buildingBlockManager.projectSaved(fileName);
      }
    } catch (Exception ex) {
      LOG.error("Could not save file", ex);
      if (!isBackup) {
        view.showMessage(ERROR_SAVE, ERROR,
            IView.ERROR_MESSAGE);
      }
    }
  }
  
  @Override
  public void exportToGerber(String fileNameBase, Graphics2D g2d) {
    GerberExporter.exportGerber(fileNameBase, currentProject, view, g2d, getCurrentVersionNumber().toString());    
  }

  @Override
  public String getCurrentFileName() {
    return projectFileManager.getCurrentFileName();
  }

  @Override
  public boolean isProjectModified() {
    return projectFileManager.isModified();
  }

  @SuppressWarnings("unchecked")
  private Set<String> getDisabledCategories() {
    List<String> list = (List<String>) configManager.readObject(
        IPlugInPort.DISABLED_CATEGORIES_KEY, new ArrayList<String>());
    if (list == null) {
      return new HashSet<String>();
    }
    return new HashSet<String>(list);
  }

  @SuppressWarnings("unchecked")
  @Override
  public Map<String, List<ComponentType>> getComponentTypes() {
    return ComponentProcessor.getInstance().getComponentTypes();
  }

  @Override
  public Map<String, List<ComponentType>> getVisibleComponentTypes() {
    Set<String> disabled = getDisabledCategories();
    Map<String, List<ComponentType>> all = getComponentTypes();
    Map<String, List<ComponentType>> visible = new HashMap<String, List<ComponentType>>();
    for (Map.Entry<String, List<ComponentType>> entry : all.entrySet()) {
      if (!disabled.contains(entry.getKey())) {
        visible.put(entry.getKey(), entry.getValue());
      }
    }
    return visible;
  }

  @Override
  public boolean isCategoryEnabled(String category) {
    return !getDisabledCategories().contains(category);
  }

  @Override
  public void setCategoryEnabled(String category, boolean enabled) {
    Set<String> disabled = getDisabledCategories();
    if (enabled) {
      disabled.remove(category);
    } else {
      disabled.add(category);
    }
    List<String> list = new ArrayList<String>(disabled);
    Collections.sort(list);
    configManager.writeValue(IPlugInPort.DISABLED_CATEGORIES_KEY, list);
  }

  @Override
  public void resetCategoryVisibility() {
    configManager.writeValue(IPlugInPort.DISABLED_CATEGORIES_KEY, new ArrayList<String>());
  }

  private boolean isComponentVisible(IDIYComponent<?> component) {
    return !ComponentLayers.isHidden(currentProject.getHiddenLayers(), component);
  }

  @Override
  public void draw(Graphics2D g2d, Set<DrawOption> drawOptions, final IComponentFilter filter, Double externalZoom,
      Double scaleFactor, Rectangle2D visibleRect) {
    if (currentProject == null) {
      return;
    }
    // Concatenate the specified filter with our own filter that removes hidden layers, passing on
    // any mirroring it asks for
    IMirroringFilter newFiler = new IMirroringFilter() {

      @Override
      public boolean testComponent(IDIYComponent<?> component) {
        return (filter == null || filter.testComponent(component)) && isComponentVisible(component);
      }

      @Override
      public AffineTransform getMirror(IDIYComponent<?> component) {
        return filter instanceof IMirroringFilter mirroringFilter
            ? mirroringFilter.getMirror(component) : null;
      }
    };
    // the project only, without selection, control points or the component being placed
    exportRenderer.drawProject(g2d, currentProject, drawOptions,
        viewState.getRenderSettings(), newFiler, null, EMPTY_SELECTION, getLockedComponents(),
        Collections.<IDIYComponent<?>>emptySet(), null, null, false,
        Collections.<IDIYComponent<?>>emptySet(), externalZoom, scaleFactor, visibleRect);
  }

  @Override
  public void drawCanvas(Graphics2D g2d, Set<DrawOption> drawOptions, Double scaleFactor,
      Rectangle2D visibleRect) {
    if (currentProject == null) {
      return;
    }
    Set<IDIYComponent<?>> groupedComponents = new HashSet<IDIYComponent<?>>();
    for (IDIYComponent<?> component : currentProject.getComponents()) {
      // Only try to draw control points of ungrouped components.
      if (findAllGroupedComponents(component).size() > 1) {
        groupedComponents.add(component);
      }
    }

    // Don't draw the component in the slot if both control points
    // match.
    List<IDIYComponent<?>> componentSlotToDraw;
    if (instantiationManager.getFirstControlPoint() != null && instantiationManager.getPotentialControlPoint() != null
        && instantiationManager.getFirstControlPoint().equals(instantiationManager.getPotentialControlPoint())) {
      componentSlotToDraw = null;
    } else {
      componentSlotToDraw = instantiationManager.getComponentSlot();
    }
    canvasRenderer.setSlotMirrorBoard(
        instantiationManager.getComponentTypeSlot() == null ? null : placementMirrorBoard);
    List<IDIYComponent<?>> failedComponents =
        canvasRenderer
            .drawProject(
                g2d,
                currentProject,
                drawOptions,
                viewState.getRenderSettings(),
                this::isComponentVisible,
                selectionRect,
                selectedComponents,
                getLockedComponents(),
                groupedComponents,
                Arrays.asList(instantiationManager.getFirstControlPoint(),
                    instantiationManager.getPotentialControlPoint()), componentSlotToDraw, dragInProgress,
                getMovingComponents(), null, scaleFactor,
                visibleRect);
    List<String> failedComponentNames = new ArrayList<String>();
    for (IDIYComponent<?> component : failedComponents) {
      failedComponentNames.add(component.getName());
    }
    Collections.sort(failedComponentNames);
    if (!failedComponentNames.isEmpty()) {
      messageDispatcher.dispatchMessage(EventType.STATUS_MESSAGE_CHANGED,
          "<html><font color='red'>Failed to draw components: " + Utils.toCommaString(failedComponentNames)
              + "</font></html>");
    } else {
      messageDispatcher.dispatchMessage(EventType.STATUS_MESSAGE_CHANGED, "");
    }
  }

  // the canvas records areas as it paints; without one, as in the regression runner, on the
  // command line or before the first paint, the project is drawn once only to record them
  private void recordMissingAreas() {
    if (currentProject == null) {
      return;
    }
    for (IDIYComponent<?> component : currentProject.getComponents()) {
      if (isComponentVisible(component) && !areaIndex.isRecorded(component)) {
        Graphics2D g2d = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics();
        try {
          canvasRenderer.drawProject(g2d, currentProject, EnumSet.noneOf(DrawOption.class),
              viewState.getRenderSettings(), this::isComponentVisible, null, EMPTY_SELECTION,
              Collections.<IDIYComponent<?>>emptySet(), Collections.<IDIYComponent<?>>emptySet(),
              null, null, false, Collections.<IDIYComponent<?>>emptySet(), null, null, null);
        } finally {
          g2d.dispose();
        }
        return;
      }
    }
  }


  /**
   * Finds all components whose areas include the specified {@link Point}. Point is <b>not</b>
   * scaled by the zoom factor. Components that belong to locked layers are ignored.
   * 
   * @return
   */
  public List<IDIYComponent<?>> findComponentsAtScaled(Point2D point, boolean includeLocked) {
    return findComponentsAtScaled(point, includeLocked, true);
  }

  // a drag reflects its points out of the underside mirror itself, so its hit tests must not look
  // through the mirror a second time
  private List<IDIYComponent<?>> findComponentsAtScaled(Point2D point, boolean includeLocked,
      boolean throughMirror) {
    List<IDIYComponent<?>> components = areaIndex.findComponentsAt(point, currentProject);
    removeUnselectable(components, includeLocked);
    if (throughMirror && components.isEmpty()) {
      components = areaIndex.findMirroredComponentsAt(point, currentProject);
      removeUnselectable(components, includeLocked);
    }
    return components;
  }

  private void removeUnselectable(List<IDIYComponent<?>> components, boolean includeLocked) {
    Iterator<IDIYComponent<?>> iterator = components.iterator();
    while (iterator.hasNext()) {
      IDIYComponent<?> component = iterator.next();
      if ((includeLocked ? isComponentLayerLocked(component) : isComponentLocked(component)) || !isComponentVisible(component)) {
        iterator.remove();
      }
    }
  }

  @Override
  public List<IDIYComponent<?>> findComponentsAt(Point2D point, boolean includeLocked) {
    Point2D scaledPoint = scalePoint(point);
    List<IDIYComponent<?>> components = findComponentsAtScaled(scaledPoint, includeLocked);
    return components;
  }

  @Override
  public void mouseClicked(Point point, int button, boolean ctrlDown, boolean shiftDown, boolean altDown, int clickCount) {
    LOG.debug(String.format("mouseClicked(%s, %s, %s, %s, %s)", point, button, ctrlDown, shiftDown, altDown));

    // record a test step if needed
    if (test != null) {
      Map<String, Object> params = new HashMap<String, Object>();
      params.put("point", point);
      params.put("button", button);
      params.put("ctrlDown", ctrlDown);
      params.put("shiftDown", shiftDown);
      params.put("altDown", altDown);
      params.put("clickCount", clickCount);
      test.addStep(DIYTest.MOUSE_CLICKED, params);
    }    
      
    Point2D scaledPoint = scalePoint(point);
    // Only primary-button multi-clicks open the editor. On some platforms (e.g. macOS)
    // getClickCount() can be >= 2 for a secondary click that follows a primary click
    // within the multi-click interval, which must not be treated as double-click.
    if (clickCount >= 2 && button == IPlugInPort.BUTTON1) {
      editSelection();
    } else {
      if (instantiationManager.getComponentTypeSlot() != null) {
        // Try to rotate the component on right click while creating.
        if (button != IPlugInPort.BUTTON1) {
          if (instantiationManager.getComponentTypeSlot().getInstanceClass() == null) {
            // clipboard contents and building blocks have no single type to read the angle from
            rotateComponentSlot(1);
          } else {
            instantiationManager.tryToRotateComponentSlot();
            messageDispatcher.dispatchMessage(EventType.REPAINT);
          }
          return;
        }
        updatePlacementMirror(scaledPoint);
        scaledPoint = UndersideMirror.reflect(placementMirrorBoard, scaledPoint);
        // Keep the reference to component type for later.
        ComponentType componentTypeSlot = instantiationManager.getComponentTypeSlot();
        Template template = instantiationManager.getTemplate();
        String[] model = instantiationManager.getModel();
        Project oldProject = currentProject.clone();
        switch (componentTypeSlot.getCreationMethod()) {
          case SINGLE_CLICK:
            try {
              if (isSnapToGrid()) {
                CalcUtils.snapPointToGrid(scaledPoint, currentProject.getGridSpacing());
              }
              List<IDIYComponent<?>> componentSlot = instantiationManager.getComponentSlot();
              List<IDIYComponent<?>> newSelection = new ArrayList<IDIYComponent<?>>(componentSlot);
              if (placementMirrorBoard != null) {
                MirrorPlacement.placeOnBottom(componentSlot);
              }
              addComponents(componentSlot);
              // group components if there's more than one, e.g. building blocks, but not clipboard
              // contents
              if (componentSlot.size() > 1 && !componentTypeSlot.getName().toLowerCase().contains("clipboard")) {
                ComponentGroup group = ComponentGroup.from(componentSlot, componentTypeSlot.getName());
                // Only add group if it has valid component IDs
                if (group.getComponentIds() != null && !group.getComponentIds().isEmpty()) {
                  this.currentProject.getGroupsEx().add(group);
                }
              }
              
              notifyProjectModifiedIfNeeded(oldProject, "Add " + componentTypeSlot.getName(), true, true);

              updateSelection(newSelection);
            } catch (Exception e) {
              LOG.error("Error instatiating component of type: " + componentTypeSlot.getInstanceClass().getName(), e);
            }

            if (componentTypeSlot.isAutoEdit()
                && configManager.readBoolean(IPlugInPort.AUTO_EDIT_KEY, false)) {
              editSelection();
            }
            if (configManager.readBoolean(IPlugInPort.CONTINUOUS_CREATION_KEY, false)) {
              setNewComponentTypeSlot(componentTypeSlot, template, model, false);
            } else {
              setNewComponentTypeSlot(null, null, null, false);
            }
            break;
          case POINT_BY_POINT:
            // First click is just to set the controlPointSlot and
            // componentSlot.
            if (isSnapToGrid()) {
              CalcUtils.snapPointToGrid(scaledPoint, currentProject.getGridSpacing());
            }
            if (instantiationManager.getComponentSlot() == null) {
              try {
                instantiationManager.instatiatePointByPoint(scaledPoint, currentProject);
                if (placementMirrorBoard != null) {
                  MirrorPlacement.placeOnBottom(instantiationManager.getComponentSlot());
                }
              } catch (Exception e) {
                view.showMessage(ERROR_CREATE, ERROR, IView.ERROR_MESSAGE);
                LOG.error("Could not create component", e);
              }
              
              notifyProjectModifiedIfNeeded(oldProject, "Add " + componentTypeSlot.getName(), true, true);
              
              messageDispatcher.dispatchMessage(EventType.SLOT_CHANGED, componentTypeSlot,
                  instantiationManager.getFirstControlPoint());
            } else {
              // On the second click, add the component to the
              // project.
              addPendingComponentsToProject(
                  constrainToAxis(instantiationManager.getFirstControlPoint(), scaledPoint, shiftDown),
                  componentTypeSlot, template, model, oldProject);
            }
            break;
          default:
            LOG.error("Unknown creation method: " + componentTypeSlot.getCreationMethod());
        }
      } else if (operationMode == OperationMode.HIGHLIGHT_CONNECTED_AREAS || altDown) {
        continuityModel.findContinuityAreaAtPoint(currentProject, scaledPoint);
        messageDispatcher.dispatchMessage(EventType.REPAINT);
      } else {
        List<IDIYComponent<?>> newSelection = new ArrayList<IDIYComponent<?>>(selectedComponents);
        List<IDIYComponent<?>> components = findComponentsAtScaled(scaledPoint, false);
        // If there's nothing under mouse cursor deselect all.
        if (components.isEmpty()) {
          if (!ctrlDown) {
            newSelection.clear();
          }
        } else {
          IDIYComponent<?> topComponent = components.get(0);
          // If ctrl is pressed just toggle the component under mouse
          // cursor.
          if (ctrlDown) {
            if (newSelection.contains(topComponent)) {
              newSelection.removeAll(findAllGroupedComponents(topComponent));
            } else {
              newSelection.addAll(findGroupStartingWith(topComponent));
            }
          } else {
            // Otherwise just select that one component.
            if (button == BUTTON1 || (button == BUTTON3 && newSelection.size() == 1)
                || !newSelection.contains(topComponent)) {
              newSelection.clear();
            }

            newSelection.addAll(findGroupStartingWith(topComponent));
          }
        }
        continuityModel.clear();
        updateSelection(newSelection);
        // messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED,
        // selectedComponents);
        // messageDispatcher.dispatchMessage(EventType.SELECTION_SIZE_CHANGED,
        // calculateSelectionDimension());
        messageDispatcher.dispatchMessage(EventType.REPAINT);
      }
    }
  }

  private void notifyProjectModifiedIfNeeded(Project oldProject, String action, boolean clearContinuityArea, boolean repaint) {
    groupAndLockIndex.invalidate();
    // Notify the listeners.
    if (oldProject == null || !currentProject.equals(oldProject)) {
      invalidateChangedComponents(oldProject);
      messageDispatcher.dispatchMessage(EventType.PROJECT_MODIFIED, oldProject, currentProject, action);
      if (clearContinuityArea) {
        continuityModel.clear();
      }
      projectFileManager.notifyFileChange();
      if (repaint) {
        messageDispatcher.dispatchMessage(EventType.REPAINT);
      }
    }
  }

  /**
   * Discards what was derived from the last drawing of the component, its areas and its cached
   * image, so that the next repaint draws it afresh.
   * 
   * @param component
   */
  private void componentChanged(IDIYComponent<?> component) {
    areaIndex.invalidateComponent(component);
    DrawingCache.Instance.invalidate(component);
  }

  /**
   * Calls {@link #componentChanged(IDIYComponent)} for every component that differs from its
   * counterpart in the specified snapshot, matched by id. The drawing cache relies on this rather
   * than comparing each component on every repaint, so every edit must end up here.
   * 
   * @param oldProject snapshot taken before the edit, or null when there is none
   */
  private void invalidateChangedComponents(Project oldProject) {
    if (oldProject == null) {
      DrawingCache.Instance.clear();
      return;
    }
    Map<UUID, IDIYComponent<?>> oldComponents = new HashMap<UUID, IDIYComponent<?>>();
    for (IDIYComponent<?> component : oldProject.getComponents()) {
      oldComponents.put(component.getId(), component);
    }
    for (IDIYComponent<?> component : currentProject.getComponents()) {
      IDIYComponent<?> oldComponent = oldComponents.get(component.getId());
      if (oldComponent == null || !oldComponent.equalsTo(component)) {
        componentChanged(component);
      }
    }
  }

  private void addPendingComponentsToProject(Point2D scaledPoint, ComponentType componentTypeSlot, Template template, String[] model,
      Project oldProject) {
    List<IDIYComponent<?>> componentSlot = instantiationManager.getComponentSlot();
    if (scaledPoint == null) {
      return;
    }
    // A slot with no first control point was instantiated up front and already carries its default
    // shape, so it legitimately lands with the first control point under the cursor. Only reject a
    // degenerate component when the user is placing it point by point.
    boolean instantiatedUpFront = instantiationManager.getFirstControlPoint() == null;
    if (!instantiatedUpFront && scaledPoint.equals(componentSlot.get(0).getControlPoint(0))) {
      return;
    }
    List<IDIYComponent<?>> newSelection = new ArrayList<IDIYComponent<?>>();
    for (IDIYComponent<?> component : componentSlot) {
      addComponent(component, true);
      // Select the new component if it's not locked and invisible.
      if (!isComponentLocked(component) && isComponentVisible(component)) {
        newSelection.add(component);
      }
    }

    notifyProjectModifiedIfNeeded(oldProject, "Add " + componentTypeSlot.getName(), true, true);
    
    updateSelection(newSelection);
    messageDispatcher.dispatchMessage(EventType.REPAINT);

    if (componentTypeSlot.isAutoEdit()
        && configManager.readBoolean(IPlugInPort.AUTO_EDIT_KEY, false)) {
      editSelection();
    }
    if (configManager.readBoolean(IPlugInPort.CONTINUOUS_CREATION_KEY, false)) {
      setNewComponentTypeSlot(componentTypeSlot, template, model, instantiatedUpFront);
    } else {
      setNewComponentTypeSlot(null, null, null, false);
    }
  }

  @Override
  public boolean keyPressed(int key, boolean ctrlDown, boolean shiftDown, boolean altDown) {
    if (key != VK_DOWN && key != VK_LEFT && key != VK_UP && key != VK_RIGHT && key != IKeyProcessor.VK_H
        && key != IKeyProcessor.VK_V) {
      return false;
    }
    LOG.debug(String.format("keyPressed(%s, %s, %s, %s)", key, ctrlDown, shiftDown, altDown));
    // pasting leaves the original components selected, so the slot goes before the selection
    if (altDown && (key == VK_LEFT || key == VK_RIGHT)
        && instantiationManager.getComponentSlot() != null) {
      rotateComponentSlot(key == VK_RIGHT ? 1 : -1);
      return true;
    }
    Map<IDIYComponent<?>, Set<Integer>> controlPointMap = new HashMap<IDIYComponent<?>, Set<Integer>>();
    // If there aren't any control points, try to add all the selected
    // components with all their control points. That will allow the
    // user to drag the whole components.
    for (IDIYComponent<?> c : selectedComponents) {
      Set<Integer> pointIndices = new HashSet<Integer>();
      if (c.getControlPointCount() > 0) {
        for (int i = 0; i < c.getControlPointCount(); i++) {
          pointIndices.add(i);
        }
        controlPointMap.put(c, pointIndices);
      }
    }
    if (controlPointMap.isEmpty()) {
      return false;
    }

    String snapTo = configManager.readString(IPlugInPort.SNAP_TO_KEY, IPlugInPort.SNAP_TO_DEFAULT);
    if (shiftDown) {
        snapTo = IPlugInPort.SNAP_TO_NONE;
    }
    boolean snapToGrid = snapTo.equalsIgnoreCase(IPlugInPort.SNAP_TO_GRID);
    boolean snapToObjects = snapTo.equalsIgnoreCase(IPlugInPort.SNAP_TO_COMPONENTS);

    boolean sticky = configManager.readBoolean(IPlugInPort.STICKY_POINTS_KEY, true);
    if (ctrlDown) {
      sticky = !sticky;
    }

    if (altDown) {
      Project oldProject = null;
      if (key == IKeyProcessor.VK_RIGHT) {
        oldProject = currentProject.clone();
        rotateComponents(this.selectedComponents, 1,
            getCenterOf(this.selectedComponents, snapToGrid), sticky);
      } else if (key == IKeyProcessor.VK_LEFT) {
        oldProject = currentProject.clone();
        rotateComponents(this.selectedComponents, -1,
            getCenterOf(this.selectedComponents, snapToGrid), sticky);
      } else if (key == IKeyProcessor.VK_H) {
        oldProject = currentProject.clone();
        mirrorComponents(this.selectedComponents, IComponentTransformer.HORIZONTAL, snapToGrid,
            sticky);
      } else if (key == IKeyProcessor.VK_V) {
        oldProject = currentProject.clone();
        mirrorComponents(this.selectedComponents, IComponentTransformer.VERTICAL, snapToGrid,
            sticky);
      } else
        return false;
      
      notifyProjectModifiedIfNeeded(oldProject, "Rotate Selection", true, true);
     
      return true;
    }

    // Expand control points to include all stuck components.
    if (sticky) {
      includeStuckComponents(controlPointMap);
    }

    int d;
    if (snapToGrid) {
      d = (int) currentProject.getGridSpacing().convertToPixels();
    } else {
      d = 1;
    }
    int dx = 0;
    int dy = 0;
    switch (key) {
      case IKeyProcessor.VK_DOWN:
        dy = d;
        break;
      case IKeyProcessor.VK_LEFT:
        dx = -d;
        break;
      case IKeyProcessor.VK_UP:
        dy = -d;
        break;
      case IKeyProcessor.VK_RIGHT:
        dx = d;
        break;
      default:
        return false;
    }

    Project oldProject = currentProject.clone();
    moveComponents(controlPointMap, dx, dy, snapToGrid, snapToObjects);
    notifyProjectModifiedIfNeeded(oldProject, "Move Selection", true, true);
    return true;
  }

  @Override
  public void editSelection() {
    List<PropertyWrapper> properties = getMutualSelectionProperties();
    if (properties != null && !properties.isEmpty()) {
      Set<PropertyWrapper> defaultedProperties = new HashSet<PropertyWrapper>();
      boolean edited = view.editProperties(properties, defaultedProperties, LangUtil.translate("Edit Selection"));
      if (edited) {
        try {
          applyPropertiesToSelection(properties);
        } catch (Exception e1) {
          view.showMessage(ERROR_EDIT, ERROR,
              JOptionPane.ERROR_MESSAGE);
          LOG.error("Error applying properties", e1);
        }
        // Save default values.
        for (PropertyWrapper property : defaultedProperties) {
          if (property.getValue() != null) {
            setSelectionDefaultPropertyValue(property.getName(), property.getValue());
          }
        }
      }
    }
  }

  /**
   * Finds the control points of the selected, ungrouped components that can be dragged from the
   * specified point, one per component. When the point was reflected out of the underside mirror of
   * a board, only the components that mirror shows are considered.
   */
  private Map<IDIYComponent<?>, Set<Integer>> findControlPointsAt(Point2D point,
      IBoard mirrorBoard) {
    Map<IDIYComponent<?>, Set<Integer>> components = new HashMap<IDIYComponent<?>, Set<Integer>>();
    // Go backwards so we take the highest z-order components first.
    for (int i = currentProject.getComponents().size() - 1; i >= 0; i--) {
      IDIYComponent<?> component = currentProject.getComponents().get(i);
      if (mirrorBoard != null && selectedComponents.contains(component)
          && !UndersideMirror.isEditableThrough(mirrorBoard, component)) {
        continue;
      }
      for (int pointIndex = 0; pointIndex < component.getControlPointCount(); pointIndex++) {
        Point2D controlPoint = component.getControlPoint(pointIndex);
        // Only consider selected components that are not grouped.
        if (selectedComponents.contains(component) && component.canPointMoveFreely(pointIndex)
            && findAllGroupedComponents(component).size() == 1) {
          try {
            if (point.distance(controlPoint) < ProjectRenderer.CONTROL_POINT_SIZE &&
                component.getControlPointVisibilityPolicy(pointIndex) != VisibilityPolicy.NEVER) {
              Set<Integer> indices = new HashSet<Integer>();
              indices.add(pointIndex);
              components.put(component, indices);
              break;
            }
          } catch (Exception e) {
            LOG.warn("Error reading control point for component of type: "
                + component.getClass().getName());
          }
        }
      }
    }
    return components;
  }

  /**
   * Lists the names of the sticky nodes under the specified point, for the hover tooltip. With a
   * mirror board, the point is already reflected and only the parts shown in that board's
   * Underside Display are considered.
   */
  private List<String> findNodeNamesAt(Point2D point, IBoard mirrorBoard) {
    List<String> nodeInfos = new ArrayList<String>();
    for (int i = currentProject.getComponents().size() - 1; i >= 0; i--) {
      IDIYComponent<?> component = currentProject.getComponents().get(i);
      if (mirrorBoard != null && !UndersideMirror.isMirrored(mirrorBoard, component)) {
        continue;
      }
      for (int pointIndex = 0; pointIndex < component.getControlPointCount(); pointIndex++) {
        try {
          if (component.isControlPointSticky(pointIndex)) {
            Point2D controlPoint = component.getControlPoint(pointIndex);
            if (controlPoint != null
                && point.distance(controlPoint) < ProjectRenderer.CONTROL_POINT_SIZE) {
              String nodeName = component.getControlPointNodeName(pointIndex);
              if (nodeName != null && !nodeName.trim().isEmpty()) {
                String info = "<b>" + component.getName() + "</b>: " + nodeName;
                if (!nodeInfos.contains(info)) {
                  nodeInfos.add(info);
                }
              }
            }
          }
        } catch (Exception e) {
          LOG.warn("Error reading control point for component of type: "
              + component.getClass().getName());
        }
      }
    }
    return nodeInfos;
  }

  @Override
  public void mouseMoved(Point point, boolean ctrlDown, boolean shiftDown, boolean altDown) {
    if (point == null)
      return;
    
    // record a test step if needed
    if (test != null) {
      Map<String, Object> params = new HashMap<String, Object>();
      params.put("point", point);
      params.put("ctrlDown", ctrlDown);
      params.put("shiftDown", shiftDown);
      params.put("altDown", altDown);
      test.addStep(DIYTest.MOUSE_MOVED, params);
    }      

    if (shiftDown) {
      dragAction = IPlugInPort.DND_TOGGLE_SNAP;
    } else {
      dragAction = 0;
    }

    Map<IDIYComponent<?>, Set<Integer>> components = new HashMap<IDIYComponent<?>, Set<Integer>>();
    this.previousScaledPoint = scalePoint(point);
    if (instantiationManager.getComponentTypeSlot() != null) {
      IBoard oldPlacementMirrorBoard = placementMirrorBoard;
      updatePlacementMirror(previousScaledPoint);
      // reflected before snapping, so that a component placed through a mirror lands on the grid
      Point2D placementPoint = UndersideMirror.reflect(placementMirrorBoard, previousScaledPoint);
      if (isSnapToGrid()) {
        CalcUtils.snapPointToGrid(placementPoint, currentProject.getGridSpacing());
      } else if (isSnapToObjects()) {
        CalcUtils.snapPointToObjects(placementPoint, currentProject.getGridSpacing(), null,
            currentProject.getComponents());
      }
      // What the cursor does is decided by how the slot was armed rather than by the creation
      // method: a slot instantiated up front carries a whole component that follows the cursor,
      // while a point-by-point slot only stretches once the first point has been clicked.
      boolean refresh;
      if (instantiationManager.getComponentSlot() != null
          && instantiationManager.getFirstControlPoint() == null) {
        refresh =
            instantiationManager.updateSingleClick(placementPoint, isSnapToGrid(),
                currentProject.getGridSpacing());
      } else {
        refresh = instantiationManager.updatePointByPoint(
            constrainToAxis(instantiationManager.getFirstControlPoint(), placementPoint,
                shiftDown));
      }
      if (refresh || placementMirrorBoard != oldPlacementMirrorBoard) {
        messageDispatcher.dispatchMessage(EventType.REPAINT);
      }
    } else {
      components = findControlPointsAt(previousScaledPoint, null);
      hoverMirrorBoard = null;
      for (IBoard board :
          UndersideMirror.findBoardsMirroredAt(currentProject, previousScaledPoint)) {
        if (!components.isEmpty()) {
          break;
        }
        components =
            findControlPointsAt(UndersideMirror.reflect(board, previousScaledPoint), board);
        if (!components.isEmpty()) {
          hoverMirrorBoard = board;
        }
      }
    }

    Point2D inPoint =
        new Point2D.Double(1.0d * previousScaledPoint.getX() / Constants.PIXELS_PER_INCH, 1.0d * previousScaledPoint.getY()
            / Constants.PIXELS_PER_INCH);
    Point2D mmPoint =
        new Point2D.Double(inPoint.getX() * SizeUnit.in.getFactor() / SizeUnit.cm.getFactor() * 10d, inPoint.getY()
            * SizeUnit.in.getFactor() / SizeUnit.cm.getFactor() * 10d);

    messageDispatcher.dispatchMessage(EventType.MOUSE_MOVED, previousScaledPoint, inPoint, mmPoint);

    if (!components.equals(controlPointMap)) {
      controlPointMap = components;
      messageDispatcher.dispatchMessage(EventType.AVAILABLE_CTRL_POINTS_CHANGED,
          new HashMap<IDIYComponent<?>, Set<Integer>>(components));
    }

    // Node name hover detection for sticky points
    String nodeHoverText = null;
    if (!dragInProgress && instantiationManager.getComponentTypeSlot() == null) {
      List<String> nodeInfos = findNodeNamesAt(previousScaledPoint, null);
      for (IBoard board :
          UndersideMirror.findBoardsMirroredAt(currentProject, previousScaledPoint)) {
        if (!nodeInfos.isEmpty()) {
          break;
        }
        nodeInfos =
            findNodeNamesAt(UndersideMirror.reflect(board, previousScaledPoint), board);
      }
      if (!nodeInfos.isEmpty()) {
        nodeHoverText = String.join("; ", nodeInfos);
      }
    }

    if (!Objects.equals(nodeHoverText, lastHoveredNodeText)) {
      lastHoveredNodeText = nodeHoverText;
      if (nodeHoverText != null && configManager.readBoolean(IPlugInPort.SHOW_NODE_NAME_TOOLTIPS_KEY, true)) {
        messageDispatcher.dispatchMessage(EventType.NODE_NAME_HOVER_TOOLTIP, nodeHoverText, point);
      } else {
        messageDispatcher.dispatchMessage(EventType.NODE_NAME_HOVER_TOOLTIP, null, null);
      }
    }
  }

  @Override
  public Collection<IDIYComponent<?>> getSelectedComponents() {
    List<IDIYComponent<?>> selection = new ArrayList<IDIYComponent<?>>(selectedComponents);
    Collections.sort(selection, ComparatorFactory.getInstance().getComponentProjectZOrderComparator(currentProject));
    return selection;
  }

  @SuppressWarnings("unchecked")
  @Override
  public void selectAll(int layer) {
    LOG.info("selectAll()");
    List<IDIYComponent<?>> newSelection = new ArrayList<IDIYComponent<?>>(currentProject.getComponents());
    newSelection.removeAll(getLockedComponents());
    if (layer > 0) {
      Iterator<IDIYComponent<?>> i = newSelection.iterator();
      while (i.hasNext()) {
        IDIYComponent<?> c = i.next();
        if (!ComponentLayers.isOnLayer(c, layer)) {
          i.remove();
        }
      }
    }
    updateSelection(newSelection);
    // messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED,
    // selectedComponents);
    // messageDispatcher.dispatchMessage(EventType.SELECTION_SIZE_CHANGED,
    // calculateSelectionDimension());
    messageDispatcher.dispatchMessage(EventType.REPAINT);
  }

  public Rectangle2D getSelectionBounds(boolean applyZoom) {
    return getComponentBounds(selectedComponents, applyZoom);
  }

  @Override
  public Rectangle2D getProjectBounds(boolean applyZoom) {
    return getComponentBounds(currentProject.getComponents(), applyZoom);
  }

  private Rectangle2D getComponentBounds(Collection<IDIYComponent<?>> components, boolean applyZoom) {
    if (components == null || components.isEmpty())
      return null;

    int minX = Integer.MAX_VALUE;
    int maxX = Integer.MIN_VALUE;
    int minY = Integer.MAX_VALUE;
    int maxY = Integer.MIN_VALUE;

    for (IDIYComponent<?> c : components) {

      ComponentArea compArea = areaIndex.getComponentArea(c);
      if (compArea == null) {
        LOG.debug("Area is null for " + c.getName() + " of type " + c.getClass().getName());
        return null;
      }

      Rectangle rect = compArea.getOutlineBounds().getBounds();
      if (rect.x < minX)
        minX = rect.x;
      if (rect.x + rect.width > maxX)
        maxX = rect.x + rect.width;
      if (rect.y < minY)
        minY = rect.y;
      if (rect.y + rect.height > maxY)
        maxY = rect.y + rect.height;
    }

    if (configManager.readBoolean(EXTRA_SPACE_KEY, true)) {
      double extraSpace = CanvasGeometry.getExtraSpace(currentProject);
      minX += extraSpace;
      maxX += extraSpace;
      minY += extraSpace;
      maxY += extraSpace;
    }

    if (viewState.getZoomLevel() != 1 && applyZoom) {
      minX *= viewState.getZoomLevel();
      maxX *= viewState.getZoomLevel();
      minY *= viewState.getZoomLevel();
      maxY *= viewState.getZoomLevel();
    }
    return new Rectangle2D.Double(minX, minY, maxX - minX, maxY - minY);
  }

  @Override
  public void nudgeSelection(Size xOffset, Size yOffset, boolean includeStuckComponents) {
    if (selectedComponents == null || selectedComponents.isEmpty())
      return;

    LOG.debug(String.format("nudgeSelection(%s, %s, %s)", xOffset, yOffset, includeStuckComponents));
    Map<IDIYComponent<?>, Set<Integer>> controlPointMap = new HashMap<IDIYComponent<?>, Set<Integer>>();
    // If there aren't any control points, try to add all the selected
    // components with all their control points. That will allow the
    // user to drag the whole components.
    for (IDIYComponent<?> c : selectedComponents) {
      Set<Integer> pointIndices = new HashSet<Integer>();
      if (c.getControlPointCount() > 0) {
        for (int i = 0; i < c.getControlPointCount(); i++) {
          pointIndices.add(i);
        }
        controlPointMap.put(c, pointIndices);
      }
    }
    if (controlPointMap.isEmpty()) {
      return;
    }

    if (includeStuckComponents) {
      includeStuckComponents(controlPointMap);
    }

    int dx = (int) xOffset.convertToPixels();
    int dy = (int) yOffset.convertToPixels();

    Project oldProject = currentProject.clone();
    moveComponents(controlPointMap, dx, dy, false, false);
    notifyProjectModifiedIfNeeded(oldProject, "Move Selection", true, true);
  }

  @Override
  public void alignSelection(AlignmentMode mode) {
    LOG.debug(String.format("alignSelection(%s)", mode));
    moveSelectionUnits(mode.toString(),
        unitBounds -> alignmentManager.align(unitBounds, mode, getAlignmentGridStep()));
  }

  @Override
  public void distributeSelection(DistributionMode mode) {
    LOG.debug(String.format("distributeSelection(%s)", mode));
    moveSelectionUnits(mode.toString(),
        unitBounds -> alignmentManager.distribute(unitBounds, mode, getAlignmentGridStep()));
  }

  @Override
  public int getSelectionUnitCount() {
    return findSelectionUnits().size();
  }

  private void moveSelectionUnits(String action,
      Function<List<Rectangle2D>, List<Point2D>> deltaCalculator) {
    // every outline has to be read before the first move, which clears the whole area map
    List<Set<IDIYComponent<?>>> units = new ArrayList<Set<IDIYComponent<?>>>();
    List<Rectangle2D> unitBounds = new ArrayList<Rectangle2D>();
    Set<IDIYComponent<?>> unitComponents = new HashSet<IDIYComponent<?>>();
    for (Set<IDIYComponent<?>> unit : findSelectionUnits()) {
      Rectangle2D bounds = getUnitBounds(unit);
      if (bounds != null) {
        units.add(unit);
        unitBounds.add(bounds);
        unitComponents.addAll(unit);
      }
    }
    List<Point2D> deltas = deltaCalculator.apply(unitBounds);

    boolean sticky = configManager.readBoolean(IPlugInPort.STICKY_POINTS_KEY, true);
    Project oldProject = currentProject.clone();
    for (int i = 0; i < units.size(); i++) {
      int dx = (int) Math.round(deltas.get(i).getX());
      int dy = (int) Math.round(deltas.get(i).getY());
      if (dx == 0 && dy == 0) {
        continue;
      }
      Map<IDIYComponent<?>, Set<Integer>> controlPointMap =
          new HashMap<IDIYComponent<?>, Set<Integer>>();
      for (IDIYComponent<?> c : units.get(i)) {
        if (c.getControlPointCount() > 0) {
          Set<Integer> pointIndices = new HashSet<Integer>();
          for (int j = 0; j < c.getControlPointCount(); j++) {
            pointIndices.add(j);
          }
          controlPointMap.put(c, pointIndices);
        }
      }
      if (controlPointMap.isEmpty()) {
        continue;
      }
      if (sticky) {
        // a component that is a unit of its own must not also be dragged along by another unit,
        // otherwise it would move twice
        Set<IDIYComponent<?>> otherUnitComponents =
            new HashSet<IDIYComponent<?>>(unitComponents);
        otherUnitComponents.removeAll(units.get(i));
        includeStuckComponents(controlPointMap, otherUnitComponents);
      }
      moveComponents(controlPointMap, dx, dy, false, false);
    }
    notifyProjectModifiedIfNeeded(oldProject, action, true, true);
  }

  private List<Set<IDIYComponent<?>>> findSelectionUnits() {
    List<Set<IDIYComponent<?>>> units = new ArrayList<Set<IDIYComponent<?>>>();
    if (selectedComponents == null || selectedComponents.isEmpty()) {
      return units;
    }
    Set<IDIYComponent<?>> assigned = new HashSet<IDIYComponent<?>>();
    // components that are still being placed are selected before they become a part of the project
    Set<IDIYComponent<?>> projectComponents =
        new HashSet<IDIYComponent<?>>(currentProject.getComponents());
    for (IDIYComponent<?> c : selectedComponents) {
      if (projectComponents.contains(c) && !assigned.contains(c)) {
        Set<IDIYComponent<?>> unit = new HashSet<IDIYComponent<?>>(findAllGroupedComponents(c));
        unit.retainAll(selectedComponents);
        assigned.addAll(unit);
        units.add(unit);
      }
    }
    return units;
  }

  private Rectangle2D getUnitBounds(Set<IDIYComponent<?>> unit) {
    Rectangle2D bounds = null;
    for (IDIYComponent<?> c : unit) {
      ComponentArea area = areaIndex.getComponentArea(c);
      if (area == null) {
        return null;
      }
      if (bounds == null) {
        bounds = area.getOutlineBounds();
      } else {
        bounds.add(area.getOutlineBounds());
      }
    }
    return bounds;
  }

  private Double getAlignmentGridStep() {
    String snapTo = configManager.readString(IPlugInPort.SNAP_TO_KEY, IPlugInPort.SNAP_TO_DEFAULT);
    if (snapTo.equalsIgnoreCase(IPlugInPort.SNAP_TO_GRID)) {
      return currentProject.getGridSpacing().convertToPixels();
    }
    return null;
  }
  
  @SuppressWarnings("unchecked")
  @Override
  public void selectMatching(String criteria) {
    Set<IDIYComponent<?>> matching = new LinkedHashSet<IDIYComponent<?>>();
    String regex = ".*" + criteria.toLowerCase() + ".*";
    for (IDIYComponent<?> c : currentProject.getComponents()) {
      ComponentType type = ComponentProcessor.getInstance().extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) c.getClass());
      if ((c.getName() != null && c.getName().toLowerCase().matches(regex)) ||
          (c.getValueForDisplay() != null && c.getValueForDisplay().toLowerCase().matches(regex)) ||
          (type != null && ComponentProcessor.getDisplayTypeName(c, type).toLowerCase().matches(regex)))
        matching.add(c);
    }
    updateSelection(matching);    
    messageDispatcher.dispatchMessage(EventType.REPAINT, true);
    if (!matching.isEmpty()) {
      messageDispatcher.dispatchMessage(EventType.SCROLL_TO, getSelectionBounds(true));
    }
  }

  @Override
  public VersionNumber getCurrentVersionNumber() {
    return getCurrentVersion();
  }

  public static VersionNumber getCurrentVersion() {
    if (CURRENT_VERSION == null) {
      CURRENT_VERSION = ReleaseHistory.getCurrentVersion();
      LOG.info("Current DIYLC version: " + CURRENT_VERSION);
    }
    return CURRENT_VERSION;
  }

  @Override
  public List<Version> getRecentUpdates() {
    return ReleaseHistory.getRecentVersions();
  }

  @Override
  public void dragStarted(Point point, int dragAction, boolean forceSelectionRect, boolean shiftDown) {
    LOG.debug(String.format("dragStarted(%s, %s, %s)", point, dragAction, shiftDown));

    // record a test step if needed
    if (test != null) {
      Map<String, Object> params = new HashMap<String, Object>();
      params.put("point", point);
      params.put("dragAction", dragAction);
      params.put("forceSelectionRect", forceSelectionRect);
      params.put("shiftDown", shiftDown);
      test.addStep(DIYTest.DRAG_START, params);
    }    
    
    if (instantiationManager.getComponentTypeSlot() != null) {
      LOG.debug("Cannot start drag because a new component is being created.");
      mouseClicked(point, IPlugInPort.BUTTON1, dragAction == DnDConstants.ACTION_COPY,
          dragAction == DnDConstants.ACTION_LINK, dragAction == DnDConstants.ACTION_MOVE, 1);
      return;
    }
    if (operationMode == OperationMode.HIGHLIGHT_CONNECTED_AREAS) {
      LOG.debug("Cannot start drag in highlight continuity mode.");
      return;
    }
    this.dragInProgress = true;
    this.lastHoveredNodeText = null;
    this.messageDispatcher.dispatchMessage(EventType.NODE_NAME_HOVER_TOOLTIP, null, null);
    this.dragAction = dragAction;
    this.preDragProject = currentProject.clone();
    Point2D scaledPoint = scalePoint(point);
    List<IDIYComponent<?>> components =
        forceSelectionRect ? null : findComponentsAtScaled(scaledPoint, false, false);
    if (controlPointMap != null && !controlPointMap.isEmpty()) {
      this.dragMirrorBoard = hoverMirrorBoard;
    } else if (components == null || !components.isEmpty()) {
      this.dragMirrorBoard = null;
    } else {
      // the parts a click there would select, not whatever covers the reflected point
      this.dragMirrorBoard = findMirrorBoardWithComponentAt(scaledPoint);
      if (dragMirrorBoard != null) {
        components =
            areaIndex.findMirroredComponentsAt(scaledPoint, currentProject, dragMirrorBoard);
        removeUnselectable(components, false);
      }
    }
    scaledPoint = UndersideMirror.reflect(dragMirrorBoard, scaledPoint);
    this.previousDragPoint = scaledPoint;
    this.dragStartPoint = new Point2D.Double(scaledPoint.getX(), scaledPoint.getY());
    this.dragShiftDown = shiftDown && dragAction != IPlugInPort.DND_TOGGLE_SNAP;
    this.lockedAxis = null;
    this.draggingControlPoint = controlPointMap != null && !controlPointMap.isEmpty();
    if (draggingControlPoint) {
      // If we're dragging control points reset selection.
      updateSelection(new ArrayList<IDIYComponent<?>>(this.controlPointMap.keySet()));
      // messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED,
      // selectedComponents);
      // messageDispatcher.dispatchMessage(EventType.SELECTION_SIZE_CHANGED,
      // calculateSelectionDimension());
      messageDispatcher.dispatchMessage(EventType.REPAINT);
    } else if (components == null || components.isEmpty()) {
      // If there are no components are under the cursor, reset selection.
      updateSelection(EMPTY_SELECTION);
      // messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED,
      // selectedComponents);
      // messageDispatcher.dispatchMessage(EventType.SELECTION_SIZE_CHANGED,
      // calculateSelectionDimension());
      messageDispatcher.dispatchMessage(EventType.REPAINT);
    } else {
      // Take the last component, i.e. the top order component.
      IDIYComponent<?> component = components.get(0);
      // If the component under the cursor is not already selected, make
      // it into the only selected component.
      if (!selectedComponents.contains(component)) {
        updateSelection(findGroupStartingWith(component));
        // messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED,
        // selectedComponents);
        // messageDispatcher.dispatchMessage(EventType.SELECTION_SIZE_CHANGED,
        // calculateSelectionDimension());
        messageDispatcher.dispatchMessage(EventType.REPAINT);
      }
      // If there aren't any control points, try to add all the selected
      // components with all their control points. That will allow the
      // user to drag the whole components.
      for (IDIYComponent<?> c : selectedComponents) {
        Set<Integer> pointIndices = new HashSet<Integer>();
        if (c.getControlPointCount() > 0) {
          for (int i = 0; i < c.getControlPointCount(); i++) {
            pointIndices.add(i);
          }
          this.controlPointMap.put(c, pointIndices);
        }
      }
      // Expand control points to include all stuck components.
      boolean sticky = configManager.readBoolean(IPlugInPort.STICKY_POINTS_KEY, true);
      if (this.dragAction == IPlugInPort.DND_TOGGLE_STICKY) {
        sticky = !sticky;
      }
      if (sticky) {
        includeStuckComponents(controlPointMap);
      }
    }
  }

  @Override
  public void dragActionChanged(int dragAction) {
    LOG.debug("dragActionChanged(" + dragAction + ")");
    this.dragAction = dragAction;
    // released for the rest of the drag, or the components would jump back to the axis when the
    // keys are let go
    if (dragAction == IPlugInPort.DND_TOGGLE_SNAP) {
      dragShiftDown = false;
    }
  }

  @Override
  public boolean snapToNearestPoint(Point point) {
    if (!dragInProgress || !draggingControlPoint || point == null) {
      return false;
    }
    Map.Entry<IDIYComponent<?>, Set<Integer>> dragged =
        controlPointMap.entrySet().iterator().next();
    Point2D controlPoint = dragged.getKey().getControlPoint(dragged.getValue().iterator().next());
    // snapping leaves the control point behind the cursor, so look around the cursor instead
    Point2D scaledPoint = UndersideMirror.reflect(dragMirrorBoard, scalePoint(point));
    Point2D location = new Point2D.Double(
        controlPoint.getX() + scaledPoint.getX() - previousDragPoint.getX(),
        controlPoint.getY() + scaledPoint.getY() - previousDragPoint.getY());
    Point2D stickyPoint = StickyPointFinder.findNearest(location,
        SNAP_THRESHOLD / viewState.getZoomLevel(), controlPointMap,
        currentProject.getComponents().stream().filter(this::isComponentVisible).toList());
    if (stickyPoint == null) {
      return false;
    }
    double dx = stickyPoint.getX() - controlPoint.getX();
    double dy = stickyPoint.getY() - controlPoint.getY();
    return dx == 0 && dy == 0
        || moveComponents(controlPointMap, dx, dy, false, false, null) != null;
  }

  /**
   * Finds any components that are stuck to one of the components already in the map.
   * 
   * @param controlPointMap
   */
  private void includeStuckComponents(Map<IDIYComponent<?>, Set<Integer>> controlPointMap) {
    includeStuckComponents(controlPointMap, Collections.emptySet());
  }

  private void includeStuckComponents(Map<IDIYComponent<?>, Set<Integer>> controlPointMap,
      Set<IDIYComponent<?>> excludedComponents) {
    // counted in points rather than components, a component that already had a free point in the
    // map and now gains its rigid ones exposes new points for the next iteration to match
    int oldSize = countControlPoints(controlPointMap);
    LOG.trace("Expanding selected component map");
    for (IDIYComponent<?> component : currentProject.getComponents()) {
      // Check if there's a control point in the current selection
      // that matches with one of its control points.
      for (int i = 0; i < component.getControlPointCount(); i++) {
        // Do not process a control point if it's already in the map and
        // if it's locked.
        if ((!controlPointMap.containsKey(component) || !controlPointMap.get(component).contains(i))
            && !isComponentLocked(component) && isComponentVisible(component)
            && !excludedComponents.contains(component)) {
          if (component.isControlPointSticky(i)) {
            boolean componentMatches = false;
            for (Map.Entry<IDIYComponent<?>, Set<Integer>> entry : controlPointMap.entrySet()) {
              if (componentMatches) {
                break;
              }
              for (Integer j : entry.getValue()) {
                if (CalcUtils.areControlPointsStuck(component, i, entry.getKey(), j)) {
                  componentMatches = true;
                  break;
                }
              }
            }
            if (componentMatches) {
              LOG.trace("Including component: " + component);
              Set<Integer> indices = new HashSet<Integer>();
              // For stretchable components just add the
              // matching component. Otherwise, add all control
              // points.
              if (component.canPointMoveFreely(i)) {
                indices.add(i);
              } else {
                for (int k = 0; k < component.getControlPointCount(); k++) {
                  indices.add(k);
                }
              }
              if (controlPointMap.containsKey(component)) {
                controlPointMap.get(component).addAll(indices);
              } else {
                controlPointMap.put(component, indices);
              }
              includeGroupedComponents(component, controlPointMap, excludedComponents);
            }
          }
        }
      }
    }
    int newSize = countControlPoints(controlPointMap);
    // As long as we're adding new points, do another iteration.
    if (newSize > oldSize) {
      LOG.trace("Point count changed, trying one more time.");
      includeStuckComponents(controlPointMap, excludedComponents);
    } else {
      LOG.trace("Point count didn't change, done with expanding.");
      for (Map.Entry<IDIYComponent<?>, Set<Integer>> entry : controlPointMap.entrySet()) {
        IDIYComponent<?> component = entry.getKey();
        Set<Integer> selectedPoints = entry.getValue();
        boolean allStickyIncluded = true;
        boolean hasSticky = false;
        for (int i = 0; i < component.getControlPointCount(); i++) {
          if (component.isControlPointSticky(i)) {
            hasSticky = true;
            if (!selectedPoints.contains(i)) {
              allStickyIncluded = false;
              break;
            }
          }
        }
        if (hasSticky && allStickyIncluded) {
          for (int i = 0; i < component.getControlPointCount(); i++) {
            if (!component.isControlPointSticky(i)) {
              selectedPoints.add(i);
            }
          }
        }
      }
    }
  }

  private static int countControlPoints(Map<IDIYComponent<?>, Set<Integer>> controlPointMap) {
    int count = 0;
    for (Set<Integer> indices : controlPointMap.values()) {
      count += indices.size();
    }
    return count;
  }

  /**
   * A group moves as a single rigid unit, so when one member is dragged along by a stuck control
   * point the rest of the group has to follow with all of its control points.
   */
  private void includeGroupedComponents(IDIYComponent<?> component,
      Map<IDIYComponent<?>, Set<Integer>> controlPointMap,
      Set<IDIYComponent<?>> excludedComponents) {
    Set<IDIYComponent<?>> groupedComponents = findAllGroupedComponents(component);
    if (groupedComponents.size() <= 1) {
      return;
    }
    for (IDIYComponent<?> groupedComponent : groupedComponents) {
      if (isComponentLocked(groupedComponent) || !isComponentVisible(groupedComponent)
          || excludedComponents.contains(groupedComponent)
          || groupedComponent.getControlPointCount() == 0) {
        continue;
      }
      Set<Integer> indices = controlPointMap.get(groupedComponent);
      if (indices == null) {
        indices = new HashSet<Integer>();
        controlPointMap.put(groupedComponent, indices);
      }
      for (int k = 0; k < groupedComponent.getControlPointCount(); k++) {
        indices.add(k);
      }
    }
  }

  private boolean isSnapToGrid() {
    String snapTo = configManager.readString(IPlugInPort.SNAP_TO_KEY, IPlugInPort.SNAP_TO_DEFAULT);    
    if (this.dragAction == IPlugInPort.DND_TOGGLE_SNAP)
      return false;
    return snapTo.equalsIgnoreCase(IPlugInPort.SNAP_TO_GRID);
  }
  
  private boolean isSnapToObjects() {
    String snapTo = configManager.readString(IPlugInPort.SNAP_TO_KEY, IPlugInPort.SNAP_TO_DEFAULT);    
    if (this.dragAction == IPlugInPort.DND_TOGGLE_SNAP)
      return false;
    return snapTo.equalsIgnoreCase(IPlugInPort.SNAP_TO_COMPONENTS);
  }

  @Override
  public boolean dragOver(Point point) {
    // record a test step if needed
    if (test != null) {
      Map<String, Object> params = new HashMap<String, Object>();
      params.put("point", point);
      test.addStep(DIYTest.DRAG_OVER, params);
    }

    if (point == null || operationMode == OperationMode.HIGHLIGHT_CONNECTED_AREAS) {
      return false;
    }

    boolean resizeInProgress = false;

    Point2D scaledPoint = UndersideMirror.reflect(dragMirrorBoard, scalePoint(point));
    if (controlPointMap != null && !controlPointMap.isEmpty()) {
      // We're dragging control point(s).
      Point2D targetPoint = constrainToAxis(dragStartPoint, scaledPoint, dragShiftDown);
      int dx = (int) (targetPoint.getX() - previousDragPoint.getX());
      int dy = (int) (targetPoint.getY() - previousDragPoint.getY());

      Point2D actualD = moveComponents(this.controlPointMap, dx, dy, isSnapToGrid(), isSnapToObjects(),
          lockedAxis);
      if (actualD == null) {
        return true;
      }

      // if there's at least one component with only one control point being dragged it means that we are resizing
      if (controlPointMap.size() == 1 && controlPointMap.entrySet().stream()
          .anyMatch(entry -> entry.getValue().size() == 1
              && entry.getKey().getControlPointCount() > 1)) {
        resizeInProgress = true;
      }

      previousDragPoint.setLocation(previousDragPoint.getX() + actualD.getX(), previousDragPoint.getY() + actualD.getY());
    } else if (selectedComponents.isEmpty() && instantiationManager.getComponentTypeSlot() == null
        && previousDragPoint != null) {
      // If there's no selection, the only thing to do is update the
      // selection rectangle and refresh.
      Rectangle oldSelectionRect = selectionRect == null ? null : new Rectangle(selectionRect);
      this.selectionRect = Utils.createRectangle(new Point((int) Math.round(scaledPoint.getX()), (int) Math.round(scaledPoint.getY())), 
          new Point((int) Math.round(previousDragPoint.getX()), (int) Math.round(previousDragPoint.getY())));
      if (selectionRect.equals(oldSelectionRect)) {
        return true;
      }
      // messageDispatcher.dispatchMessage(EventType.SELECTION_RECT_CHANGED,
      // selectionRect);
    } else if (instantiationManager.getComponentSlot() != null) {
      // a component dragged in from the component tree or the toolbox
      this.previousScaledPoint = scalePoint(point);
      updatePlacementMirror(previousScaledPoint);
      instantiationManager.updateSingleClick(
          UndersideMirror.reflect(placementMirrorBoard, previousScaledPoint), isSnapToGrid(),
          currentProject.getGridSpacing());
    }

    messageDispatcher.dispatchMessage(EventType.REPAINT, false, resizeInProgress);
    return true;
  }

  public ResizeDimensions getResizeDimensions() {

    if (controlPointMap == null || controlPointMap.isEmpty()) {
      return null;
    }

    // Find the component being resized (one with a single control point being dragged)
    IDIYComponent<?> resizingComponent = null;
    for (Map.Entry<IDIYComponent<?>, Set<Integer>> entry : controlPointMap.entrySet()) {
      if (entry.getValue().size() == 1 && entry.getKey().getControlPointCount() > 1) {
        resizingComponent = entry.getKey();
        break;
      }
    }

    if (resizingComponent == null) {
      return null;
    }

    Rectangle2D componentBounds = getComponentBounds(controlPointMap.keySet(), false);
    if (componentBounds == null) {
      return null;
    }

    // Convert pixel dimensions to Size (mm or in based on configuration)
    boolean metric = configManager.readBoolean(METRIC_KEY, true);
    SizeUnit unit = metric ? SizeUnit.mm : SizeUnit.in;
    Size width = Size.fromPixels(componentBounds.getWidth(), unit);
    Size height = Size.fromPixels(componentBounds.getHeight(), unit);

    // Get length if component implements IHaveLength
    Size length = null;
    if (resizingComponent instanceof IHaveLength iHaveLength) {
      length = iHaveLength.calculateLength();
    }

    return new ResizeDimensions(width, height, length);
  }

  /**
   * Projects the point onto the horizontal or vertical line through the anchor while shift is held.
   * The axis is picked from the dominant direction of the gesture once it leaves the dead zone and
   * stays locked until shift is released.
   */
  private Point2D constrainToAxis(Point2D anchor, Point2D point, boolean shiftDown) {
    if (!shiftDown || anchor == null || point == null) {
      lockedAxis = null;
      return point;
    }
    double dx = point.getX() - anchor.getX();
    double dy = point.getY() - anchor.getY();
    if (lockedAxis == null) {
      if (Math.max(Math.abs(dx), Math.abs(dy)) < AXIS_LOCK_THRESHOLD / viewState.getZoomLevel()) {
        return new Point2D.Double(anchor.getX(), anchor.getY());
      }
      lockedAxis = Math.abs(dx) >= Math.abs(dy) ? AxisLock.HORIZONTAL : AxisLock.VERTICAL;
    }
    if (lockedAxis == AxisLock.HORIZONTAL) {
      return new Point2D.Double(point.getX(), anchor.getY());
    }
    return new Point2D.Double(anchor.getX(), point.getY());
  }

  private Point2D moveComponents(Map<IDIYComponent<?>, Set<Integer>> controlPointMap, int dx, int dy, boolean snapToGrid, boolean snapToObjects) {
    return moveComponents(controlPointMap, dx, dy, snapToGrid, snapToObjects, null);
  }

  private Point2D moveComponents(Map<IDIYComponent<?>, Set<Integer>> controlPointMap, double dx,
      double dy, boolean snapToGrid, boolean snapToObjects, AxisLock lockedAxis) {
    // After we make the transfer and snap to grid, calculate actual dx
    // and dy. We'll use them to translate the previous drag point.
    double actualDx = 0;
    double actualDy = 0;
    // For each component, do a simulation of the move to see if any of
    // them will overlap or go out of bounds.

    boolean useExtraSpace = configManager.readBoolean(EXTRA_SPACE_KEY, true);
    Dimension d = CanvasGeometry.getCanvasDimensions(currentProject, 1d, useExtraSpace);
    double extraSpace = useExtraSpace ? CanvasGeometry.getExtraSpace(currentProject) : 0;
    
    boolean isRigid = true;
    
    List<Point2D> points = new ArrayList<Point2D>();    
    for (Map.Entry<IDIYComponent<?>, Set<Integer>> entry : controlPointMap.entrySet()) {
      for (Integer i : entry.getValue())
      {
        Point2D p = entry.getKey().getControlPoint(i);
        if (entry.getKey().canPointMoveFreely(i))
          isRigid = false;
        points.add(p);
      }
    }

    Point2D firstPoint = points.iterator().next();
    if (points.size() == 1 || points.stream().allMatch((x) -> x.equals(firstPoint)) || (controlPointMap.size() == 1 && isRigid)) {    
      double avgX = firstPoint.getX();//points.stream().mapToDouble((x) -> x.getX()).average().getAsDouble();
      double avgY = firstPoint.getY();//points.stream().mapToDouble((x) -> x.getY()).average().getAsDouble();      
      
      Point2D testPoint = new Point2D.Double(avgX + dx, avgY + dy);      
      if (snapToGrid) {
        CalcUtils.snapPointToGrid(testPoint, currentProject.getGridSpacing());
      } else if (snapToObjects && controlPointMap.size() == 1) {
        CalcUtils.snapPointToObjects(testPoint, currentProject.getGridSpacing(), controlPointMap.entrySet().iterator().next().getKey(), currentProject.getComponents());
      }

      actualDx = testPoint.getX() - avgX;
      actualDy = testPoint.getY() - avgY;
    } else if (snapToGrid) {
      actualDx = CalcUtils.roundToGrid(dx, currentProject.getGridSpacing());
      actualDy = CalcUtils.roundToGrid(dy, currentProject.getGridSpacing());
    } else {
      actualDx = dx;
      actualDy = dy;
    }

    // snapping an off-grid point would otherwise nudge it across the locked axis
    if (lockedAxis == AxisLock.HORIZONTAL && dy == 0) {
      actualDy = 0;
    } else if (lockedAxis == AxisLock.VERTICAL && dx == 0) {
      actualDx = 0;
    }

    if (actualDx == 0 && actualDy == 0) {
      // Nothing to move.
      return null;
    }

    // Validate if moving can be done.
    for (Map.Entry<IDIYComponent<?>, Set<Integer>> entry : controlPointMap.entrySet()) {
      // check if a component already has overlapping points because of a previous error, in that case skip it
      boolean skip = false;
      IDIYComponent<?> component = entry.getKey();
      for (int i = 0; i < component.getControlPointCount() - 1 && !skip; i++)
        for (int j = i + 1; j < component.getControlPointCount() && !skip; j++)
          if (CalcUtils.pointsMatch(component.getControlPoint(i), component.getControlPoint(j),
              ProjectRenderer.CONTROL_POINT_SIZE / 2.0)) {
            skip = true;
          }
      
      if (skip)
        continue;
            
      Point2D[] controlPoints = new Point2D[component.getControlPointCount()];
      for (int index = 0; index < component.getControlPointCount(); index++) {
        Point2D p = component.getControlPoint(index);
        controlPoints[index] = new Point2D.Double(p.getX(), p.getY());
        // When the first point is moved, calculate how much it
        // actually moved after snapping.
        if (entry.getValue().contains(index)) {
          controlPoints[index].setLocation(controlPoints[index].getX() + actualDx + extraSpace, controlPoints[index].getY() + actualDy + extraSpace);          
          if (controlPoints[index].getX() < 0 || controlPoints[index].getY() < 0 || controlPoints[index].getX() > d.width
              || controlPoints[index].getY() > d.height) {
            // At least one control point went out of bounds.
            return null;
          }
        } else {
          // for non-affected points just add extra space so we are comparing apples with apples later
          controlPoints[index].setLocation(controlPoints[index].getX() + extraSpace, controlPoints[index].getY() + extraSpace);    
        }
        // For control points that may overlap, just write null,
        // we'll ignore them later.
        if (component.canControlPointOverlap(index)) {
          controlPoints[index] = null;
        }
      }

      for (int i = 0; i < controlPoints.length - 1; i++) {
        for (int j = i + 1; j < controlPoints.length; j++) {
          if (controlPoints[i] != null && controlPoints[j] != null && 
              CalcUtils.pointsMatch(controlPoints[i], controlPoints[j],
                  ProjectRenderer.CONTROL_POINT_SIZE / 2.0)) {
            // Control points collision detected, cannot make
            // this move.
            return null;
          }
        }
      }
    }

    // Update all points to new location.
    for (Map.Entry<IDIYComponent<?>, Set<Integer>> entry : controlPointMap.entrySet()) {
      IDIYComponent<?> c = entry.getKey();      
      for (Integer index : entry.getValue()) {
        Point2D oldP = c.getControlPoint(index);
        Point2D p = new Point2D.Double(oldP.getX() + actualDx, oldP.getY() + actualDy);        
        c.setControlPoint(p, index);
      }
    }
    
    // only the moved components need their areas re-tracked, rebuilding every area on each drag
    // step makes dragging slow in large projects; drag steps do not go through
    // notifyProjectModifiedIfNeeded, so they invalidate explicitly
    for (IDIYComponent<?> c : controlPointMap.keySet()) {
      componentChanged(c);
    }
    continuityModel.clear();

    return new Point2D.Double(actualDx, actualDy);
  }

  @Override
  public void rotateSelection(int direction) {
    if (instantiationManager.getComponentSlot() != null) {
      rotateComponentSlot(direction);
    } else if (!selectedComponents.isEmpty()) {
      LOG.trace("Rotating selected components");
      Project oldProject = currentProject.clone();
      rotateComponents(this.selectedComponents, direction,
          getCenterOf(this.selectedComponents, isSnapToGrid()),
          configManager.readBoolean(IPlugInPort.STICKY_POINTS_KEY, true));
      
      notifyProjectModifiedIfNeeded(oldProject,  "Rotate Selection", true, true);
    }
  }

  /**
   * Rotates the components that are being placed around the mouse cursor.
   * 
   * @param direction 1 for clockwise, -1 for counter-clockwise
   */
  private void rotateComponentSlot(int direction) {
    Point2D cursor = instantiationManager.getPotentialControlPoint();
    boolean stretching = instantiationManager.getFirstControlPoint() != null
        && instantiationManager.getComponentTypeSlot()
            .getCreationMethod() == CreationMethod.POINT_BY_POINT;
    // the mouse sets the direction of a component that is stretched between two points
    if (stretching) {
      return;
    }
    // an underside mirror shows the components reflected, which reverses the rotation
    rotateComponents(instantiationManager.getComponentSlot(),
        placementMirrorBoard == null ? direction : -direction,
        cursor == null ? new Point2D.Double(0, 0) : cursor, false);
    messageDispatcher.dispatchMessage(EventType.REPAINT);
  }

  /**
   * 
   * @param direction 1 for clockwise, -1 for counter-clockwise
   */
  @SuppressWarnings("unchecked")
  private void rotateComponents(Collection<IDIYComponent<?>> components, int direction,
      Point2D center, boolean sticky) {
    StuckPointFollower follower = createStuckPointFollower(components, sticky);

    boolean canRotate = true;
    for (IDIYComponent<?> component : follower.getTransformedComponents()) {
      ComponentType type =
          ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) component.getClass());
      if (type.getTransformer() == null || !type.getTransformer().canRotate(component)) {
        canRotate = false;
        break;
      }
    }

    if (!canRotate)
      if (view.showConfirmDialog(ROTATE_CHANGE,
          ROTATE_SELECTION, IView.YES_NO_OPTION, IView.QUESTION_MESSAGE) != IView.YES_OPTION)
        return;

    for (IDIYComponent<?> component : follower.getTransformedComponents()) {
      ComponentType type =
          ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) component.getClass());
      if (type.getTransformer() != null && type.getTransformer().canRotate(component)) {        
        type.getTransformer().rotate(component, center, direction);
      }
    }
    follower.follow(AffineTransform.getRotateInstance(Math.PI / 2 * direction, center.getX(),
        center.getY()));
    
    // Remove from area map.    
    areaIndex.clear();
    continuityModel.clear();
  }

  @Override
  public void mirrorSelection(int direction) {
    if (!selectedComponents.isEmpty()) {
      LOG.trace("Mirroring selected components");
      Project oldProject = currentProject.clone();

      mirrorComponents(selectedComponents, direction, isSnapToGrid(),
          configManager.readBoolean(IPlugInPort.STICKY_POINTS_KEY, true));

      notifyProjectModifiedIfNeeded(oldProject, "Mirror Selection", true, true);
    }
  }

  @SuppressWarnings("unchecked")
  private void mirrorComponents(Collection<IDIYComponent<?>> components, int direction,
      boolean snapToGrid, boolean sticky) {
    Point2D center = getCenterOf(components, snapToGrid);
    StuckPointFollower follower = createStuckPointFollower(components, sticky);

    boolean canMirror = true;
    boolean changesCircuit = false;
    for (IDIYComponent<?> component : follower.getTransformedComponents()) {
      ComponentType type =
          ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) component.getClass());
      if (type.getTransformer() == null || !type.getTransformer().canMirror(component)) {
        canMirror = false;
        break;
      }
      if (type.getTransformer() != null && type.getTransformer().mirroringChangesCircuit())
        changesCircuit = true;
    }

    if (!canMirror)
      if (view.showConfirmDialog(CANNOT_MIRROR,
          MIRROR_SELECTION, IView.YES_NO_OPTION, IView.QUESTION_MESSAGE) != IView.YES_OPTION)
        return;

    if (changesCircuit)
      if (view.showConfirmDialog(MIRRORING_CHANGE,
          MIRROR_SELECTION, IView.YES_NO_OPTION, IView.QUESTION_MESSAGE) != IView.YES_OPTION)
        return;

    for (IDIYComponent<?> component : follower.getTransformedComponents()) {
      ComponentType type =
          ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) component.getClass());      
      if (type.getTransformer() != null && type.getTransformer().canMirror(component)) {
        type.getTransformer().mirror(component, center, direction);
      }
    }
    if (direction == IComponentTransformer.HORIZONTAL) {
      follower.follow(new AffineTransform(-1, 0, 0, 1, 2 * center.getX(), 0));
    } else {
      follower.follow(new AffineTransform(1, 0, 0, -1, 0, 2 * center.getY()));
    }
    
    // Remove from area map.    
    areaIndex.clear();
    continuityModel.clear();
  }

  private StuckPointFollower createStuckPointFollower(Collection<IDIYComponent<?>> components,
      boolean sticky) {
    Map<IDIYComponent<?>, Set<Integer>> controlPointMap =
        new HashMap<IDIYComponent<?>, Set<Integer>>();
    for (IDIYComponent<?> component : components) {
      Set<Integer> indices = new HashSet<Integer>();
      for (int i = 0; i < component.getControlPointCount(); i++) {
        indices.add(i);
      }
      controlPointMap.put(component, indices);
    }
    if (sticky) {
      includeStuckComponents(controlPointMap);
    }
    return new StuckPointFollower(controlPointMap, ProjectRenderer.CONTROL_POINT_SIZE);
  }

  private Point2D getCenterOf(Collection<IDIYComponent<?>> components, boolean snapToGrid) {
    // Determine center of rotation
    double minX = Integer.MAX_VALUE;
    double minY = Integer.MAX_VALUE;
    double maxX = Integer.MIN_VALUE;
    double maxY = Integer.MIN_VALUE;
    for (IDIYComponent<?> component : components) {
      for (int i = 0; i < component.getControlPointCount(); i++) {
        Point2D p = component.getControlPoint(i);
        if (minX > p.getX()) {
          minX = p.getX();
        }
        if (maxX < p.getX()) {
          maxX = p.getX();
        }
        if (minY > p.getY()) {
          minY = p.getY();
        }
        if (maxY < p.getY()) {
          maxY = p.getY();
        }
      }
    }
    double centerX = (maxX + minX) / 2;
    double centerY = (maxY + minY) / 2;

    if (snapToGrid) {
      centerX = CalcUtils.roundToGrid(centerX, this.currentProject.getGridSpacing());
      centerY = CalcUtils.roundToGrid(centerY, this.currentProject.getGridSpacing());
    }

    return new Point2D.Double(centerX, centerY);
  }

  @Override
  public void dragEnded(Point point) {
    LOG.debug(String.format("dragEnded(%s)", point));
    
    // record a test step if needed
    if (test != null) {
      Map<String, Object> params = new HashMap<String, Object>();
      params.put("point", point);
      params.put("dragAction", dragAction);
      test.addStep(DIYTest.DRAG_END, params);
    }

    Point2D scaledPoint = UndersideMirror.reflect(dragMirrorBoard, scalePoint(point));

    if (!dragInProgress && instantiationManager.getComponentSlot() == null) {
      return;
    }

    if (selectedComponents.isEmpty()) {
      // If there's no selection finalize selectionRect and see which
      // components intersect with it.
      if (scaledPoint != null && previousDragPoint != null) {
        this.selectionRect = Utils.createRectangle(new Point((int) Math.round(scaledPoint.getX()), (int) Math.round(scaledPoint.getY())), 
            new Point((int) Math.round(previousDragPoint.getX()), (int) Math.round(previousDragPoint.getY())));;
      }
      List<IDIYComponent<?>> newSelection = new ArrayList<IDIYComponent<?>>();
      if (operationMode != OperationMode.HIGHLIGHT_CONNECTED_AREAS)
        for (IDIYComponent<?> component : currentProject.getComponents()) {
          if (!isComponentLocked(component) && isComponentVisible(component)) {
            ComponentArea area = areaIndex.getComponentArea(component);
            if (area != null && selectionRect != null
                && area.getOutlineBounds().intersects(selectionRect)
                && area.getOutlineArea().intersects(selectionRect)) {
              newSelection.addAll(findAllGroupedComponents(component));
            }
          }
        }
      selectionRect = null;
      
      updateSelection(newSelection);
      // messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED,
      // selectedComponents);
      // messageDispatcher.dispatchMessage(EventType.SELECTION_SIZE_CHANGED,
      // calculateSelectionDimension());
    } else if (instantiationManager.getComponentSlot() != null) {
      preDragProject = currentProject.clone();
      if (placementMirrorBoard != null) {
        MirrorPlacement.placeOnBottom(instantiationManager.getComponentSlot());
      }
      addPendingComponentsToProject(scaledPoint, instantiationManager.getComponentTypeSlot(), null, null, preDragProject);
    } else {
      updateSelection(selectedComponents);
    }
    // There is selection, so we need to finalize the drag&drop
    // operation.
    if (!preDragProject.equals(currentProject)) {
      invalidateChangedComponents(preDragProject);
      messageDispatcher.dispatchMessage(EventType.PROJECT_MODIFIED, preDragProject, currentProject, "Drag");
      continuityModel.clear();
      projectFileManager.notifyFileChange();
    }

    messageDispatcher.dispatchMessage(EventType.REPAINT);
    dragInProgress = false;
    dragStartPoint = null;
    dragShiftDown = false;
    lockedAxis = null;
    dragMirrorBoard = null;
  }

  @Override
  public void pasteComponents(ComponentTransferable componentTransferable, boolean autoGroup, boolean assignNewNames) {
    LOG.info(String.format("pasteComponents(%s, %s, %s)", componentTransferable, autoGroup, assignNewNames));
    instantiationManager.pasteComponents(componentTransferable, this.previousScaledPoint, isSnapToGrid(),
        currentProject.getGridSpacing(), autoGroup, this.currentProject, assignNewNames);
    // pasting copies the clipboard's groups into the project straight away
    groupAndLockIndex.invalidate();
    messageDispatcher.dispatchMessage(EventType.REPAINT);
    messageDispatcher.dispatchMessage(EventType.SLOT_CHANGED, instantiationManager.getComponentTypeSlot(),
        instantiationManager.getFirstControlPoint());
  }

  @SuppressWarnings("unchecked")
  @Override
  public void duplicateSelection() {
    LOG.info("duplicateSelection()");
    if (selectedComponents.isEmpty()) {
      LOG.debug("Nothing to duplicate");
      return;
    }
    Project oldProject = currentProject.clone();
    Map<IDIYComponent<?>, IDIYComponent<?>> clones =
        new HashMap<IDIYComponent<?>, IDIYComponent<?>>();

    int grid = (int) currentProject.getGridSpacing().convertToPixels();
    for (IDIYComponent<?> component : getSelectedComponents()) {
      try {
        IDIYComponent<?> cloned = component.clone();
        ComponentType componentType =
            ComponentProcessor.getInstance().extractComponentTypeFrom(
                (Class<? extends IDIYComponent<?>>) cloned.getClass());
        cloned.setName(instantiationManager.createUniqueName(componentType, currentProject.getComponents()));
        cloned.setId(UUID.randomUUID());
        clones.put(component, cloned);
        for (int i = 0; i < component.getControlPointCount(); i++) {
          Point2D p = component.getControlPoint(i);
          Point2D newPoint = new Point2D.Double(p.getX() + grid, p.getY() + grid);
          cloned.setControlPoint(newPoint, i);
        }
        currentProject.getComponents().add(cloned);
      } catch (Exception e) {
      }
    }

    notifyProjectModifiedIfNeeded(oldProject, "Duplicate", true, true);
    List<IDIYComponent<?>> newSelection = new ArrayList<IDIYComponent<?>>();
    for (IDIYComponent<?> component : selectedComponents) {
      if (clones.containsKey(component)) {
        newSelection.add(clones.get(component));
      }
    }
    updateSelection(newSelection);
  }

  @Override
  public void deleteSelectedComponents() {
    LOG.info("deleteSelectedComponents()");
    if (selectedComponents.isEmpty()) {
      LOG.debug("Nothing to delete");
      return;
    }
    Project oldProject = currentProject.clone();
    // Remove selected components from any groups.
    ungroupComponents(selectedComponents);
    
    // Remove from area map.    
    areaIndex.clear();
    continuityModel.clear();
    
    currentProject.getComponents().removeAll(selectedComponents);
    DrawingCache.Instance.invalidate(selectedComponents);
    
    notifyProjectModifiedIfNeeded(oldProject, "Delete", true, true);
    updateSelection(EMPTY_SELECTION);
  }

  @Override
  public void setSelectionDefaultPropertyValue(String propertyName, Object value) {
    LOG.info(String.format("setSelectionDefaultPropertyValue(%s, %s)", propertyName, value));
    for (IDIYComponent<?> component : selectedComponents) {
      String className = component.getClass().getName();
      LOG.debug("Default property value set for " + className + ":" + propertyName);
      configManager.writeValue(DEFAULTS_KEY_PREFIX + className + ":" + propertyName, value);
    }
  }

  @Override
  public void setDefaultPropertyValue(Class<?> clazz, String propertyName, Object value) {
    LOG.info(String.format("setProjectDefaultPropertyValue(%s, %s, %s)", clazz.getName(), propertyName, value));
    LOG.debug("Default property value set for " + Project.class.getName() + ":" + propertyName);
    configManager.writeValue(DEFAULTS_KEY_PREFIX + clazz.getName() + ":" + propertyName, value);
  }

  @Override
  public void groupSelectedComponents() {
    LOG.info("groupSelectedComponents()");

    if (selectedComponents == null || selectedComponents.size() < 2) {
      return;
    }
    
    // Prompt user for group name
    String groupName = view.showInputDialog(GROUP_NAME_PROMPT, GROUP_COMPONENTS);
    
    // If user cancelled, don't create the group
    if (groupName == null) {
      return;
    }
    
    Project oldProject = currentProject.clone();
    // First break any existing groups that contain any of the selected components.
    // This ensures that if components A and B are in a group, and the user selects
    // A, B, and C to group together, the old group of A and B is deleted and replaced
    // with a new group containing A, B, and C.
    ungroupComponents(selectedComponents);
    // Then create a new group containing all selected components with the provided name.
    // Filter out any null IDs to prevent creating groups with null component IDs.
    Set<UUID> componentIds = selectedComponents.stream()
        .map(IDIYComponent::getId)
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());
    
      // Only create the group if there are valid component IDs
    if (!componentIds.isEmpty()) {
      currentProject.getGroupsEx().add(new ComponentGroup(componentIds, groupName));
    } else {
      LOG.warn("Cannot create group: all selected components have null IDs");
    }
    // Notify the listeners.
    notifyProjectModifiedIfNeeded(oldProject, "Group", false, true);
  }

  @Override
  public void ungroupSelectedComponents() {
    LOG.info("ungroupSelectedComponents()");
    Project oldProject = currentProject.clone();
    ungroupComponents(selectedComponents);
    // Notify the listeners.
    notifyProjectModifiedIfNeeded(oldProject, "Ungroup", false, true);
  }

  @Override
  public void setLayerLocked(int layerId, boolean locked) {
    LOG.info(String.format("setLayerLocked(%s, %s)", layerId, locked));
    Project oldProject = currentProject.clone();
    setLayerInSet(currentProject.getLockedLayers(), layerId, locked);
    groupAndLockIndex.invalidate();
    updateSelection(EMPTY_SELECTION);
    messageDispatcher.dispatchMessage(EventType.LAYER_STATE_CHANGED, currentProject.getLockedLayers());
    
    notifyProjectModifiedIfNeeded(oldProject, locked ? "Lock Layer" : "Unlock Layer", false, true);
  }

  @Override
  public void setLayerVisibility(int layerId, boolean visible) {
    LOG.info(String.format("setLayerVisibility(%s, %s)", layerId, visible));
    Project oldProject = currentProject.clone();
    setLayerInSet(currentProject.getHiddenLayers(), layerId, !visible);
    updateSelection(EMPTY_SELECTION);
    messageDispatcher.dispatchMessage(EventType.LAYER_VISIBILITY_CHANGED, currentProject.getHiddenLayers());
    
    notifyProjectModifiedIfNeeded(oldProject,  visible ? "Show Layer" : "Hide Layer", false, true);
  }

  @SuppressWarnings("unchecked")
  @Override
  public void sendSelectionToBack() {
    LOG.info("sendSelectionToBack()");
    int forceConfirmation = -1;
    Project oldProject = currentProject.clone();

    // sort the selection in the reversed Z-order to preserve the order after moving to the back
    List<IDIYComponent<?>> selection = new ArrayList<IDIYComponent<?>>(selectedComponents);
    Collections.sort(selection, new Comparator<IDIYComponent<?>>() {

      @Override
      public int compare(IDIYComponent<?> o1, IDIYComponent<?> o2) {
        return Integer.valueOf(currentProject.getComponents().indexOf(o2)).compareTo(currentProject.getComponents()
            .indexOf(o1));
      }
    });

    for (IDIYComponent<?> component : selection) {
      ComponentType componentType =
          ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) component.getClass());
      long layer = Math.round(ComponentProcessor.getInstance().getZOrder(component));
      int index = currentProject.getComponents().indexOf(component);
      if (index < 0) {
        LOG.warn("Component not found in the project: " + component.getName());
      } else
        while (index > 0) {
          IDIYComponent<?> componentBefore = currentProject.getComponents().get(index - 1);
          if (!selectedComponents.contains(componentBefore)) {
            if (!componentType.isFlexibleZOrder()
                && Math.round(ComponentProcessor.getInstance().getZOrder(componentBefore)) < layer
                && forceConfirmation != IView.YES_OPTION
                && (forceConfirmation =
                    this.view
                        .showConfirmDialog(
                            REACHED_BOTTOM,
                            SEND_SELECTION_TO_BACK, IView.YES_NO_OPTION, IView.QUESTION_MESSAGE)) != IView.YES_OPTION)
              break;
          }
          Collections.swap(currentProject.getComponents(), index, index - 1);
          index--;
        }
    }
    notifyProjectModifiedIfNeeded(oldProject, "Send to Back", false, true);
  }

  @SuppressWarnings("unchecked")
  @Override
  public void bringSelectionToFront() {
    LOG.info("bringSelectionToFront()");
    int forceConfirmation = -1;
    Project oldProject = currentProject.clone();

    // sort the selection in Z-order
    List<IDIYComponent<?>> selection = new ArrayList<IDIYComponent<?>>(selectedComponents);
    Collections.sort(selection, new Comparator<IDIYComponent<?>>() {

      @Override
      public int compare(IDIYComponent<?> o1, IDIYComponent<?> o2) {
        return Integer.valueOf(currentProject.getComponents().indexOf(o1)).compareTo(currentProject.getComponents()
            .indexOf(o2));
      }
    });

    for (IDIYComponent<?> component : selection) {
      ComponentType componentType =
          ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) component.getClass());
      long layer = Math.round(ComponentProcessor.getInstance().getZOrder(component));
      int index = currentProject.getComponents().indexOf(component);
      if (index < 0) {
        LOG.warn("Component not found in the project: " + component.getName());
      } else
        while (index < currentProject.getComponents().size() - 1) {
          IDIYComponent<?> componentAfter = currentProject.getComponents().get(index + 1);
          if (!selectedComponents.contains(componentAfter)) {
            if (!componentType.isFlexibleZOrder()
                && Math.round(ComponentProcessor.getInstance().getZOrder(componentAfter)) > layer
                && forceConfirmation != IView.YES_OPTION
                && (forceConfirmation =
                    this.view
                        .showConfirmDialog(
                            REACHED_TOP,
                            BRING_SELECTION_TO_FRONT, IView.YES_NO_OPTION, IView.QUESTION_MESSAGE)) != IView.YES_OPTION)
              break;
          }
          Collections.swap(currentProject.getComponents(), index, index + 1);
          index++;
        }
    }
    notifyProjectModifiedIfNeeded(oldProject, "Bring to Front", false, true);
  }
  
  @Override
  public void moveSelectionToZIndex(int zIndex) {
    LOG.info(String.format("moveSelectionToZIndex(%d)", zIndex));
    Project oldProject = currentProject.clone();

    // sort the selection in Z-order
    List<IDIYComponent<?>> selection = new ArrayList<IDIYComponent<?>>(selectedComponents);
    Collections.sort(selection, new Comparator<IDIYComponent<?>>() {

      @Override
      public int compare(IDIYComponent<?> o1, IDIYComponent<?> o2) {
        return Integer.valueOf(currentProject.getComponents().indexOf(o1))
            .compareTo(currentProject.getComponents().indexOf(o2));
      }
    });

    for (IDIYComponent<?> component : selection) {
      int index = currentProject.getComponents().indexOf(component);
      if (index < 0) {
        LOG.warn("Component not found in the project: " + component.getName());
      } else {
        if (index < zIndex)
          zIndex--;

        currentProject.getComponents().remove(index);
        currentProject.getComponents().add(zIndex, component);
      }
    }
    notifyProjectModifiedIfNeeded(oldProject, "Change Z-order", false, true);
  }

  @Override
  public void refresh() {
    LOG.info("refresh()");
    messageDispatcher.dispatchMessage(EventType.REPAINT);
  }

  @Override
  public Theme getSelectedTheme() {
    return viewState.getTheme();
  }

  @Override
  public void setSelectedTheme(Theme theme) {
    viewState.setTheme(theme);
  }

  @SuppressWarnings("unchecked")
  @Override
  public void renumberSelectedComponents(final boolean xAxisFirst) {
    LOG.info("renumberSelectedComponents(" + xAxisFirst + ")");
    if (getSelectedComponents().isEmpty()) {
      return;
    }
    Project oldProject = currentProject.clone();
    List<IDIYComponent<?>> components = new ArrayList<IDIYComponent<?>>(getSelectedComponents());
    // Sort components by their location.
    Collections.sort(components, new Comparator<IDIYComponent<?>>() {

      @Override
      public int compare(IDIYComponent<?> o1, IDIYComponent<?> o2) {
        int sumX1 = 0;
        int sumY1 = 0;
        int sumX2 = 0;
        int sumY2 = 0;
        for (int i = 0; i < o1.getControlPointCount(); i++) {
          sumX1 += o1.getControlPoint(i).getX();
          sumY1 += o1.getControlPoint(i).getY();
        }
        for (int i = 0; i < o2.getControlPointCount(); i++) {
          sumX2 += o2.getControlPoint(i).getX();
          sumY2 += o2.getControlPoint(i).getY();
        }
        sumX1 /= o1.getControlPointCount();
        sumY1 /= o1.getControlPointCount();
        sumX2 /= o2.getControlPointCount();
        sumY2 /= o2.getControlPointCount();

        if (xAxisFirst) {
          if (sumY1 < sumY2) {
            return -1;
          } else if (sumY1 > sumY2) {
            return 1;
          } else {
            if (sumX1 < sumX2) {
              return -1;
            } else if (sumX1 > sumX2) {
              return 1;
            }
          }
        } else {
          if (sumX1 < sumX2) {
            return -1;
          } else if (sumX1 > sumX2) {
            return 1;
          } else {
            if (sumY1 < sumY2) {
              return -1;
            } else if (sumY1 > sumY2) {
              return 1;
            }
          }
        }
        return 0;
      }
    });
    // Clear names.
    for (IDIYComponent<?> component : components) {
      component.setName("");
    }
    // Assign new ones.
    for (IDIYComponent<?> component : components) {
      component.setName(instantiationManager.createUniqueName(ComponentProcessor.getInstance()
          .extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) component.getClass()), currentProject
          .getComponents()));
    }

    notifyProjectModifiedIfNeeded(oldProject,  "Renumber selection", false, true);
  }

  public void setSelection(Collection<IDIYComponent<?>> newSelection, boolean panToSelection) {
    this.updateSelection(newSelection);
    messageDispatcher.dispatchMessage(EventType.REPAINT, panToSelection);
  }
 
  private void updateSelection(Collection<IDIYComponent<?>> newSelection) {
    // many callers build the new selection without regard to order, so whatever stays selected
    // keeps its place and only the additions go to the end
    Set<IDIYComponent<?>> orderedSelection =
        new LinkedHashSet<IDIYComponent<?>>(this.selectedComponents);
    orderedSelection.retainAll(new HashSet<IDIYComponent<?>>(newSelection));
    orderedSelection.addAll(newSelection);
    this.selectedComponents = orderedSelection;
    Map<IDIYComponent<?>, Set<Integer>> controlPointMap = new HashMap<IDIYComponent<?>, Set<Integer>>();
    for (IDIYComponent<?> component : selectedComponents) {
      Set<Integer> indices = new HashSet<Integer>();
      for (int i = 0; i < component.getControlPointCount(); i++) {
        indices.add(i);
      }
      controlPointMap.put(component, indices);
    }
    if (configManager.readBoolean(IPlugInPort.STICKY_POINTS_KEY, true)) {
      includeStuckComponents(controlPointMap);
    }
    messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED, selectedComponents, controlPointMap.keySet());    
  }
  
  private static boolean useNetlistForExpandSelection = false;

  @SuppressWarnings("unchecked")
  @Override
  public void expandSelection(ExpansionMode expansionMode) {
    LOG.info(String.format("expandSelection(%s)", expansionMode));    
    List<IDIYComponent<?>> newSelection = new ArrayList<IDIYComponent<?>>(this.selectedComponents);
    // experimental mode using netlist to expand selection. Works fine but doesn't include any connectivity components 
    // like traces and wires, so it's not ideal
    if (useNetlistForExpandSelection) {
      List<Netlist> netlists = null;
      try {
        netlists = extractNetlists(false);
      } catch (NetlistException e1) {
        // should never happen
        LOG.warn("Unexpected netlist exception", e1);
      }
      
      if (netlists == null)
        return;
      
      List<Set<IDIYComponent<?>>> allGroups = AbstractNetlistAnalyzer.extractComponentGroups(netlists);
      // Find control points of all selected components and all types
      Set<String> selectedNamePrefixes = new HashSet<String>();
      if (expansionMode == ExpansionMode.SAME_TYPE) {
        for (IDIYComponent<?> component : getSelectedComponents()) {
          selectedNamePrefixes.add(ComponentProcessor.getInstance()
              .extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) component.getClass()).getNamePrefix());
        }
      }
      // Now try to find components that intersect with at least one component
      // in the pool.
      for (IDIYComponent<?> component : getCurrentProject().getComponents()) {
        // no need to consider it, it's already in the selection
        if (newSelection.contains(component))
          continue;
        // construct a list of component groups that contain the current component
        List<Set<IDIYComponent<?>>> componentGroups = new ArrayList<Set<IDIYComponent<?>>>();
        for (Set<IDIYComponent<?>> e : allGroups)
          if (e.contains(component))
            componentGroups.add(e);
        if (componentGroups.isEmpty())
          continue;
        // Skip already selected components or ones that cannot be stuck to
        // other components.
        boolean matches = false;
        outer: for (IDIYComponent<?> selectedComponent : this.selectedComponents) {
          // try to find the selectedComponent in one of the groups
          for (Set<IDIYComponent<?>> s : componentGroups)
            if (s.contains(selectedComponent)) {
              matches = true;
              break outer;
            }
        }
  
        if (matches) {
          switch (expansionMode) {
            case ALL:
            case IMMEDIATE:
              newSelection.add(component);
              break;
            case SAME_TYPE:
              if (selectedNamePrefixes.contains(ComponentProcessor.getInstance()
                  .extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) component.getClass()).getNamePrefix())) {
                newSelection.add(component);
              }
              break;
          }
        }
      }
    } else {
      Set<String> selectedNamePrefixes = new HashSet<String>();
      if (expansionMode == ExpansionMode.SAME_TYPE) {
        // find prefixes of all selected components to bundle similar component types together
        for (IDIYComponent<?> component : getSelectedComponents()) {
          selectedNamePrefixes.add(ComponentProcessor.getInstance()
              .extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) component.getClass()).getNamePrefix());
        }
      }
      // Now try to find components that intersect with at least one component
      // in the pool.
      for (IDIYComponent<?> component : getCurrentProject().getComponents()) {
        // Skip already selected components or ones that cannot be stuck to
        // other components.
        ComponentArea area = areaIndex.getComponentArea(component);
        if (newSelection.contains(component) || !(ComponentProcessor.hasStickyPoint(component) || (area != null
            && area.getContinuityPositiveAreas() == null)))
          continue;
        boolean matches = false;
        for (IDIYComponent<?> selectedComponent : this.selectedComponents) {
          ComponentArea selectedArea = areaIndex.getComponentArea(selectedComponent);
          if (ComponentProcessor.componentPointsTouch(component, selectedComponent)) {
            matches = true;
            break;
          }
          if (selectedArea == null || selectedArea.getContinuityPositiveAreas() == null)
            continue;
          
          // do a rough check, if the outlines don't intersect there's no chance of a match
          // so don't waste time doing the precise check
          if (!area.getOutlineBounds().getBounds()
              .intersects(selectedArea.getOutlineBounds().getBounds()))
            continue;          
          
          // create a unified continuity area for both components
          Area totalArea = new Area();
          for (Area a : area.getContinuityPositiveAreas())
            totalArea.add(a);
          if (area.getContinuityNegativeAreas() != null)
            for(Area a : area.getContinuityNegativeAreas())
              totalArea.subtract(a);
          
          Area totalSelectedArea = new Area();
          for (Area a : selectedArea.getContinuityPositiveAreas())
            totalSelectedArea.add(a);
          if (selectedArea.getContinuityNegativeAreas() != null)
            for(Area a : selectedArea.getContinuityNegativeAreas())
              totalSelectedArea.subtract(a);
          
          // now check the intersection, if there's something we have a match
          Area intersection = new Area(totalArea);
          intersection.intersect(totalSelectedArea);
          if (!intersection.isEmpty()) {
            matches = true;
            break;
          }
          
          // check if one of the sticky points of one components falls on the continuity area of the other
          for (int i = 0; i < component.getControlPointCount(); i++)
            if (component.isControlPointSticky(i) && totalSelectedArea.contains(component.getControlPoint(i))) {
              matches = true;
              break;
            }
          for (int i = 0; i < selectedComponent.getControlPointCount(); i++)
            if (selectedComponent.isControlPointSticky(i) && totalArea.contains(selectedComponent.getControlPoint(i))) {
              matches = true;
              break;
            }
        }

        if (matches) {
          switch (expansionMode) {
            case ALL:
            case IMMEDIATE:
              newSelection.add(component);
              break;
            case SAME_TYPE:
              if (selectedNamePrefixes.contains(ComponentProcessor.getInstance()
                  .extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) component.getClass()).getNamePrefix())) {
                newSelection.add(component);
              }
              break;
          }
        }
      }
    }

    int oldSize = this.getSelectedComponents().size();
    updateSelection(newSelection);
    // Go deeper if possible.
    if (newSelection.size() > oldSize && expansionMode != ExpansionMode.IMMEDIATE) {
      expandSelection(expansionMode);
    }
    messageDispatcher.dispatchMessage(EventType.REPAINT);
  }

  /**
   * Removes all the groups that contain at least one of the specified components.
   * 
   * @param components
   */
  private void ungroupComponents(Collection<IDIYComponent<?>> components) {
    Set<UUID> componentIds = components.stream()
        .map(IDIYComponent::getId)
        .filter(id -> id != null)
        .collect(Collectors.toSet());
    // Remove the group if it contains any of the specified components
    currentProject.getGroupsEx().removeIf(
        group -> group.getComponentIds() != null && group.getComponentIds().stream()
            .anyMatch(id -> id != null && componentIds.contains(id)));
    groupAndLockIndex.invalidate();
  }

  // the components a drag in progress moves: the dragged ones and those stuck to them
  private Collection<IDIYComponent<?>> getMovingComponents() {
    if (!dragInProgress || controlPointMap == null) {
      return Collections.emptySet();
    }
    return controlPointMap.keySet();
  }

  /**
   * Finds all components that are grouped with the specified component. This should be called any
   * time components are added or removed from the selection.
   * 
   * @param component
   * @return set of all components that belong to the same group with the specified component. At
   *         the minimum, set contains that single component.
   */
  private Set<IDIYComponent<?>> findAllGroupedComponents(IDIYComponent<?> component) {
    return groupAndLockIndex.findGroup(currentProject, component);
  }

  private Set<IDIYComponent<?>> findGroupStartingWith(IDIYComponent<?> component) {
    Set<IDIYComponent<?>> group = new LinkedHashSet<IDIYComponent<?>>();
    group.add(component);
    group.addAll(findAllGroupedComponents(component));
    return group;
  }

  @Override
  public Point2D[] calculateSelectionDimension() {
    if (selectedComponents.isEmpty()) {
      return null;
    }
    Rectangle2D rect = getSelectionBounds(false);

    if (rect == null) {
      return null;
    }

    double width = rect.getWidth();
    double height = rect.getHeight();

    width /= Constants.PIXELS_PER_INCH;
    height /= Constants.PIXELS_PER_INCH;

    Point2D inSize = new Point2D.Double(width, height);

    width *= SizeUnit.in.getFactor() / SizeUnit.cm.getFactor();
    height *= SizeUnit.in.getFactor() / SizeUnit.cm.getFactor();

    Point2D cmSize = new Point2D.Double(width, height);

    return new Point2D[] {inSize, cmSize};
  }

  /**
   * Adds a component to the project taking z-order into account.
   * 
   * @param component
   */
  @SuppressWarnings("unchecked")
  private void addComponent(IDIYComponent<?> component, boolean allowAutoCreate) {
    int index = currentProject.getComponents().size();
    double zOrder = ComponentProcessor.getInstance().getZOrder(component);
    while (index > 0 && zOrder < ComponentProcessor.getInstance()
        .getZOrder(currentProject.getComponents().get(index - 1))) {
      index--;
    }
    if (index < currentProject.getComponents().size()) {
      currentProject.getComponents().add(index, component);
    } else {
      currentProject.getComponents().add(component);
    }

    if (allowAutoCreate) {
      // Check if we should auto-create something.
      for (IAutoCreator creator : ReflectionUtils.getAutoCreators()) {
        List<IDIYComponent<?>> newComponents = creator.createIfNeeded(component);
        if (newComponents != null) {
          for (IDIYComponent<?> c : newComponents)
            addComponent(c, false);
        }
      }
    }
  }
  
  /**
   * Adds components to the project taking z-order into account. It places the first component according to the z-index rules 
   * and then places all the others ensuring they are on top of the first one
   * 
   * @param components
   */
  @SuppressWarnings("unchecked")
  private void addComponents(List<IDIYComponent<?>> components) {
    if (components.isEmpty())
      return;
    int maxIndex = 0;
    for (IDIYComponent<?> component : components) {
      int index = currentProject.getComponents().size();
      double zOrder = ComponentProcessor.getInstance().getZOrder(component);
      while (index > maxIndex && zOrder < ComponentProcessor.getInstance()
          .getZOrder(currentProject.getComponents().get(index - 1))) {
        index--;
      }
      
      if (index < currentProject.getComponents().size()) {
        currentProject.getComponents().add(index, component);
        if (index > maxIndex) {
          maxIndex = index;
        }
      } else {
        currentProject.getComponents().add(component);
        maxIndex = currentProject.getComponents().size();
      }
    }

    for (IDIYComponent<?> component : components) {
      // Check if we should auto-create something.
      for (IAutoCreator creator : ReflectionUtils.getAutoCreators()) {
        List<IDIYComponent<?>> newComponents = creator.createIfNeeded(component);
        if (newComponents != null) {
          for (IDIYComponent<?> c : newComponents)
            addComponent(c, false);
        }
      }
    }
  }

  @Override
  public List<PropertyWrapper> getMutualSelectionProperties() {
    try {
      return ComponentProcessor.getInstance().getMutualSelectionProperties(selectedComponents);
    } catch (Exception e) {
      LOG.error("Could not get mutual selection properties", e);
      return null;
    }
  }

  private void applyPropertiesToSelection(List<PropertyWrapper> properties) {
    LOG.debug(String.format("applyPropertiesToSelection(%s)", properties));
    Project oldProject = currentProject.clone();
    try {
      for (IDIYComponent<?> component : selectedComponents) {
        areaIndex.invalidateComponent(component);
        for (PropertyWrapper property : properties) {
          if (property.isChanged()) {
            property.writeTo(component);
          }
        }
      }
    } catch (Exception e) {
      LOG.error("Could not apply selection properties", e);
      view.showMessage(APPLY_SELECTION_ERROR, ERROR, IView.ERROR_MESSAGE);
    } finally {
      notifyProjectModifiedIfNeeded(oldProject, "Edit Selection", true, true);
    }
  }

  @Override
  public List<PropertyWrapper> getProperties(Object object) {
    List<PropertyWrapper> properties = ComponentProcessor.getInstance().extractProperties(object.getClass());
    try {
      for (PropertyWrapper property : properties) {
        property.readFrom(object);
      }
    } catch (Exception e) {
      LOG.error("Could not get object properties", e);
      return null;
    }
    Collections.sort(properties, ComparatorFactory.getInstance().getDefaultPropertyComparator());
    return properties;
  }

  @Override
  public void applyProperties(Object obj, List<PropertyWrapper> properties) {
    LOG.debug(String.format("applyProperties(%s, %s)", obj, properties));
    Project oldProject = currentProject.clone();
    try {
      for (PropertyWrapper property : properties) {
        property.writeTo(obj);
      }
    } catch (Exception e) {
      LOG.error("Could not apply properties", e);
      view.showMessage(APPLY_ERROR, ERROR, IView.ERROR_MESSAGE);
    } finally {
      notifyProjectModifiedIfNeeded(oldProject, "Edit Project", true, true);
      viewState.fireZoomChanged();
    }
  }
  
  @Override
  public void applyEditor(IProjectEditor editor) {
    LOG.debug(String.format("applyEditor(%s)", editor.getEditAction()));
    Project oldProject = currentProject.clone();
    try {
      Set<IDIYComponent<?>> newSelection = editor.edit(currentProject, selectedComponents);
      if (newSelection != null)      
        updateSelection(newSelection);      
    } catch (Exception e) {
      LOG.error("Could not apply editor", e);
      view.showMessage("Could not apply " + editor.getEditAction() + ". Check the log for details.", ERROR, IView.ERROR_MESSAGE);
    } finally {
      notifyProjectModifiedIfNeeded(oldProject, editor.getEditAction(), true, true);
      viewState.fireZoomChanged();
    }
  }
  
  @Override
  public void applyModelToSelection(String[] model) {
    Project oldProject = currentProject.clone();
    try {
      selectedComponents.forEach(component -> {
        ((IDatasheetSupport) component).applyModel(model);
      });
    } catch (Exception e) {
      LOG.warn("Could not apply datasheet to component", e);
      view.showMessage(APPLY_ERROR, ERROR, IView.ERROR_MESSAGE);
    } finally {
      notifyProjectModifiedIfNeeded(oldProject, "Edit Project", true, true);
      viewState.fireZoomChanged();
    }
  }

  @Override
  public ComponentType getNewComponentTypeSlot() {
    return instantiationManager.getComponentTypeSlot();
  }

  @Override
  public void setNewComponentTypeSlot(ComponentType componentType, Template template, String[] model, boolean forceInstatiate) {
    LOG.info(String.format("setNewComponentSlot(%s)", componentType == null ? null : componentType.getName()));    
    
    // record a test step if needed
    if (test != null) {
      Map<String, Object> params = new HashMap<String, Object>();
      params.put("componentType", componentType);
      params.put("template", template);
      params.put("forceInstatiate", forceInstatiate);
      test.addStep(DIYTest.SET_COMPONENT_SLOT, params);
    }    
    
    if (componentType != null && componentType.getInstanceClass() == null) {
      LOG.info("Cannot set new component type slot for type " + componentType.getName());
      setNewComponentTypeSlot(null, null, null, false);
      return;
    }

    if (controlPointMap != null) {
      controlPointMap.clear();
    }

    // try to find a default model or template if none is provided
    if (componentType != null && template == null && model == null) {
      model = variantManager.getDefaultModel(componentType);
      if (model == null) {
        String defaultTemplate = getDefaultVariant(componentType);
        List<Template> templates = getVariantsFor(componentType);
        if (templates != null && defaultTemplate != null) {
          for (Template t : templates) {
            if (t.getName().equals(defaultTemplate)) {
              template = t;
              break;
            }
          }
        }
      }
    }

    try {
      instantiationManager.setComponentTypeSlot(componentType, template, model, currentProject, forceInstatiate);

      if (forceInstatiate)
        updateSelection(instantiationManager.getComponentSlot());
      else if (componentType != null)
        updateSelection(EMPTY_SELECTION);

      messageDispatcher.dispatchMessage(EventType.REPAINT);
      // messageDispatcher.dispatchMessage(EventType.SELECTION_CHANGED,
      // selectedComponents);
      // messageDispatcher.dispatchMessage(EventType.SELECTION_SIZE_CHANGED,
      // calculateSelectionDimension());
      messageDispatcher.dispatchMessage(EventType.SLOT_CHANGED, instantiationManager.getComponentTypeSlot(),
          instantiationManager.getFirstControlPoint(), forceInstatiate);
    } catch (Exception e) {
      LOG.error("Could not set component type slot", e);
      view.showMessage(ERROR_SLOT, ERROR, IView.ERROR_MESSAGE);
    }
  }

  @SuppressWarnings("unchecked")
  @Override
  public void saveSelectedComponentAsVariant(String variantName) {
    LOG.info(String.format("saveSelectedComponentAsVariant(%s)", variantName));
    if (selectedComponents.size() != 1) {
      throw new RuntimeException("Can only save a single component as a variant at once.");
    }
    IDIYComponent<?> component = selectedComponents.iterator().next();
    ComponentType type =
        ComponentProcessor.getInstance().extractComponentTypeFrom(
            (Class<? extends IDIYComponent<?>>) component.getClass());
    Map<String, List<Template>> variantMap =
        (Map<String, List<Template>>) configManager.readObject(TEMPLATES_KEY, null);
    if (variantMap == null) {
      variantMap = new HashMap<String, List<Template>>();
    }
    String key = type.getInstanceClass().getCanonicalName();
    List<Template> variants = variantMap.get(key);
    if (variants == null) {
      variants = new ArrayList<Template>();
      variantMap.put(key, variants);
    }
    List<PropertyWrapper> properties = ComponentProcessor.getInstance().extractProperties(component.getClass());
    Map<String, Object> values = new HashMap<String, Object>();
    for (PropertyWrapper property : properties) {
//      if (property.getName().equalsIgnoreCase("name")) {
//        continue;
//      }
      try {
        property.readFrom(component);
        values.put(property.getName(), property.getValue());
      } catch (Exception e) {
      }
    }
    List<Point2D> points = new ArrayList<Point2D>();

    for (int i = 0; i < component.getControlPointCount(); i++) {
      Point2D oldP = component.getControlPoint(i);
      Point2D p = new Point2D.Double(oldP.getX(), oldP.getY());
      points.add(p);
    }
    double x = points.get(0).getX();
    double y = points.get(0).getY();
    for (Point2D point : points) {
      point.setLocation(point.getX() - x, point.getY() - y);
    }

    Template template = new Template(variantName, values, points);
    boolean exists = false;
    for (Template t : variants) {
      if (t.getName().equalsIgnoreCase(variantName)) {
        exists = true;
        break;
      }
    }

    if (exists) {
      int result =
          view.showConfirmDialog(VARIANT_EXISTS, SAVE_AS_VARIANT,
              IView.YES_NO_OPTION, IView.WARNING_MESSAGE);
      if (result != IView.YES_OPTION) {
        return;
      }
      // Delete the existing variant
      Iterator<Template> i = variants.iterator();
      while (i.hasNext()) {
        Template t = i.next();
        if (t.getName().equalsIgnoreCase(variantName)) {
          i.remove();
        }
      }
    }

    variants.add(template);

    if (System.getProperty("org.diylc.WriteStaticVariants", "false").equalsIgnoreCase("true")) {
      Map<String, List<Template>>  defaultVariantMap = new HashMap<String, List<Template>>();
      // unify default and user-variants
      for (Map.Entry<String, List<Template>> entry : variantMap.entrySet()) {
        if (defaultVariantMap.containsKey(entry.getKey())) {
          defaultVariantMap.get(entry.getKey()).addAll(entry.getValue());
        } else {
          defaultVariantMap.put(entry.getKey(), entry.getValue());
        }
      }
      try {
        BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(
            "pending-variants.xml"));
        XStream xStream = new XStream(new DomDriver());
        xStream.addPermission(AnyTypePermission.ANY);
        ProjectFileManager.xStreamSerializer.toXML(defaultVariantMap, out);
        out.close();
        // no more user variants
        configManager.writeValue(TEMPLATES_KEY, null);
        LOG.info("Saved default variants");
      } catch (IOException e) {
        LOG.error("Could not save default variants", e);
      }
    } else {
      configManager.writeValue(TEMPLATES_KEY, variantMap);
    }
  }
  
  @Override
  public List<Template> getVariantsFor(ComponentType type) {
    return variantManager.getVariantsFor(type);
  }

  @SuppressWarnings("unchecked")
  @Override
  public List<Template> getVariantsForSelection() {
    if (this.selectedComponents.isEmpty()) {
      throw new RuntimeException("No components selected");
    }
    ComponentType selectedType = null;
    Iterator<IDIYComponent<?>> iterator = this.selectedComponents.iterator();
    while (iterator.hasNext()) {
      ComponentType type =
          ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) iterator.next().getClass());
      if (selectedType == null)
        selectedType = type;
      else if (selectedType.getInstanceClass() != type.getInstanceClass())
        return null;
    }
    return getVariantsFor(selectedType);
  }
  
  @SuppressWarnings("unchecked")
  @Override
  public Collection<ComponentType> getSelectedComponentTypes() {
    return this.getSelectedComponents().stream()
        .map(component -> ComponentProcessor.getInstance().extractComponentTypeFrom(
              (Class<? extends IDIYComponent<?>>) component.getClass()))
        .distinct()
        .collect(Collectors.toList());
  }

  @Override
  public void applyVariantToSelection(Template template) {
    LOG.debug(String.format("applyTemplateToSelection(%s)", template.getName()));

    Project oldProject = currentProject.clone();

    for (IDIYComponent<?> component : this.selectedComponents) {
      try {
        areaIndex.invalidateComponent(component);
        // this.instantiationManager.loadComponentShapeFromTemplate(component, template);
        this.instantiationManager.fillWithDefaultProperties(component, template);
      } catch (Exception e) {
        LOG.warn("Could not apply templates to " + component.getName(), e);
      }
    }

    notifyProjectModifiedIfNeeded(oldProject, "Edit Selection", true, true);
  }
  
  @Override
  public void deleteVariant(ComponentType type, String templateName) {
    variantManager.deleteVariant(type, templateName);
  }

  @Override
  public void setDefaultVariant(ComponentType type, String templateName) {
    variantManager.setDefaultVariant(type, templateName);
  }

  @Override
  public void setDefaultModel(ComponentType type, String[] model) {
    variantManager.setDefaultModel(type, model);
  }

  @Override
  public boolean isDefaultModel(ComponentType type, String[] model) {
    return variantManager.isDefaultModel(type, model);
  }

  @Override
  public String getDefaultVariant(ComponentType type) {
    return variantManager.getDefaultVariant(type);
  }

  private Set<IDIYComponent<?>> getLockedComponents() {
    return groupAndLockIndex.getLockedComponents(currentProject);
  }
  
  @Override
  public void lockComponent(IDIYComponent<?> c, boolean locked) {
    LOG.debug(String.format("lockComponent(%s, %s)", c.getName(), locked));
    Project oldProject = currentProject.clone();
    try {
      if (locked) {
        currentProject.getLockedComponents().add(c);
        selectedComponents.remove(c);
      } else {
        currentProject.getLockedComponents().remove(c);        
      }
      groupAndLockIndex.invalidate();
    } finally {
      notifyProjectModifiedIfNeeded(oldProject, locked ? "Lock Component" : "Unlock Component", false, true);

      if (locked)
        updateSelection(selectedComponents);      
    }
  }

  private boolean isComponentLocked(IDIYComponent<?> component) {
    return GroupAndLockIndex.isLocked(currentProject, component);
  }
  
  private boolean isComponentLayerLocked(IDIYComponent<?> component) {
    return ComponentLayers.isLocked(currentProject.getLockedLayers(), component);
  }

  // the legacy trace layer stands for both trace layers
  private static void setLayerInSet(Set<Integer> layers, int layerId, boolean inSet) {
    int[] ids = layerId == LayerIds.LEGACY_TRACES
        ? new int[] {LayerIds.BOTTOM_TRACES, LayerIds.TOP_TRACES}
        : new int[] {layerId};
    for (int id : ids) {
      if (inSet) {
        layers.add(id);
      } else {
        layers.remove(id);
      }
    }
    LayerIds.syncLegacy(layers);
  }

  /**
   * Scales point from display base to actual base.
   * 
   * @param point
   * @return
   */
  private Point2D scalePoint(Point2D point) {
    Point2D p =
        point == null ? null : new Point2D.Double(point.getX() / viewState.getZoomLevel(),
            point.getY() / viewState.getZoomLevel());

    if (p != null && configManager.readBoolean(EXTRA_SPACE_KEY, true)) {
      double extraSpace = CanvasGeometry.getExtraSpace(currentProject);
      p.setLocation(p.getX() - extraSpace, p.getY() - extraSpace);      
    }
    return p;
  }

  // a component placed point by point stays in the mirror its first point went into
  private void updatePlacementMirror(Point2D scaledPoint) {
    if (instantiationManager.getFirstControlPoint() != null) {
      return;
    }
    List<IBoard> boards = UndersideMirror.findBoardsMirroredAt(currentProject, scaledPoint);
    placementMirrorBoard = boards.isEmpty() ? null : boards.get(0);
  }

  /**
   * @return the topmost board whose underside mirror shows a selectable component at the specified
   *         point, or null
   */
  private IBoard findMirrorBoardWithComponentAt(Point2D scaledPoint) {
    for (IBoard board : UndersideMirror.findBoardsMirroredAt(currentProject, scaledPoint)) {
      List<IDIYComponent<?>> components =
          areaIndex.findMirroredComponentsAt(scaledPoint, currentProject, board);
      removeUnselectable(components, false);
      if (!components.isEmpty()) {
        return board;
      }
    }
    return null;
  }
  
  @Override
  public List<String> getBlockNames() {
    return buildingBlockManager.getBlockNames();
  }

  @Override
  public String findBlockName(String blockName) {
    return buildingBlockManager.findBlockName(blockName);
  }

  @Override
  public String getBlockFileName(String blockName) {
    return buildingBlockManager.getBlockFile(blockName).getAbsolutePath();
  }

  @Override
  public void saveSelectionAsBlock(String blockName, BlockInstantiationMode mode)
      throws IOException {
    buildingBlockManager.saveSelectionAsBlock(blockName, mode, this.getSelectedComponents(),
        this.currentProject.getComponents());
    // a block just saved counts as used, so the save dialog offers it next time; the file name
    // can differ from what was typed, as in Fuzz-Drive for Fuzz/Drive
    String savedName = buildingBlockManager.findBlockName(blockName);
    if (savedName != null) {
      InstantiationManager.addToRecentComponents(IBlockProcessor.BLOCK_PREFIX + savedName);
    }
  }

  @Override
  public BlockInstantiationMode getBlockMode(String blockName) throws InvalidBlockException {
    return buildingBlockManager.getBlockMode(blockName);
  }

  @Override
  public void setBlockMode(String blockName, BlockInstantiationMode mode) throws IOException {
    buildingBlockManager.setBlockMode(blockName, mode);
  }

  @Override
  public void loadBlock(String blockName) throws InvalidBlockException {
    loadBlock(blockName, buildingBlockManager.getBlockMode(blockName));
  }

  @Override
  public void loadBlock(String blockName, BlockInstantiationMode mode) throws InvalidBlockException {
    List<IDIYComponent<?>> components =
        buildingBlockManager.loadBlock(blockName, currentProject.getComponents(), mode);
    // separate components are left ungrouped, as the user almost always takes them apart, and a
    // composite is a single, already-assembled component
    pasteComponents(new ComponentTransferable(components, blockName), false, true);
    // record the block in the recently used list, alongside component classes
    InstantiationManager.addToRecentComponents(IBlockProcessor.BLOCK_PREFIX + blockName);
  }

  @Override
  public void deleteBlock(String blockName) {
    buildingBlockManager.deleteBlock(blockName);
  }

  @Override
  public double getExtraSpace() {
    if (!configManager.readBoolean(EXTRA_SPACE_KEY, true))
      return 0;

    double extraSpace = CanvasGeometry.getExtraSpace(currentProject);
    boolean metric = configManager.readBoolean(Presenter.METRIC_KEY, true);

    extraSpace /= Constants.PIXELS_PER_INCH;

    if (metric)
      extraSpace *= SizeUnit.in.getFactor() / SizeUnit.cm.getFactor();

    return extraSpace;
  }

  @Override
  public int importVariants(String fileName) throws IOException {
    return variantManager.importVariants(fileName);
  }
  
  @Override
  public int importBlocks(String fileName) throws IOException {
    return buildingBlockManager.importBlocks(fileName);
  }

  @Override
  public void exportBlocks(List<String> blockNames, String owner, String fileName)
      throws IOException {
    buildingBlockManager.exportBlocks(blockNames, owner, fileName);
  }

  @Override
  public List<Netlist> extractNetlists(boolean includeSwitches) throws NetlistException {
    List<ContinuityArea> continuityAreas = continuityModel.getContinuityAreas(currentProject);
    
    return NetlistBuilder.extractNetlists(includeSwitches, currentProject, continuityAreas);
  }

  @Override
  public List<INetlistAnalyzer> getNetlistAnalyzers() {
    try {
      List<INetlistAnalyzer> result = ReflectionUtils.getIndexedInstances(INetlistAnalyzer.class);

      result.sort(new Comparator<INetlistAnalyzer>() {

        @Override
        public int compare(INetlistAnalyzer o1, INetlistAnalyzer o2) {
          return o1.getName().compareToIgnoreCase(o2.getName());
        }
      });

      return result;
    } catch (Exception e) {
      LOG.error("Could not load INetlistSummarizer implementations", e);
      return null;
    }
  }
  
  @Override
  public List<INetlistParser> getNetlistParserDefinitions() {
    return ReflectionUtils.getNetlistParserDefinitions();
  }
  
  // Test stuff
  
  @Override
  public void startRecording(String name) {
    test = new DIYTest(name);
  }
  
  @Override
  public DIYTest stopRecording() {
    DIYTest res = test;
    test = null;
    return res;
  }
  
  @Override
  public void addValidation(Map<String, Object> params) {   
    if (test != null)
      test.addStep(DIYTest.VALIDATION, params);
  }
  
  @Override
  public Snapshot createTestSnapshot() {
    // first, because reading continuity records the areas no canvas has drawn yet
    Set<ContinuityArea> continuityAreas =
        new HashSet<ContinuityArea>(continuityModel.getContinuityAreas(currentProject));
    Map<IDIYComponent<?>, ComponentArea> areas = new HashMap<IDIYComponent<?>, ComponentArea>();
    for (IDIYComponent<?> c : currentProject.getComponents()) {
      ComponentArea componentArea = areaIndex.getComponentArea(c);
      areas.put(c, componentArea);
    }
    return new Snapshot(currentProject.clone(),
        new HashSet<IDIYComponent<?>>(selectedComponents), areas, continuityAreas);
  }
  
  @Override
  public List<Area> checkContinuityAreaProximity(Size threshold) {
    return continuityModel.getContinuityAreaProximity(currentProject,
        (float) threshold.convertToPixels());    
  }

  @Override
  public OperationMode getOperationMode() {
    return operationMode;
  }

  @Override
  public void setOperationMode(OperationMode operationMode) {
    this.operationMode = operationMode;
    continuityModel.clear();
    if (OperationMode.HIGHLIGHT_CONNECTED_AREAS == operationMode) {
      areaIndex.clear();
    }
    messageDispatcher.dispatchMessage(EventType.REPAINT);
    messageDispatcher.dispatchMessage(EventType.STATUS_MESSAGE_CHANGED);
  }

  private CloudService cloudService;

  @Override
  public CloudService getCloudService() {
    if (cloudService == null) {
      cloudService = new CloudService(this);
    }
    return cloudService;
  }

  private ChatbotService chatbotService;

  @Override
  public ChatbotService getChatbotService() {
    if (chatbotService == null) {
      chatbotService = new ChatbotService(this);
    }
    return chatbotService;
  }

  private CompareService compareService;

  @Override
  public CompareService getCompareService() {
    if (compareService == null) {
      compareService = new CompareService(this);
    }
    return compareService;
  }

  @Override
  public MessageDispatcher<EventType> getMessageDispatcher() {
    return messageDispatcher;
  }

  @Override
  public ComponentAreaIndex getComponentAreaIndex() {
    return areaIndex;
  }

  @Override
  public ContinuityModel getContinuityModel() {
    return continuityModel;
  }
  
  @Override
  public Set<ComponentGroup> getComponentGroups() {
    return currentProject.getGroupsEx();
  }

  private enum AxisLock {
    HORIZONTAL, VERTICAL
  }
}
