/*
 * 
 * DIY Layout Creator (DIYLC). Copyright (c) 2009-2025 held jointly by the individual authors.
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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.log4j.Logger;

import org.diylc.common.*;
import org.diylc.core.*;
import org.diylc.filter.IComponentFilter;
import org.diylc.filter.IMirroringFilter;
import org.diylc.utils.Constants;

/**
 * Paints a {@link Project} on a {@link Graphics2D}. Given a {@link ComponentAreaIndex}, as the
 * canvas's renderer is, it records where each component is drawn while it paints and shows the
 * canvas overlays of {@link ContinuityModel}; without one, as for exports, it only paints.
 * 
 * @author Branislav Stojkovic
 */
public class ProjectRenderer {

  private static final Logger LOG = Logger.getLogger(ProjectRenderer.class);
  public static Percentage FAR_SIDE_ALPHA = new Percentage(55);

  public static int CONTROL_POINT_SIZE = 7;


  private static boolean SHADE_EXTRA_SPACE = true;

  // absorbs antialiasing and the whole-pixel placement of cached images around the drawn bounds
  private static final double OFF_SCREEN_MARGIN = 4;

  public static String DEBUG_COMPONENT_AREAS = "org.diylc.debugComponentAreas";
  public static String DEBUG_CONTINUITY_AREAS = "org.diylc.debugContinuityAreas";

  public static Color CONTROL_POINT_COLOR = Color.blue;
  public static Color SELECTED_CONTROL_POINT_COLOR = Color.green;


  // null for a manager that draws exports, which record nothing and show no canvas overlays
  private final ComponentAreaIndex areaIndex;
  private final ContinuityModel continuityModel;

