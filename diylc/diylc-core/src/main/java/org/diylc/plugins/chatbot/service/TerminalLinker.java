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

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Shows the terminals an answer mentions the way users know them. The AI refers to a terminal by
 * its component and control point index, e.g. Q1.1, which is what an edit needs; the user reads
 * the component and node name instead, e.g. "Q1 B", or "R1 pin 1" for a node that only has a
 * number. A node name the answer adds in parentheses, as in "Q1.1 (B)", is taken into the name
 * rather than shown twice.
 * <p>
 * In the chat each terminal also becomes a link. Only the answer can tell whether it means the part
 * or the whole net the terminal is on, so the AI marks a net by putting the terminal in {@code
 * <span class="net">}, which older versions of DIYLC show as plain text. A marked terminal on a net
 * links to the net, with a text that says so, e.g. "Q1 B net"; any other terminal links to its own
 * component. A mark covers only the first terminal in it, so a span the answer never closes cannot
 * turn the rest of it into links to nets.
 *
 * @author Branislav Stojkovic
 */
public class TerminalLinker {

  private static final Pattern TAG = Pattern.compile("<[^>]*>");
  private static final Pattern ANCHOR_START = Pattern.compile("(?is)<a(\\s.*)?>");
  private static final Pattern ANCHOR_END = Pattern.compile("(?is)</a\\s*>");
  private static final Pattern SPAN_START = Pattern.compile("(?is)<span(\\s.*)?>");
  private static final Pattern SPAN_END = Pattern.compile("(?is)</span\\s*>");
  private static final Pattern NET_CLASS =
      Pattern.compile("(?is)\\sclass\\s*=\\s*(['\"]?)([^'\">]*\\s)?net(\\s[^'\">]*)?\\1[\\s/>]");
  private static final Pattern NUMBER = Pattern.compile("\\d+");

  /**
   * @param html the answer as shown in the chat
   * @param terminals the terminals worth linking
   * @param netPrefix put in front of the encoded terminal to make a link to its net
   * @param componentPrefix put in front of the encoded terminal to make a link to its component
   * @param netLinkFormat the text of a link to a net, with %s for the name of the terminal
   * @param pinFormat the name of a terminal whose node only has a number, with %s for the
   *        component and %s for the number
   * @return the answer with each mention of a terminal outside of tags and existing links linked
   */
  public static String link(String html, Terminals terminals, String netPrefix,
      String componentPrefix, String netLinkFormat, String pinFormat) {
    Mentions mentions = getMentions(terminals.nodeNames());
    if (html == null || mentions == null) {
      return html;
    }
    StringBuilder result = new StringBuilder();
    Matcher tags = TAG.matcher(html);
    int textStart = 0;
    int anchorDepth = 0;
    // a net mark that has not been given to a terminal yet
    boolean netMark = false;
    while (tags.find()) {
      netMark = appendLinked(result, html.substring(textStart, tags.start()), anchorDepth > 0,
          netMark, mentions, terminals, netPrefix, componentPrefix, netLinkFormat, pinFormat);
      String tag = tags.group();
      if (ANCHOR_START.matcher(tag).matches()) {
        anchorDepth++;
      } else if (ANCHOR_END.matcher(tag).matches()) {
        anchorDepth = Math.max(0, anchorDepth - 1);
      } else if (SPAN_START.matcher(tag).matches() && !tag.endsWith("/>")) {
        netMark = NET_CLASS.matcher(tag).find();
      } else if (SPAN_END.matcher(tag).matches()) {
        netMark = false;
      }
      result.append(tag);
      textStart = tags.end();
    }
    appendLinked(result, html.substring(textStart), anchorDepth > 0, netMark, mentions,
        terminals, netPrefix, componentPrefix, netLinkFormat, pinFormat);
    return result.toString();
  }

  /**
   * @param text HTML-escaped text without tags, such as a message of the AI Analyzer
   * @param nodeNames the node name of each terminal
   * @param pinFormat as for {@link #link}
   * @return the text with each terminal it mentions written the way users know it
   */
  public static String rename(String text, Map<String, String> nodeNames, String pinFormat) {
    Mentions mentions = getMentions(nodeNames);
    if (text == null || mentions == null) {
      return text;
    }
    StringBuilder result = new StringBuilder();
    Matcher matcher = mentions.pattern().matcher(text);
    while (matcher.find()) {
      String terminal = mentions.byEscaped().get(matcher.group(1));
      matcher.appendReplacement(result, Matcher.quoteReplacement(
          getDisplayName(terminal, nodeNames.get(terminal), pinFormat)
              + getUnabsorbedSuffix(matcher, nodeNames.get(terminal))));
    }
    matcher.appendTail(result);
    return result.toString();
  }

