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
package org.diylc.utils;

import java.awt.*;

import org.diylc.core.Theme;

public class Constants {

  public static final int PIXELS_PER_INCH = 200;
  public static final double PIXEL_SIZE = 1d * PIXELS_PER_INCH /
      (GraphicsEnvironment.isHeadless() ? 96 : Toolkit.getDefaultToolkit().getScreenResolution());

  public static Color CANVAS_COLOR = Color.white;

  public static final Stroke DASHED_STROKE = new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
      new float[] {2.0f, 4.0f}, 0.0f);

  // matches the bundled Light theme, which exports and printouts are drawn in
  public static final Theme DEFAULT_THEME =
      new Theme("Light", Constants.CANVAS_COLOR, new Color(240, 240, 240), null, Color.black);

  public static final Color TRANSPARENT_COLOR = new Color(0, 0, 0, 0);

  public static final Color MULTI_VALUE_COLOR = Color.yellow;
}
