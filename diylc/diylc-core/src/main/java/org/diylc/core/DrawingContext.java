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
package org.diylc.core;

/**
 * Everything a component needs to know about the drawing it is part of, beyond the
 * {@link java.awt.Graphics2D} it draws onto and its own selection state. One context is shared by
 * all components in a drawing, so components must not keep a reference to it.
 *
 * @author Branislav Stojkovic
 */
public final class DrawingContext {

  private final Project project;
  private final Theme theme;
  private final boolean outlineMode;
  private final boolean hiQuality;
  private final IDrawingObserver observer;

  public DrawingContext(Project project, Theme theme, boolean outlineMode, boolean hiQuality,
      IDrawingObserver observer) {
    this.project = project;
    this.theme = theme;
    this.outlineMode = outlineMode;
    this.hiQuality = hiQuality;
    this.observer = observer;
  }

  public Project getProject() {
    return project;
  }

  /**
   * The theme the drawing is made in. Exports use the light theme regardless of the one selected
   * for the canvas, so components must take theme colors from here rather than the configuration.
   */
  public Theme getTheme() {
    return theme;
  }

  public boolean isOutlineMode() {
    return outlineMode;
  }

  /**
   * Whether components should spend extra effort on detail, such as shading, at the expense of
   * drawing speed.
   */
  public boolean isHiQuality() {
    return hiQuality;
  }

  /**
   * The observer that tracks continuity areas and board sides, which components must notify while
   * drawing conductive or side-specific shapes.
   */
  public IDrawingObserver getObserver() {
    return observer;
  }

  /**
   * The same context reporting to a different observer, for drawing into a cache or another
   * output that tracks the drawing on its own.
   */
  public DrawingContext withObserver(IDrawingObserver observer) {
    return new DrawingContext(project, theme, outlineMode, hiQuality, observer);
  }
}
