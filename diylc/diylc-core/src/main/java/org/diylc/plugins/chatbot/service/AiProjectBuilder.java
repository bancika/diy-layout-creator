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
package org.diylc.plugins.chatbot.service;

import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.apache.log4j.Logger;
import org.diylc.common.ComponentType;
import org.diylc.common.PropertyWrapper;
import org.diylc.core.IConnective;
import org.diylc.core.IContinuity;
import org.diylc.core.IDIYComponent;
import org.diylc.core.ISwitch;
import org.diylc.core.Project;
import org.diylc.core.measures.AbstractMeasure;
import org.diylc.netlist.Group;
import org.diylc.netlist.Netlist;
import org.diylc.netlist.NetlistBuilder;
import org.diylc.netlist.NetlistException;
import org.diylc.netlist.Node;
import org.diylc.plugins.chatbot.model.*;
import org.diylc.presenter.ComponentProcessor;
import org.diylc.presenter.Connection;
import org.diylc.presenter.ContinuityArea;

public class AiProjectBuilder {

  public static final String ID_SEPARATOR = "#";
  private static final int MIN_ID_SUFFIX_LENGTH = 4;

  /**
   * @param drawnBounds the outline each component was last drawn with, or null for one that has not
   *        been drawn
   * @param selection components the user has selected
   */
  public static AiProject build(Project project, List<ContinuityArea> continuityAreas,
      Function<IDIYComponent<?>, Rectangle2D> drawnBounds,
      Collection<IDIYComponent<?>> selection) {

    Map<String, String> metadata = getMetadata(project);
    List<String> tags = getTags(project);

    Map<IDIYComponent<?>, String> ids = assignIds(project.getComponents());

    Set<Node> wireEnds = getWireEnds(project);
    Map<Node, String> wireEndNets = new HashMap<>();
    Map<String, Set<String>> nets = getNets(project, continuityAreas, ids, wireEnds, wireEndNets);
    Map<Node, List<String>> contacts =
        getConnectivityContacts(project, continuityAreas, ids, wireEnds, wireEndNets);

    double gridSpacingPx = project.getGridSpacing().convertToPixels();
    List<AiComponent> components = project.getComponents().stream()
        .map(c -> mapComponent(c, ids.get(c), gridSpacingPx, contacts, wireEndNets,
            drawnBounds.apply(c)))
        .toList();

    Set<IDIYComponent<?>> selected = new HashSet<>(selection);
    List<String> selectedIds = project.getComponents().stream()
        .filter(selected::contains)
        .map(ids::get)
        .toList();

    List<AiSwitch> switches =
        project.getComponents().stream()
            .filter(x -> x instanceof ISwitch)
            .map(x -> (ISwitch) x)
            .map(sw -> mapSwitch(sw, ids)).toList();

    return new AiProject(metadata, tags, selectedIds.isEmpty() ? null : selectedIds, components,
        nets, switches);
  }

  /**
   * The ids the AI refers to components by. Usually that is the name, but DIYLC lets several
   * components share a name (copied wires often do) and an edit script needs to tell them apart,
   * so a repeated name gets the start of the component's UUID appended: W3#a1b2. The ids depend
   * only on names and UUIDs, so the edit script editor derives the same ones when it applies a
   * script.
   *
   * @return id for each component, keyed by identity because components with equal properties are
   *         still different components
   */
  public static Map<IDIYComponent<?>, String> assignIds(List<IDIYComponent<?>> components) {
    Map<String, List<IDIYComponent<?>>> byName = new HashMap<>();
    for (IDIYComponent<?> c : components) {
      String name = c.getName() == null ? "" : c.getName();
      byName.computeIfAbsent(name, key -> new ArrayList<>()).add(c);
    }

    Map<IDIYComponent<?>, String> ids = new IdentityHashMap<>();
    for (Map.Entry<String, List<IDIYComponent<?>>> entry : byName.entrySet()) {
      List<IDIYComponent<?>> sameName = entry.getValue();
      if (sameName.size() == 1) {
        ids.put(sameName.get(0), entry.getKey());
        continue;
      }
      // lengthen the suffix in the rare case that two UUIDs start the same
      int length = MIN_ID_SUFFIX_LENGTH;
      while (length < 32 && !idSuffixesDistinct(sameName, length)) {
        length++;
      }
      for (IDIYComponent<?> c : sameName) {
        ids.put(c, entry.getKey() + ID_SEPARATOR + idSuffix(c, length));
      }
    }
    return ids;
  }

  private static boolean idSuffixesDistinct(List<IDIYComponent<?>> components, int length) {
    Set<String> suffixes = new HashSet<>();
    for (IDIYComponent<?> c : components) {
      if (!suffixes.add(idSuffix(c, length))) {
        return false;
      }
    }
    return true;
  }

