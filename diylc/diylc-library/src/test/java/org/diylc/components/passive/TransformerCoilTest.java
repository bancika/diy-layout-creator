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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.diylc.TestConfiguration;
import org.diylc.core.Project;
import org.diylc.serialization.ProjectFileManager;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TransformerCoilTest {

  // a coil as versions before the drawn shape was transient saved it, shape included
  private static final String OLD_PROJECT = "<?xml version=\"1.0\" encoding=\"UTF-8\" ?>\n"
      + "<project>\n"
      + "  <fileVersion>\n"
      + "    <major>3</major>\n"
      + "    <minor>57</minor>\n"
      + "    <build>0</build>\n"
      + "  </fileVersion>\n"
      + "  <components>\n"
      + "    <diylc.passive.TransformerCoil>\n"
      + "      <name>L1</name>\n"
      + "      <controlPoints>\n"
      + "        <point x=\"4.305\" y=\"2.6875\"/>\n"
      + "        <point x=\"4.305\" y=\"2.8875\"/>\n"
      + "      </controlPoints>\n"
      + "      <orientation>DEFAULT</orientation>\n"
      + "      <color hex=\"0000ff\"/>\n"
      + "      <tapSpacing value=\"0.2\" unit=\"in\"/>\n"
      + "      <body>\n"
      + "        <java.awt.geom.GeneralPath serialization=\"custom\">\n"
      + "          <unserializable-parents/>\n"
      + "          <java.awt.geom.Path2D_-Float>\n"
      + "            <default/>\n"
      + "            <byte>48</byte>\n"
      + "            <int>2</int>\n"
      + "            <int>4</int>\n"
      + "            <byte>1</byte>\n"
      + "            <byte>64</byte>\n"
      + "            <float>861.0</float>\n"
      + "            <float>537.5</float>\n"
      + "            <byte>65</byte>\n"
      + "            <float>886.0</float>\n"
      + "            <float>537.5</float>\n"
      + "            <byte>97</byte>\n"
      + "          </java.awt.geom.Path2D_-Float>\n"
      + "        </java.awt.geom.GeneralPath>\n"
      + "      </body>\n"
      + "    </diylc.passive.TransformerCoil>\n"
      + "  </components>\n"
      + "</project>\n";

  @Rule
  public TemporaryFolder folder = new TemporaryFolder();

  @Before
  public void setUp() {
    TestConfiguration.initialize();
  }

  @Test
  public void drawnShapeIsNotSaved() {
    TransformerCoil coil = new TransformerCoil();
    coil.getBody();

    assertFalse(ProjectFileManager.xStreamSerializer.toXML(coil).contains("<body>"));
  }

  @Test
  public void projectThatSavedTheShapeStillOpens() throws Exception {
    File file = folder.newFile("coil.diy");
    Files.write(file.toPath(), OLD_PROJECT.getBytes(StandardCharsets.UTF_8));

    List<String> warnings = new ArrayList<String>();
    Project project =
        new ProjectFileManager(null).readProjectFromFile(file.getAbsolutePath(), warnings);

    assertEquals(new ArrayList<String>(), warnings);
    assertEquals(1, project.getComponents().size());
    TransformerCoil coil = (TransformerCoil) project.getComponents().get(0);
    assertEquals(4.305 * 200, coil.getControlPoint(0).getX(), 0.001);
  }
}
