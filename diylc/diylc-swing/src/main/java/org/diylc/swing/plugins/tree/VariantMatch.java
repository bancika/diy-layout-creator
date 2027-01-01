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
package org.diylc.swing.plugins.tree;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.diylc.common.ComponentType;
import org.diylc.common.IPlugInPort;
import org.diylc.core.Template;
import org.diylc.presenter.DatasheetService;

/**
 * A datasheet model or a saved variant of a component type that matches the text typed into the
 * component tree search box.
 *
 * @author Branislav Stojkovic
 */
public class VariantMatch {

  private final String name;
  private final String menuText;
  private final String[] model;
  private final Template template;

  private VariantMatch(String name, String menuText, String[] model, Template template) {
    super();
    this.name = name;
    this.menuText = menuText;
    this.model = model;
    this.template = template;
  }

  /**
   * Looks through everything the variants menu of the type offers, which are the datasheet models
   * with the submenus they are in and the saved variants.
   *
   * @return matches in the order the menu lists them
   */
  public static List<VariantMatch> find(IPlugInPort plugInPort, ComponentType type,
      SearchQuery query) {
    List<VariantMatch> matches = new ArrayList<VariantMatch>();
    if (query.isEmpty()) {
      return matches;
    }
    if (type.getDatasheet() != null) {
      // the menu shows a model once even if the datasheet has several rows for it
      Set<List<String>> knownPaths = new HashSet<List<String>>();
      for (String[] model : type.getDatasheet()) {
        int depth = Math.min(type.getDatasheetCreationStepCount(), model.length);
        List<String> path = Arrays.asList(model).subList(0, depth);
        if (query.matches(describe(type, path)) && knownPaths.add(path)) {
          matches.add(forModel(type, model, path));
        }
      }
    }
    for (Template variant : plugInPort.getVariantsFor(type)) {
      if (query.matches(describe(type, List.of(variant.getName())))) {
        matches.add(new VariantMatch(variant.getName(), variant.getName(), null, variant));
      }
    }
    return matches;
  }

  private static List<String> describe(ComponentType type, List<String> path) {
    List<String> description = new ArrayList<String>(path);
    description.add(type.getName());
    description.add(type.getCategory());
    return description;
  }

  private static VariantMatch forModel(ComponentType type, String[] model, List<String> path) {
    int modelColumn = DatasheetService.getInstance().getModelColumn(type.getInstanceClass());
    if (modelColumn == 0 || modelColumn >= path.size()) {
      // parts without a part number, such as capacitors, take the whole path to tell apart
      String name = String.join(", ", path);
      return new VariantMatch(name, name, model, null);
    }
    List<String> group = new ArrayList<String>(path);
    String name = group.remove(modelColumn);
    return new VariantMatch(name, name + " - " + String.join(", ", group), model, null);
  }

  public String getName() {
    return name;
  }

  /**
   * @return name together with the submenus that lead to it
   */
  public String getMenuText() {
    return menuText;
  }

  /**
   * @return datasheet row, or null if this is a saved variant
   */
  public String[] getModel() {
    return model;
  }

  /**
   * @return saved variant, or null if this is a datasheet model
   */
  public Template getTemplate() {
    return template;
  }
}
