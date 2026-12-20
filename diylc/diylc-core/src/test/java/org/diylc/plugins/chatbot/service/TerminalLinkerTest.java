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

import static org.junit.Assert.assertEquals;

import java.util.Map;
import java.util.Set;

import org.junit.Test;

public class TerminalLinkerTest {

  private static final String NET = "diy://net/";
  private static final String COMPONENT = "diy://component/";
  private static final String PIN = "%s pin %s";

  @Test
  public void showsANumberedNodeAsAPinAtTheEndOfASentence() {
    assertEquals("Join <a href='diy://component/R1.0'>R1 pin 1</a>.",
        link("Join R1.0.", Map.of("R1.0", "1")));
  }

  @Test
  public void showsANamedNodeByNameAndTakesInTheNameAfterIt() {
    assertEquals("<a href='diy://component/Q1.1'>Q1 B</a> and "
        + "<a href='diy://component/Q1.2'>Q1 C</a> (collector)",
        link("Q1.1 (B) and Q1.2 (collector)", Map.of("Q1.1", "B", "Q1.2", "C")));
  }

  @Test
  public void onlyATerminalMarkedAsANetLinksTheNet() {
    String html = "Ground net connected to <span class=\"net\">J1.1</span> (Sleeve):<br>"
        + "J1.1 (Sleeve)<br>Bridge.3";

    assertEquals("Ground net connected to <span class=\"net\">"
        + "<a href='diy://net/J1.1'>J1 Sleeve net</a></span> (Sleeve):<br>"
        + "<a href='diy://component/J1.1'>J1 Sleeve</a><br>"
        + "<a href='diy://component/Bridge.3'>Bridge South Start</a>",
        link(html, Map.of("J1.1", "Sleeve", "Bridge.3", "South Start")));
  }

  @Test
  public void netMarkMayComeAfterTheParts() {
    assertEquals("<a href='diy://component/R1.0'>R1 pin 1</a> and "
        + "<a href='diy://component/C1.1'>C1 pin 2</a> are both on "
        + "<span class='x net'><a href='diy://net/R1.0'>R1 pin 1 net</a></span>",
        link("R1.0 and C1.1 are both on <span class='x net'>R1.0</span>",
            Map.of("R1.0", "1", "C1.1", "2")));
  }

  @Test
  public void otherSpansDoNotMarkANet() {
    assertEquals("<span class=\"netlist\"><span><a href='diy://component/R1.0'>R1 pin 1</a>"
        + "</span></span>",
        link("<span class=\"netlist\"><span>R1.0</span></span>", Map.of("R1.0", "1")));
  }

  @Test
  public void netMarkCoversOnlyItsFirstTerminal() {
    assertEquals("<span class='net'><a href='diy://net/R1.0'>R1 pin 1 net</a> and "
        + "<a href='diy://component/C1.1'>C1 pin 2</a>",
        link("<span class='net'>R1.0 and C1.1", Map.of("R1.0", "1", "C1.1", "2")));
  }

  @Test
  public void selfClosingSpanMarksNothing() {
    assertEquals("<span class='net'/><a href='diy://component/R1.0'>R1 pin 1</a>",
        link("<span class='net'/>R1.0", Map.of("R1.0", "1")));
  }

  @Test
  public void markedTerminalOnNoNetLinksItsComponent() {
    assertEquals("<span class='net'><a href='diy://component/R1.0'>R1 pin 1</a></span>",
        TerminalLinker.link("<span class='net'>R1.0</span>",
            new TerminalLinker.Terminals(Map.of("R1.0", "1"), Set.of()), NET, COMPONENT,
            "%s net", PIN));
  }

  @Test
  public void terminalOnNoNetIsNotTakenForAShorterOneOnANet() {
    assertEquals("<a href='diy://component/Input+Jack.0'>Input Jack Tip</a>",
        TerminalLinker.link("Input Jack.0",
            new TerminalLinker.Terminals(Map.of("Input Jack.0", "Tip", "Jack.0", "Tip"),
                Set.of("Jack.0")), NET, COMPONENT, "%s net", PIN));
  }

  @Test
  public void unnamedComponentDoesNotTurnNumbersIntoLinks() {
    String html = "use a .1 uF cap";
    assertEquals(html, link(html, Map.of(".1", "2")));
  }

  @Test
  public void leavesLongerTerminalsAndNumbersAlone() {
    String html = "R1.01 and R1.0.5 and R1.0x and xR1.0";
    assertEquals(html, link(html, Map.of("R1.0", "1")));
  }

  @Test
  public void leavesTagsAndExistingLinksAlone() {
    String html = "<b title='R1.0'><a href='x'>R1.0</a></b> <b>R1.0</b>";
    assertEquals("<b title='R1.0'><a href='x'>R1.0</a></b> "
        + "<b><a href='diy://component/R1.0'>R1 pin 1</a></b>",
        link(html, Map.of("R1.0", "1")));
  }

  @Test
  public void escapesTerminalsTheWayTheAnswerDoes() {
    assertEquals("<a href='diy://component/A%26B.0'>A&amp;B &lt;in&gt;</a>",
        link("A&amp;B.0 (&lt;in&gt;)", Map.of("A&B.0", "<in>")));
    assertEquals("Input Jack.0",
        TerminalLinker.getTerminal("diy://component/Input+Jack.0", COMPONENT));
    assertEquals("Input Jack", TerminalLinker.getComponentId("Input Jack.0"));
  }

  @Test
  public void renamesWithoutLinking() {
    assertEquals("C3 pin 2 \u2194 Q1 C; Fix: move it to Q1 B.",
        TerminalLinker.rename("C3.1 \u2194 Q1.2 (C); Fix: move it to Q1.1.",
            Map.of("C3.1", "2", "Q1.2", "C", "Q1.1", "B"), PIN));
  }

  private static String link(String html, Map<String, String> nodeNames) {
    return TerminalLinker.link(html,
        new TerminalLinker.Terminals(nodeNames, nodeNames.keySet()), NET, COMPONENT, "%s net",
        PIN);
  }
}