  /**
   * @return the terminal a link made by {@link #link} points to
   */
  public static String getTerminal(String href, String prefix) {
    return URLDecoder.decode(href.substring(prefix.length()), StandardCharsets.UTF_8);
  }

  /**
   * @return the link {@link #link} makes for the terminal with the given prefix
   */
  public static String getHref(String terminal, String prefix) {
    return prefix + URLEncoder.encode(terminal, StandardCharsets.UTF_8);
  }

  /**
   * @return the id of the component a terminal belongs to, e.g. R1 for R1.0
   */
  public static String getComponentId(String terminal) {
    return terminal.substring(0, terminal.lastIndexOf('.'));
  }

  /**
   * @return the terminal named the way users know it, HTML-escaped, e.g. "Q1 B" or "R1 pin 1"
   */
  static String getDisplayName(String terminal, String nodeName, String pinFormat) {
    String componentId = JsonToHtmlConverter.escapeHtml(getComponentId(terminal));
    String node = JsonToHtmlConverter.escapeHtml(nodeName);
    if (NUMBER.matcher(nodeName).matches()) {
      return String.format(pinFormat, componentId, node);
    }
    return componentId + " " + node;
  }

  /**
   * @return the mentions of the terminals to look for, or null when there are none
   */
  private static Mentions getMentions(Map<String, String> nodeNames) {
    // the text is HTML, so it carries the terminals escaped
    Map<String, String> byEscaped = new HashMap<>();
    for (String terminal : nodeNames.keySet()) {
      // a component without a name would make a number such as .1 a terminal
      if (!getComponentId(terminal).isBlank()) {
        byEscaped.put(JsonToHtmlConverter.escapeHtml(terminal), terminal);
      }
    }
    if (byEscaped.isEmpty()) {
      return null;
    }
    // longest first, so that a terminal of "Input Jack" is not taken for one of "Jack"
    String alternatives = byEscaped.keySet().stream()
        .sorted(Comparator.comparingInt(String::length).reversed())
        .map(Pattern::quote)
        .collect(Collectors.joining("|"));
    // a full stop after the terminal ends the sentence, but a digit after one continues a number
    Pattern pattern = Pattern.compile("(?<![\\w#.])(" + alternatives + ")(?![\\w#]|\\.\\w)"
        + "(?:\\s*\\(([^()<>]{1,40})\\))?");
    return new Mentions(pattern, byEscaped);
  }

  /**
   * @return what follows the terminal in a mention, unless it is the node name in parentheses,
   *         which the display name already carries
   */
  private static String getUnabsorbedSuffix(Matcher matcher, String nodeName) {
    String name = matcher.group(2);
    if (name == null
        || name.trim().equalsIgnoreCase(JsonToHtmlConverter.escapeHtml(nodeName))) {
      return "";
    }
    return matcher.group().substring(matcher.group(1).length());
  }

  /**
   * @return whether a net mark is still waiting for a terminal after the text
   */
  private static boolean appendLinked(StringBuilder result, String text, boolean insideAnchor,
      boolean netMark, Mentions mentions, Terminals terminals, String netPrefix,
      String componentPrefix, String netLinkFormat, String pinFormat) {
    if (insideAnchor) {
      result.append(text);
      return netMark;
    }
    Matcher matcher = mentions.pattern().matcher(text);
    while (matcher.find()) {
      String terminal = mentions.byEscaped().get(matcher.group(1));
      String nodeName = terminals.nodeNames().get(terminal);
      boolean toNet = netMark && terminals.onNets().contains(terminal);
      netMark = false;
      String name = getDisplayName(terminal, nodeName, pinFormat);
      String href = getHref(terminal, toNet ? netPrefix : componentPrefix);
      String linkText = toNet ? String.format(netLinkFormat, name) : name;
      matcher.appendReplacement(result, Matcher.quoteReplacement("<a href='" + href + "'>"
          + linkText + "</a>" + getUnabsorbedSuffix(matcher, nodeName)));
    }
    matcher.appendTail(result);
    return netMark;
  }

  /**
   * @param nodeNames the node name of every terminal of the project, e.g. "B" or "1", so that a
   *        terminal on no net is not taken for a shorter one that is on a net, e.g. a terminal of
   *        "Input Jack" for one of "Jack"
   * @param onNets the terminals that are on a net
   */
  public record Terminals(Map<String, String> nodeNames, Set<String> onNets) {
  }

  /**
   * @param pattern matches a mention of a terminal in HTML-escaped text, with the terminal in
   *        group 1 and a name in parentheses after it, if any, in group 2
   * @param byEscaped each terminal by the way the text carries it
   */
  private record Mentions(Pattern pattern, Map<String, String> byEscaped) {
  }
}
