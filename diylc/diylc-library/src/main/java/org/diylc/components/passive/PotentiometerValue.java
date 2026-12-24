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

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.diylc.core.measures.Resistance;

public class PotentiometerValue {

  private static final Pattern TAPER_FIRST = Pattern.compile("^([ABCWSMN])\\s*(\\d.*)$");
  private static final Pattern TAPER_LAST = Pattern.compile(
      "^(.*?[^\\s(-])[\\s(-]*(REV(?:ERSE)?\\.?\\s*(?:LOG|AUDIO)|ANTI-?\\s*LOG|LOG|AUDIO|LINEAR|LIN"
          + "|[ABCLWSMN])\\)?$");

  private Resistance resistance;
  private Taper taper;

  public PotentiometerValue(Resistance resistance, Taper taper) {
    super();
    this.resistance = resistance;
    this.taper = taper;
  }

  public Resistance getResistance() {
    return resistance;
  }

  public Taper getTaper() {
    return taper;
  }

  /**
   * Parses a value written as text, with the taper before or after the resistance: "A500K",
   * "1MA", "25K Lin", "4M Rev Log".
   *
   * @param text text to parse
   * @return parsed value, linear when the text has no taper, or null when it is not a pot value
   */
  public static PotentiometerValue parse(String text) {
    if (text == null) {
      return null;
    }
    String trimmed = text.trim();
    // the whole text goes first, so that the M in "1M" is read as mega and not as a taper
    Resistance resistance = parseResistance(trimmed);
    if (resistance != null) {
      return new PotentiometerValue(resistance, Taper.LIN);
    }
    String upper = trimmed.toUpperCase(Locale.ROOT);
    Matcher first = TAPER_FIRST.matcher(upper);
    if (first.matches()) {
      resistance = parseResistance(first.group(2));
      return resistance == null ? null
          : new PotentiometerValue(resistance, parseTaper(first.group(1)));
    }
    Matcher last = TAPER_LAST.matcher(upper);
    if (last.matches()) {
      resistance = parseResistance(last.group(1));
      return resistance == null ? null
          : new PotentiometerValue(resistance, parseTaper(last.group(2)));
    }
    return null;
  }

  private static Resistance parseResistance(String text) {
    try {
      Resistance resistance = Resistance.parseResistance(text);
      return resistance.getValue() > 0 ? resistance : null;
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private static Taper parseTaper(String text) {
    if (text.startsWith("REV") || text.startsWith("ANTI")) {
      return Taper.REV_LOG;
    }
    switch (text) {
      case "A":
      case "LOG":
      case "AUDIO":
        return Taper.LOG;
      case "C":
        return Taper.REV_LOG;
      case "W":
        return Taper.W;
      case "S":
        return Taper.S;
      case "M":
        return Taper.M;
      case "N":
        return Taper.N;
      default:
        // B, and the L that amp schematics write next to A for audio
        return Taper.LIN;
    }
  }

  @Override
  public String toString() {
    return resistance.toString() + " " + taper.toString();
  }
}
