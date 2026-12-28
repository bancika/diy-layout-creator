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
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.diylc.core.measures.Current;

/**
 * One winding of a transformer: its name, the hour its leads leave the core at, seen from the top,
 * the names of the leads in winding order, and the current it has to supply, if specified. Any lead
 * between the first and the last is a tap.
 * Immutable, as copies of a component share it.
 * 
 * @author Branislav Stojkovic
 */
public final class Coil implements Serializable {

  private static final long serialVersionUID = 1L;

  public static final int HOURS = 12;
  public static final int MIN_LEADS = 2;

  private static final Pattern FORMAT = 
      Pattern.compile("(.+)@\\s*(\\d+)\\s*(?:,([^:]+))?:(.+)");

  private final String name;
  private final int position;
  private final String[] leads;
  private final Current current;

  public Coil(String name, int position, String... leads) {
    this(name, position, null, leads);
  }

  public Coil(String name, int position, Current current, String... leads) {
    super();
    if (position < 1 || position > HOURS) {
      throw new IllegalArgumentException("Coil position must be 1 to 12: " + position);
    }
    if (leads.length < MIN_LEADS) {
      throw new IllegalArgumentException("A coil needs at least two leads: " + name);
    }
    if (current != null && current.getValue() <= 0) {
      throw new IllegalArgumentException("Coil current must be greater than zero: " + name);
    }
    this.name = name;
    this.position = position;
    this.leads = leads.clone();
    this.current = current;
  }

  /**
   * Reads the form {@link #toString()} writes, e.g. <code>Primary @ 12: 0, 115, 230</code> or
   * <code>HT @ 5, 150mA: 275, CT, 275</code>.
   */
  public static Coil parse(String text) {
    Matcher matcher = FORMAT.matcher(text.trim());
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Could not parse coil: " + text);
    }
    return new Coil(matcher.group(1).trim(), Integer.parseInt(matcher.group(2)),
        matcher.group(3) == null ? null : Current.parseCurrent(matcher.group(3)),
        parseLeads(matcher.group(4)));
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

  /**
   * @return the current with a decimal point in any locale, or an empty text when not specified
   */
  public String getCurrentAsText() {
    return current == null ? "" : current.toString().replace(',', '.');
  }

  /**
   * @return the coil the way it is written in an order, without commas, which separate columns in
   *         an exported bill of materials, e.g. <code>HT 275-CT-275 150mA @5:00</code>
   */
  public String getSummary() {
    return name + " " + String.join("-", leads) + (current == null ? "" : " " + getCurrentAsText())
        + " @" + position + ":00";
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, position, current, Arrays.hashCode(leads));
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
        && Objects.equals(current, other.current) && Arrays.equals(leads, other.leads);
  }

  @Override
  public String toString() {
    return name + " @ " + position + (current == null ? "" : ", " + getCurrentAsText()) + ": "
        + getLeadsAsText();
  }
}