  private static String idSuffix(IDIYComponent<?> component, int length) {
    return component.getId().toString().replace("-", "").substring(0, length);
  }

  private static Map<String, String> getMetadata(Project project) {
    Map<String, String> metadata = new HashMap<>();
    if (project.getTitle() != null) metadata.put("title", project.getTitle());
    if (project.getAuthor() != null) metadata.put("author", project.getAuthor());
    if (project.getDescription() != null) metadata.put("description", project.getDescription());
    metadata.put("gridSpacing", ComponentCatalogGenerator.formatMeasure(project.getGridSpacing()));
    metadata.put("width", ComponentCatalogGenerator.formatMeasure(project.getWidth()));
    metadata.put("height", ComponentCatalogGenerator.formatMeasure(project.getHeight()));
    return metadata;
  }

  private static List<String> getTags(Project project) {

    List<String> tags = new ArrayList<>();
    
    // Helper: checks if any component's class name (lowercase) contains the given substring
    java.util.function.Predicate<String> hasClass = sub ->
        project.getComponents().stream().anyMatch(x -> x.getClass().getName().toLowerCase().contains(sub));
    
    boolean isGuitar = project.getComponents().stream().anyMatch(x -> {
      if (x.getClass().getName().toLowerCase().contains("guitar")) return true;
      try {
        ComponentType ct = ComponentProcessor.getInstance().extractComponentTypeFrom((Class<? extends IDIYComponent<?>>) x.getClass());
        return ct != null && "Guitar".equalsIgnoreCase(ct.getCategory());
      } catch (Exception e) {
        return false;
      }
    });
    if (isGuitar) {
      tags.add("guitar");
    }
    if (hasClass.test("symbol")) {
      tags.add("schematic");
    }
    if (hasClass.test("board") && hasClass.test("trace") && hasClass.test("pad")) {
      tags.add("pcb");
    }
    if (hasClass.test("tube")) {
      tags.add("tube");
    }
    // Veroboard / stripboard (includes EurorackStripboard, VeroBoard, TriPadBoard)
    if (hasClass.test("vero") || hasClass.test("tripad") || hasClass.test("eurorackstrip")) {
      tags.add("veroboard");
    }
    // Perfboard / protoboard (PerfBoard, MarshallPerfBoard, ProtoBoard)
    if (hasClass.test("perfboard") || hasClass.test("marshallperf") || hasClass.test("protoboard")) {
      tags.add("perfboard");
    }
    // Turret / eyelet board
    if (hasClass.test("eyeletboard") || hasClass.test("turret") || hasClass.test("eyelet")) {
      tags.add("turret");
    }
    // Tag strip / terminal strip
    if (hasClass.test("tagstrip") || hasClass.test("terminalstrip")) {
      tags.add("tagboard");
    }
    // Breadboard
    if (hasClass.test("breadboard")) {
      tags.add("breadboard");
    }
    // Point-to-point: has hookup wire but no board at all
    if (hasClass.test("hookupwire") && !hasClass.test("board") && !hasClass.test("breadboard")
        && !hasClass.test("tagstrip") && !hasClass.test("terminalstrip")) {
      tags.add("point-to-point");
    }
    return tags;
  }

  private static final Set<Class<?>> PROPERTY_TYPES_TO_SKIP = Set.of(Font.class, Color.class);
  // name and value are exported as the component's id and value already
  private static final Set<String> PROPERTY_NAMES_TO_SKIP = Set.of("alpha", "name", "value");

  /**
   * Ends of wires and jumpers: points a connectivity component links to another of its own points,
   * unlike a pad or a tag strip lug that is a connection point by itself.
   */
  static Set<Node> getWireEnds(Project project) {
    Set<Node> wireEnds = new HashSet<>();
    for (IDIYComponent<?> c : project.getComponents()) {
      if (!isConnectivity(c) || !(c instanceof IContinuity continuity)) {
        continue;
      }
      for (int i = 0; i < c.getControlPointCount() - 1; i++) {
        for (int j = i + 1; j < c.getControlPointCount(); j++) {
          if (c.isControlPointSticky(i) && c.isControlPointSticky(j)
              && continuity.arePointsConnected(i, j)) {
            wireEnds.add(new Node(c, i));
            wireEnds.add(new Node(c, j));
          }
        }
      }
    }
    return wireEnds;
  }

