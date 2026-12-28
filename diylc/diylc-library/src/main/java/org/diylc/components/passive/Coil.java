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
package org.diylc.components.passive;

import java.io.Serializable;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One winding of a transformer: its name, the hour its leads leave the core at, seen from the top,
 * and the names of the leads in winding order. Any lead between the first and the last is a tap.
 * Immutable, as copies of a component share it.
 * 
 * @author Branislav Stojkovic
 */
public final class Coil implements Serializable {

  private static final long serialVersionUID = 1L;

  public static final int HOURS = 12;
  public static final int MIN_LEADS = 2;

  private static final Pattern FORMAT = Pattern.compile("(.+)@\\s*(\\d+)\\s*:(.+)");

  private final String name;
  private final int position;
  private final String[] leads;

  public Coil(String name, int position, String... leads) {
    super();
    if (position < 1 || position > HOURS) {
      throw new IllegalArgumentException("Coil position must be 1 to 12: " + position);
    }
    if (leads.length < MIN_LEADS) {
      throw new IllegalArgumentException("A coil needs at least two leads: " + name);
    }
    this.name = name;
    this.position = position;
    this.leads = leads.clone();
  }

  /**
   * Reads the form {@link #toString()} writes, e.g. <code>Primary @ 12: 0, 115, 230</code>.
   */
  public static Coil parse(String text) {
    Matcher matcher = FORMAT.matcher(text.trim());
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Could not parse coil: " + text);
    }
    return new Coil(matcher.group(1).trim(), Integer.parseInt(matcher.group(2)),
        parseLeads(matcher.group(3)));
  }

  public static String[] parseLeads(String text) {
    return Arrays.stream(text.split(",")).map(String::trim).filter(x -> !x.isEmpty())
        .toArray(String[]::new);
  }

  public String getName() {
    return name;
  }

  public int getPosition() {
    return position;
  }

  public int getLeadCount() {
    return leads.length;
  }

  public String getLead(int index) {
    return leads[index];
  }

  public String getLeadsAsText() {
    return Arrays.stream(leads).collect(Collectors.joining(", "));
  }

  @Override
  public int hashCode() {
    return 31 * (31 * name.hashCode() + position) + Arrays.hashCode(leads);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) {
      return true;
    }
    if (obj == null || getClass() != obj.getClass()) {
      return false;
    }
    Coil other = (Coil) obj;
    return name.equals(other.name) && position == other.position
        && Arrays.equals(leads, other.leads);
  }

  @Override
  public String toString() {
    return name + " @ " + position + ": " + getLeadsAsText();
  }
}
