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
package org.diylc.presenter;

import java.awt.Color;
import java.awt.image.BufferedImage;

/**
 * Keeps component icons legible on dark look and feel themes. Icons are drawn with fixed colors,
 * mostly black and the schematic blue, which all but disappear on a dark background. Thin strokes
 * that lack contrast against the background are blended toward white, while filled bodies are left
 * as drawn because their fill already sets them apart. Light backgrounds are left alone: the icons
 * were designed for them, and darkening their bright pins and wires would misrepresent the parts.
 *
 * @author Branislav Stojkovic
 */
final class IconContrast {

  // contrast ratios as defined by WCAG, from 1 (identical) to 21 (black on white)
  private static final double MIN_CONTRAST = 3d;
  private static final double TARGET_CONTRAST = 5.5d;

  // background luminance below which white contrasts with it better than black does
  private static final double DARK_BACKGROUND_LUMINANCE = 0.18d;

  // a connected region larger than this multiple of its exposed edge is a filled body, not a
  // stroke or a glyph
  private static final double MAX_STROKE_THICKNESS = 1.6d;

  // a thin region with more than this share of opaque pixels around it is the border of a body
  private static final double MAX_OUTLINE_FILL = 0.35d;

  // fainter anti-aliasing pixels are not worth adjusting, and pixels below the opaque threshold
  // let the background show through next to a stroke
  private static final int MIN_VISIBLE_ALPHA = 24;
  private static final int MIN_OPAQUE_ALPHA = 64;

  private static final int BLEND_STEPS = 20;

  private IconContrast() {}

  /**
   * Returns a copy of the image with low-contrast strokes lifted against the given background, or
   * the image itself when the background is light or nothing needs to change.
   */
  static BufferedImage adapt(BufferedImage image, Color background) {
    double backgroundLuminance = luminance(background.getRGB());
    if (backgroundLuminance >= DARK_BACKGROUND_LUMINANCE) {
      return image;
    }
    int width = image.getWidth();
    int height = image.getHeight();
    int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);

    boolean[] faint = new boolean[pixels.length];
    for (int i = 0; i < pixels.length; i++) {
      faint[i] = pixels[i] >>> 24 >= MIN_VISIBLE_ALPHA
          && contrast(luminance(pixels[i]), backgroundLuminance) < MIN_CONTRAST;
    }

    int[] adapted = null;
    boolean[] visited = new boolean[pixels.length];
    int[] region = new int[pixels.length];
    int[] outerRing = new int[pixels.length];
    for (int start = 0; start < pixels.length; start++) {
      if (!faint[start] || visited[start]) {
        continue;
      }
      // flood fill the region of faint pixels, using the region array as the queue
      int size = 0;
      int edge = 0;
      region[size++] = start;
      visited[start] = true;
      for (int head = 0; head < size; head++) {
        int x = region[head] % width;
        int y = region[head] / width;
        boolean exposed = false;
        for (int dy = -1; dy <= 1; dy++) {
          for (int dx = -1; dx <= 1; dx++) {
            int nx = x + dx;
            int ny = y + dy;
            if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
              exposed = true;
              continue;
            }
            int n = ny * width + nx;
            if (pixels[n] >>> 24 < MIN_OPAQUE_ALPHA) {
              exposed = true;
            }
            if (faint[n] && !visited[n]) {
              visited[n] = true;
              region[size++] = n;
            }
          }
        }
        if (exposed) {
          edge++;
        }
      }
      if (edge == 0 || size > edge * MAX_STROKE_THICKNESS || isOutline(pixels, faint, region, size,
          start + 1, outerRing, width, height)) {
        continue;
      }
      if (adapted == null) {
        adapted = pixels.clone();
      }
      for (int k = 0; k < size; k++) {
        int i = region[k];
        adapted[i] = (pixels[i] & 0xff000000) | lift(pixels[i], backgroundLuminance);
      }
    }

    if (adapted == null) {
      return image;
    }
    BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    result.setRGB(0, 0, width, height, adapted, 0, width);
    return result;
  }

  /**
   * Relative luminance of an sRGB color, ignoring alpha.
   */
  static double luminance(int rgb) {
    return 0.2126 * linear((rgb >> 16) & 0xff) + 0.7152 * linear((rgb >> 8) & 0xff)
        + 0.0722 * linear(rgb & 0xff);
  }

  static double contrast(double luminance1, double luminance2) {
    return (Math.max(luminance1, luminance2) + 0.05) / (Math.min(luminance1, luminance2) + 0.05);
  }

  /**
   * Tells whether a thin region is the border of a filled body rather than a free-standing stroke,
   * by how much of the ring of pixels around it is opaque. The body's fill already separates it
   * from the background, and lifting its border would draw a halo around the part.
   */
  private static boolean isOutline(int[] pixels, boolean[] faint, int[] region, int size,
      int regionId, int[] outerRing, int width, int height) {
    int opaque = 0;
    int total = 0;
    for (int k = 0; k < size; k++) {
      int x = region[k] % width;
      int y = region[k] / width;
      for (int dy = -1; dy <= 1; dy++) {
        for (int dx = -1; dx <= 1; dx++) {
          int nx = x + dx;
          int ny = y + dy;
          if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
            continue;
          }
          int n = ny * width + nx;
          // every faint neighbour belongs to the region itself
          if (faint[n] || outerRing[n] == regionId) {
            continue;
          }
          outerRing[n] = regionId;
          total++;
          if (pixels[n] >>> 24 >= MIN_OPAQUE_ALPHA) {
            opaque++;
          }
        }
      }
    }
    return opaque > total * MAX_OUTLINE_FILL;
  }

  private static int lift(int rgb, double backgroundLuminance) {
    int result = rgb & 0xffffff;
    for (int step = 1; step <= BLEND_STEPS
        && contrast(luminance(result), backgroundLuminance) < TARGET_CONTRAST; step++) {
      result = blendWithWhite(rgb, (double) step / BLEND_STEPS);
    }
    return result;
  }

  private static int blendWithWhite(int rgb, double ratio) {
    int result = 0;
    for (int shift = 0; shift <= 16; shift += 8) {
      int channel = (rgb >> shift) & 0xff;
      result |= (int) Math.round(channel + (0xff - channel) * ratio) << shift;
    }
    return result;
  }

  private static double linear(int channel) {
    double value = channel / 255d;
    return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
  }
}