  /**
   * Nets of component terminals, each named after the first of its terminals, e.g. R1.0. The name
   * stays the same from one request to the next, which a running number would not, because the
   * netlist lists its groups in no particular order; and a user reading it in an answer can tell
   * where the net is. Wire ends are traced along so that each one can be told its net, but are not
   * listed in the nets themselves.
   *
   * @param wireEndNets filled with the net of each wire end that reaches one
   */
  private static Map<String, Set<String>> getNets(Project project,
      List<ContinuityArea> continuityAreas, Map<IDIYComponent<?>, String> ids, Set<Node> wireEnds,
      Map<Node, String> wireEndNets) {
    List<Netlist> netlists;
    try {
      netlists = NetlistBuilder.extractNetlists(false, project, continuityAreas, wireEnds);
    } catch (NetlistException e) {
      throw new RuntimeException(e);
    }
    Map<String, Set<String>> nets = new TreeMap<>();
    if (netlists == null || netlists.isEmpty()) {
      return nets;
    }
    for (Group group : netlists.get(0).getGroups()) {
      TreeSet<String> terminals = group.getNodes().stream()
          .filter(node -> !wireEnds.contains(node))
          .map(node -> mapTerminal(node, ids))
          .collect(Collectors.toCollection(TreeSet::new));
      // a terminal with only wires on it connects nothing
      if (terminals.size() < 2) {
        continue;
      }
      // a terminal belongs to one net only, so no two nets get the same name
      String name = terminals.first();
      nets.put(name, terminals);
      group.getNodes().stream().filter(wireEnds::contains)
          .forEach(node -> wireEndNets.put(node, name));
    }
    return nets;
  }

  /**
   * What each terminal of a connectivity component (wire, trace, pad, tag strip...) lands on: the
   * terminals of other components at the same spot or on the same copper, such as a strip, a lug
   * or the trace itself. Unlike the nets, this does not follow other wires or switches, so it tells
   * which wires are attached to a given component, which an edit needs to rewire it. Other wire
   * ends are left out of a wire end that has a net, which tells where they lead; without one they
   * are all that shows the end is not loose.
   */
  static Map<Node, List<String>> getConnectivityContacts(Project project,
      List<ContinuityArea> continuityAreas, Map<IDIYComponent<?>, String> ids, Set<Node> wireEnds,
      Map<Node, String> wireEndNets) {
    List<Node> nodes = new ArrayList<>();
    for (IDIYComponent<?> c : project.getComponents()) {
      for (int i = 0; i < c.getControlPointCount(); i++) {
        if (c.isControlPointSticky(i)) {
          nodes.add(new Node(c, i));
        }
      }
    }

    Map<Node, List<String>> contacts = new HashMap<>();
    if (nodes.isEmpty()) {
      return contacts;
    }

    // without connections, points only join where they touch or share copper
    Netlist touching = NetlistBuilder.buildNetlist(project.getComponents(), nodes,
        continuityAreas, new ArrayList<Connection>());
    for (Group group : touching.getGroups()) {
      for (Node node : group.getNodes()) {
        if (!isConnectivity(node.getComponent())) {
          continue;
        }
        boolean hasNet = wireEndNets.containsKey(node);
        contacts.put(node, group.getNodes().stream()
            .filter(other -> other.getComponent() != node.getComponent())
            .filter(other -> !hasNet || !wireEnds.contains(other))
            .map(other -> mapTerminal(other, ids))
            .sorted()
            .toList());
      }
    }
    return contacts;
  }

  private static boolean isConnectivity(IDIYComponent<?> component) {
    return component instanceof IConnective;
  }

  static AiSwitch mapSwitch(ISwitch sw, Map<IDIYComponent<?>, String> ids) {
    List<AiSwitchPosition> positions = new ArrayList<>();
    IDIYComponent<?> c = (IDIYComponent<?>) sw;
    for (int p = 0; p < sw.getPositionCount(); p++) {
      positions.add(new AiSwitchPosition(sw.getPositionName(p),
          getConnectedGroups(sw, c.getControlPointCount(), p)));
    }
    return new AiSwitch(ids.get(c), positions);
  }

  /**
   * Terminals that are connected in the given position, gathered into groups rather than listed in
   * pairs, which grow with the square of the terminals that a pole ties together.
   */
  private static List<Set<Integer>> getConnectedGroups(ISwitch sw, int pointCount, int position) {
    List<Set<Integer>> groups = new ArrayList<>();
    Set<Integer> grouped = new HashSet<>();
    for (int i = 0; i < pointCount; i++) {
      if (grouped.contains(i)) {
        continue;
      }
      Set<Integer> group = new TreeSet<>();
      Deque<Integer> pending = new ArrayDeque<>();
      pending.push(i);
      while (!pending.isEmpty()) {
        int point = pending.pop();
        if (!group.add(point)) {
          continue;
        }
        for (int j = 0; j < pointCount; j++) {
          if (!group.contains(j)
              && sw.arePointsConnected(Math.min(point, j), Math.max(point, j), position)) {
            pending.push(j);
          }
        }
      }
      grouped.addAll(group);
      if (group.size() > 1) {
        groups.add(group);
      }
    }
    return groups;
  }