  private Composite slotComposite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f);
  private Composite lockedComposite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f);
  private List<IDIYComponent<?>> failedComponents = new ArrayList<IDIYComponent<?>>();

  private boolean debugComponentAreas;
  private boolean debugContinuityAreas;

  // rendering stats
  private Map<String, Counter> renderStatsByType = new HashMap<String, Counter>();
  private long lastStatsReportedTime = System.currentTimeMillis();
  private long statReportFrequencyMs = 1000 * 60;
  private Counter totalStats = new Counter();

  // the board whose underside mirror the component in the slot is being placed through
  private IBoard slotMirrorBoard = null;

  public ProjectRenderer(ComponentAreaIndex areaIndex, ContinuityModel continuityModel) {
    super();
    this.areaIndex = areaIndex;
    this.continuityModel = continuityModel;
    String debugComponentAreasStr = System.getProperty(DEBUG_COMPONENT_AREAS);
    debugComponentAreas =
        debugComponentAreasStr != null && debugComponentAreasStr.equalsIgnoreCase("true");

    String debugContinuityAreasStr = System.getProperty(DEBUG_CONTINUITY_AREAS);
    debugContinuityAreas =
        debugContinuityAreasStr != null && debugContinuityAreasStr.equalsIgnoreCase("true");
  }

  /**
   * Paints the project onto the canvas and returns the list of components that failed to draw.
   * 
   * @param g2d
   * @param project
   * @param drawOptions
   * @param settings
   * @param filter
   * @param selectionRect
   * @param selectedComponents
   * @param lockedComponents
   * @param groupedComponents
   * @param controlPointSlot
   * @param componentSlot
   * @param dragInProgress
   * @param movingComponents components whose control points the current drag moves, including
   *        those stuck to the dragged ones; they are drawn directly instead of through the cache,
   *        because they change on every frame
   * @param externalZoom
   * @param scaleFactor 
   * @param visibleRect
   * @return
   */
  public List<IDIYComponent<?>> drawProject(Graphics2D g2d, Project project,
      Set<DrawOption> drawOptions, RenderSettings settings, IComponentFilter filter,
      Rectangle selectionRect,
      Collection<IDIYComponent<?>> selectedComponents, Set<IDIYComponent<?>> lockedComponents,
      Set<IDIYComponent<?>> groupedComponents, List<Point2D> controlPointSlot,
      List<IDIYComponent<?>> componentSlot, boolean dragInProgress,
      Collection<IDIYComponent<?>> movingComponents, Double externalZoom, Double scaleFactor,
      Rectangle2D visibleRect) {
    long totalStartTime = System.nanoTime();
    failedComponents.clear();
    if (project == null) {
      return failedComponents;
    }

    double zoom = 1d;
    if (drawOptions.contains(DrawOption.ZOOM)) {
      zoom = settings.zoomLevel();
    } else {
      zoom = 1 / Constants.PIXEL_SIZE;
    }

    if (externalZoom != null)
      zoom *= externalZoom;

    G2DWrapper g2dWrapper = new G2DWrapper(g2d, zoom, drawOptions);
    Theme drawingTheme =
        drawOptions.contains(DrawOption.LIGHT_THEME) ? Constants.DEFAULT_THEME : settings.theme();
    DrawingContext context = new DrawingContext(project, drawingTheme,
        drawOptions.contains(DrawOption.OUTLINE_MODE),
        settings.hiQuality(), settings.metric(), g2dWrapper);

    configureRenderingHints(g2d, drawOptions, settings.hiQuality());

    // group components with the boards whose underside mirror shows them
    Map<IDIYComponent<?>, Set<IBoard>> componentBoardMap = new HashMap<IDIYComponent<?>, Set<IBoard>>();
    List<IBoard> mirroringBoards = UndersideMirror.getMirroringBoards(project);
    for (IBoard board : mirroringBoards) {
      for (IDIYComponent<?> c : project.getComponents()) {
        if (c != board && UndersideMirror.isMirrored(board, c)) {
          componentBoardMap.computeIfAbsent(c, key -> new HashSet<IBoard>()).add(board);
        }
      }
    }

    // AffineTransform initialTx = g2d.getTransform();
    Dimension canvasDimension = CanvasGeometry.getCanvasDimensions(project, zoom,
        drawOptions.contains(DrawOption.EXTRA_SPACE));

    g2dWrapper.setColor(drawingTheme.getBgColor());
    g2dWrapper.fillRect(0, 0, canvasDimension.width, canvasDimension.height);
    Rectangle canvasRect = new Rectangle(new Point(0, 0), canvasDimension);
    g2d.clip(canvasRect);
    Shape canvasDeviceClip = g2d.getTransform().createTransformedShape(canvasRect);

    Rectangle2D extraSpaceRect = new Rectangle2D.Double();
    AffineTransform extraSpaceTx = new AffineTransform();

    // calculate size to be rendered
    double extraSpace = CanvasGeometry.getExtraSpace(project) * zoom;

    drawGridAndExtraSpace(project, g2d, zoom, extraSpace, canvasDimension, visibleRect,
        drawOptions, drawingTheme, extraSpaceRect, extraSpaceTx);

    // apply zoom
    if (Math.abs(1.0 - zoom) > 1e-4) {
      g2dWrapper.scale(zoom, zoom);
      if (visibleRect != null)
        visibleRect.setRect(visibleRect.getX() / zoom, visibleRect.getY() / zoom,
            visibleRect.getWidth() / zoom, visibleRect.getHeight() / zoom);
    }

    // components skip drawing themselves when the clip leaves them out, so a component whose
    // areas are recorded is drawn against the whole canvas rather than the visible part of it;
    // otherwise a trace cut scrolled out of view would not cut anything
    Shape recordingClip = toUserSpace(g2d, canvasDeviceClip);

    // Composite mainComposite = g2d.getComposite();
    // Composite alphaComposite =
    // AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f);

    // g2dWrapper.resetTx();

    // put components and their states in a map
    Map<IDIYComponent<?>, ComponentState> componentStateMap = new HashMap<IDIYComponent<?>, ComponentState>();
    List<ComponentForRender> componentForRenderList = new ArrayList<ComponentForRender>();
    for (int i = 0; i < project.getComponents().size(); i++) {
      IDIYComponent<?> component = project.getComponents().get(i);      
      ComponentState state = ComponentState.NORMAL;
      if (drawOptions.contains(DrawOption.SELECTION) && selectedComponents.contains(component)) {
        if (dragInProgress) {
          state = ComponentState.DRAGGING;
        } else {
          state = ComponentState.SELECTED;
        }
      }
      componentStateMap.put(component, state);
      if (!movingComponents.contains(component)) {
        componentForRenderList.add(new ComponentForRender(component, state, i));
      }
    }

    // give the cache a chance to prepare all the components in multiple threads
    if (drawOptions.contains(DrawOption.ENABLE_CACHING)) {
      DrawingCache.Instance.bulkPrepare(componentForRenderList, g2dWrapper, context, zoom,
          scaleFactor, drawOptions);
    }

    for (int i = 0; i < project.getComponents().size(); i++) {
      IDIYComponent<?> component = project.getComponents().get(i);
      
      // Do not draw the component if it's filtered out.
      if (filter != null && !filter.testComponent(component)) {
        continue;
      }
      ComponentState state = componentStateMap.get(component);
      // Do not track the area if component is not invalidated and was
      // drawn in the same state.
      boolean trackArea = areaIndex != null && areaIndex.needsRecording(component, state);
      // areas are only recorded while drawing, so a component is drawn regardless of visibility
      // until they are
      boolean offScreen = !trackArea && isOffScreen(component, visibleRect);

      synchronized (this) {
        g2dWrapper.startedDrawingComponent(i);
        Shape visibleClip = null;
        if (!trackArea) {
          g2dWrapper.stopTracking();
        } else {
          g2dWrapper.startRecordingDrawnBounds();
          if (recordingClip != null) {
            visibleClip = g2d.getClip();
            g2d.setClip(recordingClip);
          }
        }
        Composite oldComposite = g2d.getComposite();
        Font oldFont = g2d.getFont();
        // Draw locked components in a new composite.
        if (lockedComponents.contains(component) && drawOptions.contains(DrawOption.LOCKED_ALPHA)) {
          g2d.setComposite(lockedComposite);
        }
        // after the locked composite, which is set on the canvas and would replace the fade
        g2dWrapper.setUndeclaredSide(IBoardSideComponent.sideOf(component));
        AffineTransform mirrorTx = filter instanceof IMirroringFilter mirroringFilter
            ? mirroringFilter.getMirror(component) : null;
        // copying the transform costs an allocation, which only a mirrored component needs
        AffineTransform unmirroredTx = mirrorTx == null ? null : g2dWrapper.getTransform();
        if (mirrorTx != null) {
          g2dWrapper.setMirrorDirection(G2DWrapper.MirrorDirection.HORIZONTAL);
          g2dWrapper.transform(mirrorTx);
        }
        // Draw the component through the g2dWrapper.
        long componentStart = System.nanoTime();
        try {
          if (!offScreen) {
            drawComponent(context, drawOptions, scaleFactor, visibleRect, component, g2dWrapper,
                state, zoom, i, !movingComponents.contains(component));

            if (g2dWrapper.isTrackingContinuityArea()) {
              LOG.info("Component " + component.getName() + " of type "
                  + component.getClass().getName() + " did not stop tracking continuity area.");
            }
          }
        } catch (Exception e) {
          LOG.error("Error drawing " + component.getName(), e);
          failedComponents.add(component);
        } finally {
          if (mirrorTx != null) {
            g2dWrapper.setTransform(unmirroredTx);
            g2dWrapper.setMirrorDirection(G2DWrapper.MirrorDirection.NONE);
          }
          // just in case, stop all tracking
          g2dWrapper.stopTrackingContinuityArea();
          g2dWrapper.stopTracking();
          // revert composite
          g2d.setComposite(oldComposite);
          g2d.setFont(oldFont);
          // record render stats
          if (!offScreen) {
            String key =
                component.getClass().getCanonicalName().replace("org.diylc.components.", "");
            renderStatsByType.computeIfAbsent(key, k -> new Counter())
                .add(System.nanoTime() - componentStart);
          }
        }
        ComponentArea area = g2dWrapper.finishedDrawingComponent();
        g2dWrapper.setUndeclaredSide(PCBLayer._2);
        // after finishedDrawingComponent, which reverts the transform the clip was taken in
        if (visibleClip != null) {
          g2d.setClip(visibleClip);
        }
        if (trackArea) {
          areaIndex.record(component, state, area != null && area.hasOutline() ? area : null);
        }

        try {
          // Mirror components that belong to boards that need to be mirrored
          if (componentBoardMap.containsKey(component)) {
            Set<IBoard> boards = componentBoardMap.get(component);
            for (IBoard board : boards) {
              drawMirroredComponent(context, board, component, g2dWrapper, state);
            }
          }

          // if a component itself is a board that needs to be mirrored, do it
          if (component instanceof IBoard) {
            IBoard board = (IBoard) component;
            if (board.getUndersideDisplay() != null && board.getUndersideDisplay() != BoardUndersideDisplay.NONE) {
              drawMirroredComponent(context, board, component, g2dWrapper, state);
            }
          }
        } finally {
          // revert composite
          g2d.setComposite(oldComposite);
          g2d.setFont(oldFont);
        }
      }
    }

    // Draw control points.
    if (drawOptions.contains(DrawOption.CONTROL_POINTS)) {
      // Draw unselected points first to make sure they are below.
      if (dragInProgress || drawOptions.contains(DrawOption.OUTLINE_MODE)) {
        for (IDIYComponent<?> component : project.getComponents()) {
          for (int i = 0; i < component.getControlPointCount(); i++) {
            if (lockedComponents.contains(component))
              continue;
            VisibilityPolicy visibilityPolicy = component.getControlPointVisibilityPolicy(i);
            if ((groupedComponents.contains(component)
                && (visibilityPolicy == VisibilityPolicy.ALWAYS
                    || (selectedComponents.contains(component)
                        && visibilityPolicy == VisibilityPolicy.WHEN_SELECTED))
                || (!groupedComponents.contains(component)
                    && !selectedComponents.contains(component)
                    && component.getControlPointVisibilityPolicy(i) == VisibilityPolicy.ALWAYS))) {
              fillControlPoint(g2dWrapper, component.getControlPoint(i), CONTROL_POINT_SIZE - 2,
                  CONTROL_POINT_COLOR);
            }
          }
        }
      }
      // Then draw the selected ones.
      for (IDIYComponent<?> component : selectedComponents) {
        for (int i = 0; i < component.getControlPointCount(); i++) {
          if (!groupedComponents.contains(component)
              && (component.getControlPointVisibilityPolicy(i) == VisibilityPolicy.WHEN_SELECTED
                  || component.getControlPointVisibilityPolicy(i) == VisibilityPolicy.ALWAYS)) {

            Point2D controlPoint = component.getControlPoint(i);
            drawSelectedControlPoint(g2dWrapper, controlPoint);
            // the part can be selected through its mirrored copy, which then shows its points too
            for (IBoard board : mirroringBoards) {
              if (UndersideMirror.isMirrored(board, component)) {
                drawSelectedControlPoint(g2dWrapper,
                    UndersideMirror.createTransform(board).transform(controlPoint, null));
              }
            }
          }
        }
      }
    }

    // a component being placed through an underside mirror is shown there, under the cursor
    AffineTransform slotTx =
        slotMirrorBoard == null ? null : UndersideMirror.createTransform(slotMirrorBoard);

    // Draw component slot in a separate composite.
    if (componentSlot != null) {
      for (IDIYComponent<?> component : componentSlot) {
        // each component gets its own start/finish pair so that a transform, stroke or font it
        // leaves behind (e.g. a rotated Label) is reverted before the next one is drawn
        g2dWrapper.startedDrawingComponent(project.getComponents().size());
        g2dWrapper.setComposite(slotComposite);
        if (slotTx != null) {
          viewThroughMirror(g2dWrapper, slotMirrorBoard, slotTx, component);
        }
        try {
          component.draw(g2dWrapper, ComponentState.NORMAL, context);
        } catch (Exception e) {
          LOG.error("Error drawing " + component.getName(), e);
          failedComponents.add(component);
        } finally {
          if (slotTx != null) {
            stopViewingThroughMirror(g2dWrapper);
          }
          g2dWrapper.finishedDrawingComponent();
        }
      }
    }

    // Draw control points of the component in the slot.
    if (controlPointSlot != null) {
      for (Point2D slotPoint : controlPointSlot) {
        Point2D point =
            slotTx == null || slotPoint == null ? slotPoint : slotTx.transform(slotPoint, null);
        if (point != null) {
          drawSelectedControlPoint(g2dWrapper, point);
        }
      }
    }

    // Go back to the original transformation and zoom in to draw the
    // selection rectangle and other similar elements.
    // g2d.setTransform(initialTx);
    // if ((drawOptions.contains(DrawOption.ZOOM)) && (Math.abs(1.0 -
    // zoomLevel) > 1e-4)) {
    // g2d.scale(zoomLevel, zoomLevel);
    // }

    // At the end draw selection rectangle if needed.
    if (drawOptions.contains(DrawOption.SELECTION) && (selectionRect != null)) {
      g2d.setColor(Color.white);
      g2d.draw(selectionRect);
      g2d.setColor(Color.black);
      g2d.setStroke(Constants.DASHED_STROKE);
      g2d.draw(selectionRect);
    }

    // Draw component area for test
    if (debugComponentAreas && areaIndex != null) {
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
      g2d.setColor(Color.red);
      for (ComponentArea area : areaIndex.getAreas()) {
        g2d.draw(area.getOutlineArea());
      }
    }

    // Draw continuity area for test
    if (debugContinuityAreas && areaIndex != null) {
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
      g2d.setColor(Color.green);
      for (ComponentArea area : areaIndex.getAreas()) {
        for (Area a : area.getContinuityPositiveAreas())
          g2d.draw(a);
      }
      g2d.setColor(Color.blue);
      for (ComponentArea area : areaIndex.getAreas()) {
        for (Area a : area.getContinuityNegativeAreas())
          g2d.draw(a);
      }
    }

    List<Area> proximityMarkers =
        continuityModel == null ? null : continuityModel.getProximityMarkers();
    if (proximityMarkers != null) {
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(2));
      g2d.setColor(Color.red);
      for (Shape s : proximityMarkers)
        g2d.draw(s);
    }

    List<Area> highlightedAreas =
        continuityModel == null ? null : continuityModel.getHighlightedAreas();
    if (highlightedAreas != null) {
      Composite oldComposite = g2d.getComposite();
      g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
      g2d.setColor(Color.green);
      for (Area a : highlightedAreas)
        g2d.fill(a);
      g2d.setComposite(oldComposite);
    }

    // shade extra space
    if (drawOptions.contains(DrawOption.EXTRA_SPACE) && SHADE_EXTRA_SPACE && extraSpaceRect != null) {
      Area extraSpaceArea = new Area(
          new Rectangle2D.Double(0, 0, canvasDimension.getWidth(), canvasDimension.getHeight()));
      extraSpaceArea.subtract(new Area(extraSpaceRect));
      g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.05f));
      g2d.setTransform(extraSpaceTx);
      g2d.setColor(drawingTheme.getOutlineColor());
      g2d.fill(extraSpaceArea);
    }

    long totalEndTime = System.nanoTime();

    totalStats.add(totalEndTime - totalStartTime);

    logStats();

    return failedComponents;
  }

  private static void drawSelectedControlPoint(G2DWrapper g2dWrapper, Point2D controlPoint) {
    fillControlPoint(g2dWrapper, controlPoint, CONTROL_POINT_SIZE,
        SELECTED_CONTROL_POINT_COLOR.darker());
    fillControlPoint(g2dWrapper, controlPoint, CONTROL_POINT_SIZE - 2,
        SELECTED_CONTROL_POINT_COLOR);
  }

  // not fillOval, whose whole coordinates cannot center an odd size on a point, nor follow a point
  // that is off the pixel grid, and zooming in magnifies the error
  private static void fillControlPoint(G2DWrapper g2dWrapper, Point2D controlPoint, int size,
      Color color) {
    g2dWrapper.setColor(color);
    g2dWrapper.fill(new Ellipse2D.Double(controlPoint.getX() - size / 2d,
        controlPoint.getY() - size / 2d, size, size));
  }

  private static void drawMirroredComponent(DrawingContext context, IBoard board,
      IDIYComponent<?> component, G2DWrapper g2dWrapper, ComponentState state) {
    AffineTransform mirrorTx = UndersideMirror.createTransform(board);
    if (mirrorTx == null) {
      return;
    }

    AffineTransform oldTx = g2dWrapper.getTransform();
    Composite oldComposite = g2dWrapper.getComposite();
    try {
      viewThroughMirror(g2dWrapper, board, mirrorTx, component);
      component.draw(g2dWrapper, state, context);
    } catch (Exception e) {
      LOG.error("Error drawing mirrored " + component.getName(), e);
    } finally {
      stopViewingThroughMirror(g2dWrapper);
      g2dWrapper.setTransform(oldTx);
      g2dWrapper.setComposite(oldComposite);
    }
  }

  /**
   * Sets the wrapper up to draw the component into the board's underside mirror: reflected, with
   * text kept readable, and seen from the bottom.
   */
  private static void viewThroughMirror(G2DWrapper g2dWrapper, IBoard board,
      AffineTransform mirrorTx, IDIYComponent<?> component) {
    g2dWrapper.setMirrorDirection(UndersideMirror.getMirrorDirection(board));
    g2dWrapper.transform(mirrorTx);
    // the mirror is the copper side, so copper and the parts mounted on it are drawn solid and
    // the component side faded
    g2dWrapper.setViewedSide(PCBLayer._1, Boolean.TRUE.equals(board.getUndersideTransparency()),
        component instanceof IBoard ? PCBLayer._1 : IBoardSideComponent.sideOf(component));
  }

  private static void stopViewingThroughMirror(G2DWrapper g2dWrapper) {
    g2dWrapper.setMirrorDirection(G2DWrapper.MirrorDirection.NONE);
    g2dWrapper.stopDrawingSide();
    g2dWrapper.resetViewedSide();
  }

  private static void drawComponent(DrawingContext context, Set<DrawOption> drawOptions,
      Double scaleFactor, Rectangle2D visibleRect, IDIYComponent<?> component,
      G2DWrapper g2dWrapper, ComponentState state, double zoom, int i, boolean cacheable) {
    if (cacheable && drawOptions.contains(DrawOption.ENABLE_CACHING)) {
      DrawingCache.Instance.draw(component, g2dWrapper, state, context, zoom, scaleFactor, i,
          visibleRect, drawOptions);
    } else {
      component.draw(g2dWrapper, state, context);
    }
  }

  private boolean isOffScreen(IDIYComponent<?> component, Rectangle2D visibleRect) {
    if (visibleRect == null || areaIndex == null) {
      return false;
    }
    ComponentArea area = areaIndex.getComponentArea(component);
    if (area == null || area.getDrawnBounds() == null) {
      return false;
    }
    Rectangle2D bounds = area.getDrawnBounds();
    return !visibleRect.intersects(bounds.getX() - OFF_SCREEN_MARGIN,
        bounds.getY() - OFF_SCREEN_MARGIN, bounds.getWidth() + 2 * OFF_SCREEN_MARGIN,
        bounds.getHeight() + 2 * OFF_SCREEN_MARGIN);
  }

  /**
   * @return the specified device-space shape in the current user space of the graphics, or null
   *         when its transform cannot be inverted
   */
  private static Shape toUserSpace(Graphics2D g2d, Shape deviceShape) {
    try {
      return g2d.getTransform().createInverse().createTransformedShape(deviceShape);
    } catch (NoninvertibleTransformException e) {
      return null;
    }
  }

  private void configureRenderingHints(Graphics2D g2d, Set<DrawOption> drawOptions,
      boolean hiQuality) {
    if (drawOptions.contains(DrawOption.ANTIALIASING)) {
      g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
          RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    } else {
      g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
      g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
          RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
    }
    if (hiQuality) {
      g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,
          RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
      g2d.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING,
          RenderingHints.VALUE_COLOR_RENDER_QUALITY);
      g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g2d.setRenderingHint(RenderingHints.KEY_DITHERING, RenderingHints.VALUE_DITHER_ENABLE);
      g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
          RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      // g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,
      // RenderingHints.VALUE_STROKE_PURE);
    } else {
      g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,
          RenderingHints.VALUE_ALPHA_INTERPOLATION_SPEED);
      g2d.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING,
          RenderingHints.VALUE_COLOR_RENDER_SPEED);
      g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
      g2d.setRenderingHint(RenderingHints.KEY_DITHERING, RenderingHints.VALUE_DITHER_DISABLE);
      g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
          RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
    }
    g2d.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
        RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
  }

  private void drawGridAndExtraSpace(Project project, Graphics2D g2dIn, double zoom,
      double extraSpace, Dimension canvasDimension, Rectangle2D visibleRect,
      Set<DrawOption> drawOptions, Theme drawingTheme, Rectangle2D extraSpaceRect,
      AffineTransform extraSpaceTx) {

    Dimension innerCanvasDimension = CanvasGeometry.getCanvasDimensions(project, zoom, false);

    if (drawOptions.contains(DrawOption.GRID)) {
      GridRenderer.draw(g2dIn, project, drawingTheme, zoom, extraSpace, canvasDimension,
          innerCanvasDimension, visibleRect);
    }

    // manage extra space
    if (drawOptions.contains(DrawOption.EXTRA_SPACE)) {
      float borderThickness = (float) (3f * (zoom > 1 ? 1 : zoom));
      g2dIn.setStroke(ObjectCache.getInstance().fetchStroke(borderThickness,
          new float[] {borderThickness * 4, borderThickness * 4,}, 0, BasicStroke.CAP_BUTT));
      g2dIn.setColor(drawingTheme.getOutlineColor());
      extraSpaceRect.setRect(new Rectangle2D.Double(extraSpace, extraSpace,
          innerCanvasDimension.getWidth(), innerCanvasDimension.getHeight()));
      g2dIn.draw(extraSpaceRect);
      extraSpaceTx.setTransform(g2dIn.getTransform());

      // translate to the new (0, 0)
      g2dIn.transform(AffineTransform.getTranslateInstance(extraSpace, extraSpace));
      if (visibleRect != null)
        visibleRect.setRect(visibleRect.getX() - extraSpace, visibleRect.getY() - extraSpace,
            visibleRect.getWidth(), visibleRect.getHeight());
    }
  }

  public void logStats() {
    // log render time stats periodically
    if (System.currentTimeMillis() - lastStatsReportedTime > statReportFrequencyMs) {
      lastStatsReportedTime = System.currentTimeMillis();
      String mapAsString = renderStatsByType.entrySet().stream()
          .sorted(
              (e1, e2) -> -Long.compare(e1.getValue().getNanoTime(), e2.getValue().getNanoTime()))
          .map(e -> e.toString()).collect(Collectors.joining("; ", "{", "}"));
      LOG.debug("Render stats: " + mapAsString);
      LOG.debug("Page stats: " + totalStats.toAvgString());
      DrawingCache.Instance.logStats();
    }
  }

  /**
   * Sets the board whose underside mirror the component being placed is drawn through, or null to
   * draw it in the main view.
   * 
   * @param slotMirrorBoard
   */
  public void setSlotMirrorBoard(IBoard slotMirrorBoard) {
    this.slotMirrorBoard = slotMirrorBoard;
  }
}
