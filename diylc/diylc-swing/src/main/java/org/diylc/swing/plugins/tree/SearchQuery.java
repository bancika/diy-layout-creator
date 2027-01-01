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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text typed into the component tree search box. It matches a part when each of its words is found
 * anywhere in the description of the part, in any order. Punctuation is ignored and values are
 * compared as numbers, so 22nF finds 0.022 uF, but 22uF does not find 220 uF.
 *
 * @author Branislav Stojkovic
 */
public class SearchQuery {

  private static final String UNITS = "(?:f|va|v|w|a|h|ohm)";
  private static final Pattern MICRO_SIGN = Pattern.compile("[\\u00b5\\u03bc]");
  private static final Pattern DECIMAL_COMMA = Pattern.compile("(?<=\\d),(?=\\d)");
  private static final Pattern SPACE_BEFORE_UNIT =
      Pattern.compile("(?<=\\d)\\s+(?=[pnumk]?" + UNITS + "\\b)");
  private static final Pattern VALUE =
      Pattern.compile("(\\d*\\.?\\d+)([pnumk]?)(" + UNITS + ")");
  private static final Pattern PUNCTUATION = Pattern.compile("[^\\p{L}\\p{N}.]");
  private static final Pattern WORD_SEPARATOR = Pattern.compile("[\\s()]+");

  // the same names and values come up over and over while the user is typing
  private static final Map<String, SearchableText> TEXT_CACHE =
      new ConcurrentHashMap<String, SearchableText>();

  private final List<Word> words = new ArrayList<Word>();

  public SearchQuery(String text) {
    super();
    for (String word : WORD_SEPARATOR.split(normalize(text == null ? "" : text))) {
      String plainText = stripPunctuation(word);
      if (!plainText.isEmpty()) {
        words.add(new Word(word, plainText, Value.parse(word)));
      }
    }
  }

  public boolean isEmpty() {
    return words.isEmpty();
  }

  /**
   * @param description names and values that together describe a part
   * @return true if every word is found in the description, or if there are no words
   */
  public boolean matches(List<String> description) {
    for (Word word : words) {
      boolean found = false;
      for (String text : description) {
        if (TEXT_CACHE.computeIfAbsent(text, SearchableText::new).contains(word)) {
          found = true;
          break;
        }
      }
      if (!found) {
        return false;
      }
    }
    return true;
  }

  private static String normalize(String text) {
    String normalized = MICRO_SIGN.matcher(text.toLowerCase()).replaceAll("u");
    normalized = DECIMAL_COMMA.matcher(normalized).replaceAll(".");
    return SPACE_BEFORE_UNIT.matcher(normalized).replaceAll("").trim();
  }

  private static String stripPunctuation(String text) {
    return PUNCTUATION.matcher(text).replaceAll("");
  }

  private static class SearchableText {

    private final String text;
    private final String plainText;
    private final Set<Value> values = new HashSet<Value>();

    public SearchableText(String original) {
      super();
      this.text = normalize(original);
      this.plainText = stripPunctuation(text);
      for (String word : WORD_SEPARATOR.split(text)) {
        Value value = Value.parse(word);
        if (value != null) {
          values.add(value);
        }
      }
    }

    public boolean contains(Word word) {
      if (word.value() == null) {
        return plainText.contains(word.plainText());
      }
      if (values.contains(word.value())) {
        return true;
      }
      // 12A can also be the beginning of 12AX7, but 22uF is not a part of 0.022uF
      for (int i = text.indexOf(word.text()); i >= 0; i = text.indexOf(word.text(), i + 1)) {
        if (i == 0 || !Character.isDigit(text.charAt(i - 1)) && text.charAt(i - 1) != '.') {
          return true;
        }
      }
      return false;
    }
  }

  /**
   * @param value null unless the word is a number with a unit
   */
  private static record Word(String text, String plainText, Value value) {
  }

  private static record Value(BigDecimal amount, String unit) {

    private static final String PREFIXES = "pnum";

    public static Value parse(String word) {
      Matcher matcher = VALUE.matcher(word);
      if (!matcher.matches()) {
        return null;
      }
      String prefix = matcher.group(2);
      int exponent = 0;
      if (prefix.equals("k")) {
        exponent = 3;
      } else if (!prefix.isEmpty()) {
        exponent = 3 * (PREFIXES.indexOf(prefix) - PREFIXES.length());
      }
      BigDecimal amount = new BigDecimal(matcher.group(1)).scaleByPowerOfTen(exponent);
      return new Value(amount.stripTrailingZeros(), matcher.group(3));
    }
  }
}