  /**
   * @param drawnBounds the outline the component was last drawn with, or null when it has not been
   *        drawn
   */
  static AiComponent mapComponent(IDIYComponent<?> component, String id, double gridSpacingPx,
      Map<Node, List<String>> contacts, Map<Node, String> wireEndNets, Rectangle2D drawnBounds) {

    boolean connectivity = isConnectivity(component);
    List<AiTerminal> terminals = new ArrayList<>();

    for (int i = 0; i < component.getControlPointCount(); i++) {
      if (component.isControlPointSticky(i)) {
        Point2D controlPoint = component.getControlPoint(i);
        String nodeName = component.getControlPointNodeName(i);
        Node node = new Node(component, i);
        // an empty list and no net on a connectivity component tells the AI that the end is not
        // attached
        List<String> connectedTo = connectivity ? contacts.getOrDefault(node, List.of()) : null;
        AiTerminal terminal = new AiTerminal(i, Integer.toString(i+1).equals(nodeName) ? null : nodeName,
            createAiPoint(controlPoint, gridSpacingPx), connectedTo, wireEndNets.get(node));
        terminals.add(terminal);
      }
    }

    String compType = component.getClass().getCanonicalName().replace("org.diylc.components.", "");
    Object rawValue = component.getValue();
    String value = rawValue instanceof AbstractMeasure<?> measure
        ? ComponentCatalogGenerator.formatMeasure(measure)
        : rawValue == null ? null : rawValue.toString();
    Map<String, String> properties = getProperties(component);
    return new AiComponent(id, compType,
        value == null || value.isEmpty() ? null : value,
        properties.isEmpty() ? null : properties,
        createAiBounds(component, drawnBounds, gridSpacingPx),
        terminals.isEmpty() ? null : terminals);
  }

  /**
   * Current values of the editable properties, so the AI knows e.g. that a pickup is rotated or a
   * pot is log taper without needing the catalog defaults.
   */
  private static Map<String, String> getProperties(IDIYComponent<?> component) {
    Map<String, String> result = new TreeMap<>();
    for (PropertyWrapper property : ComponentProcessor.getInstance()
        .extractProperties(component.getClass())) {
      if (property.isReadOnly() || PROPERTY_TYPES_TO_SKIP.contains(property.getType())
          || PROPERTY_NAMES_TO_SKIP.contains(property.getName().toLowerCase())) {
        continue;
      }
      try {
        property.readFrom(component);
        String formatted = ComponentCatalogGenerator.formatDefaultValue(property.getValue());
        if (formatted != null) {
          result.put(property.getName(), formatted);
        }
      } catch (Exception e) {
        // a property that cannot be read is left out of the export, the AI can do without it
      }
    }
    return result;
  }

  /**
   * Bounds from the last repaint, which cover everything the component draws, such as a body that
   * reaches past its leads or the text of a label, where its control points alone do not. A
   * component that has not been drawn yet falls back to the rectangle around its control points.
   */
  private static AiBounds createAiBounds(IDIYComponent<?> component, Rectangle2D drawnBounds,
      double gridSpacingPx) {
    Rectangle2D bounds = drawnBounds;
    if (bounds == null) {
      for (int i = 0; i < component.getControlPointCount(); i++) {
        Point2D point = component.getControlPoint(i);
        if (bounds == null) {
          bounds = new Rectangle2D.Double(point.getX(), point.getY(), 0, 0);
        } else {
          bounds.add(point);
        }
      }
    }
    if (bounds == null) {
      return null;
    }
    return new AiBounds(toGrid(bounds.getX(), gridSpacingPx), toGrid(bounds.getY(), gridSpacingPx),
        toGrid(bounds.getWidth(), gridSpacingPx), toGrid(bounds.getHeight(), gridSpacingPx));
  }

  private static AiPoint createAiPoint(Point2D controlPoint, double gridSpacingPx) {
    return new AiPoint(toGrid(controlPoint.getX(), gridSpacingPx),
        toGrid(controlPoint.getY(), gridSpacingPx));
  }

  private static BigDecimal toGrid(double px, double gridSpacingPx) {
    return BigDecimal.valueOf(px / gridSpacingPx).setScale(2, RoundingMode.HALF_UP);
  }

  static String mapTerminal(Node terminalRef, Map<IDIYComponent<?>, String> ids) {
    return ids.get(terminalRef.getComponent()) + "." + terminalRef.getPointIndex();
  }
}
