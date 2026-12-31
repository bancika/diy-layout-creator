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
package org.diylc.presenter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.diylc.core.IDIYComponent;
import org.diylc.core.Project;

/**
 * Carries the selection over to another state of the same project, as undo and redo replace all
 * components with their clones. Clones are recognized by their IDs.
 * 
 * @author Branislav Stojkovic
 */
class SelectionRestorer {

  private SelectionRestorer() {}

  /**
   * @return components of the given project that correspond to the old selection, together with the
   *         rest of their groups, in the order of the old selection. Components that are missing,
   *         locked or hidden are left out.
   */
  static Set<IDIYComponent<?>> restore(Collection<IDIYComponent<?>> oldSelection, Project project,
      GroupAndLockIndex groupAndLockIndex) {
    Map<UUID, List<IDIYComponent<?>>> componentsById = new HashMap<UUID, List<IDIYComponent<?>>>();
    for (IDIYComponent<?> component : project.getComponents()) {
      componentsById.computeIfAbsent(component.getId(), id -> new ArrayList<IDIYComponent<?>>())
          .add(component);
    }
    Set<IDIYComponent<?>> selection = new LinkedHashSet<IDIYComponent<?>>();
    for (IDIYComponent<?> oldComponent : oldSelection) {
      for (IDIYComponent<?> component : componentsById.getOrDefault(oldComponent.getId(),
          Collections.emptyList())) {
        selection.add(component);
        selection.addAll(groupAndLockIndex.findGroup(project, component));
      }
    }
    selection.removeIf(component -> GroupAndLockIndex.isLocked(project, component)
        || ComponentLayers.isHidden(project.getHiddenLayers(), component));
    return selection;
  }
}
