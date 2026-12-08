/*
 * 
 * DIY Layout Creator (DIYLC).
 * Copyright (c) 2009-2025 held jointly by the individual authors.
 * 
 * This file is part of DIYLC.
 * 
 * DIYLC is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * DIYLC is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with DIYLC.  If not, see <http://www.gnu.org/licenses/>.
 * 
 */
package org.diylc.components.micro;

import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.diylc.awt.StringUtils;
import org.diylc.common.HorizontalAlignment;
import org.diylc.common.ObjectCache;
import org.diylc.common.Orientation;
import org.diylc.common.VerticalAlignment;
import org.diylc.components.AbstractMakerBoard;
import org.diylc.components.MakerBoardLogos;
import org.diylc.components.MakerBoardPainter;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.IDrawingObserver;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("Control point 0 is GP0 (pin 1) at the top of the left row; the right row is 0.7in to its "
    + "right and runs from VBUS (pin 40) at the top down to pin 21. Points 40-42 are the SWD pads "
    + "SWCLK, GND_SWD and SWDIO")
@AiNote("Netlist names are GP0-GP28, VBUS, VSYS, 3V3, 3V3_EN, ADC_VREF and RUN; the eight GND_n "
    + "pins are one net, while 3V3_EN and GND_SWD are separate nodes")
@ComponentDescriptor(name = "Raspberry Pi Pico", category = "Controllers",
    author = "Branislav Stojkovic",
    description = "Raspberry Pi Pico / Pico W (RP2040) and Pico 2 / Pico 2 W (RP2350) Microcontroller Board",
    instanceNamePrefix = "MCU", zOrder = IDIYComponent.COMPONENT,
    bomPolicy = BomPolicy.SHOW_ONLY_TYPE_NAME, keywordPolicy = KeywordPolicy.SHOW_TYPE_NAME,
    enableCache = true)
public class RaspberryPiPico extends AbstractMakerBoard {

  private static final long serialVersionUID = 1L;

  public static Size BOARD_WIDTH = new Size(21.0d, SizeUnit.mm);
  public static Size BOARD_LENGTH = new Size(51.0d, SizeUnit.mm);

  public static Size PAD_SIZE = new Size(1.7d, SizeUnit.mm);
  public static Size HOLE_SIZE = new Size(0.8d, SizeUnit.mm);
  public static Size NOTCH_SIZE = new Size(0.9d, SizeUnit.mm);

  public static Size MOUNTING_HOLE_DIAMETER = new Size(2.1d, SizeUnit.mm);
  public static Size MOUNTING_HOLE_DISTANCE_X = new Size(11.4d, SizeUnit.mm);
  public static Size MOUNTING_HOLE_MARGIN_Y = new Size(2.0d, SizeUnit.mm);

  public static Size BOOTSEL_WIDTH = new Size(3.0d, SizeUnit.mm);
  public static Size BOOTSEL_LENGTH = new Size(4.0d, SizeUnit.mm);
  public static Size BOOTSEL_OFFSET_X = new Size(3.5d, SizeUnit.mm);
  public static Size BOOTSEL_OFFSET_Y = new Size(10.0d, SizeUnit.mm);
  public static Size BOOTSEL_LABEL_OFFSET = new Size(1.3d, SizeUnit.mm);
  // measured from the top edge of the chip up to the middle of the model name
  public static Size MODEL_LABEL_OFFSET = new Size(2.5d, SizeUnit.mm);

  public static Size DEBUG_PAD_OFFSET_X = new Size(7.38d, SizeUnit.mm);
  public static Size DEBUG_PAD_OFFSET_Y = new Size(19.8d, SizeUnit.mm);
  public static Size WIFI_WIDTH = new Size(12.0d, SizeUnit.mm);
  public static Size WIFI_LENGTH = new Size(11.0d, SizeUnit.mm);
  // measured from the bottom board edge to the center of the shield, not to its top edge
  public static Size WIFI_OFFSET_Y = new Size(12.2d, SizeUnit.mm);

  public static final String[] PIN_NAMES = new String[] {
      // Left row (pins 0..19)
      "GP0", "GP1", "GND_1", "GP2", "GP3", "GP4", "GP5", "GND_2", "GP6", "GP7",
      "GP8", "GP9", "GND_3", "GP10", "GP11", "GP12", "GP13", "GND_4", "GP14", "GP15",
      // Right row (pins 20..39)
      "VBUS", "VSYS", "GND_5", "3V3_EN", "3V3 (OUT)", "ADC_VREF", "GP28", "GND_6", "GP27", "GP26",
      "RUN", "GP22", "GND_7", "GP21", "GP20", "GP19", "GP18", "GND_8", "GP17", "GP16",
      // SWD debug pins (pins 40..42)
      "SWCLK", "GND_SWD", "SWDIO"
  };

  protected PicoVersion version = PicoVersion.PICO;
  protected boolean headers = false;

  public RaspberryPiPico() {
    super();
    this.bodyColor = RPI_GREEN;
    updateControlPoints();
  }

  @EditableProperty(name = "Version")
  public PicoVersion getVersion() {
    if (version == null) {
      version = PicoVersion.PICO;
    }
    return version;
  }

  public void setVersion(PicoVersion version) {
    this.version = version;
    updateControlPoints();
    invalidateCache();
  }

  @Override
  protected String getVariantLabel() {
    return getVersion().toString();
  }

  /**
   * True for the wireless variants, which carry the CYW43439 radio and move the SWD pads out of
   * the bottom edge to make room for it.
   */
  private boolean isW() {
    return getVersion() == PicoVersion.PICO_W || getVersion() == PicoVersion.PICO_2_W;
  }

  /**
   * True for the RP2350 generation, which is pin- and size-identical to the RP2040 boards.
   */
  private boolean isV2() {
    return getVersion() == PicoVersion.PICO_2 || getVersion() == PicoVersion.PICO_2_W;
  }

  @EditableProperty(name = "Headers")
  public boolean getHeaders() {
    return headers;
  }

  public void setHeaders(boolean headers) {
    this.headers = headers;
    invalidateCache();
  }

  @Override
  public String getControlPointNodeName(int index) {
    if (index >= 0 && index < PIN_NAMES.length) {
      return PIN_NAMES[index];
    }
    return "Pin " + (index + 1);
  }

  @Override
  protected void updateControlPoints() {
    Point2D firstPoint = controlPoints[0];
    double spacing = PIN_SPACING.convertToPixels();
    double rowSpacing = new Size(0.7d, SizeUnit.in).convertToPixels(); // 140px

    double[][] relativeOffsets = new double[PIN_NAMES.length][2];

    // Left row (0..19)
    for (int i = 0; i < 20; i++) {
      relativeOffsets[i][0] = 0;
      relativeOffsets[i][1] = i * spacing;
    }
    // Right row (20..39)
    for (int i = 0; i < 20; i++) {
      relativeOffsets[20 + i][0] = rowSpacing;
      relativeOffsets[20 + i][1] = i * spacing;
    }

    if (isW()) {
      double pin1OffsetX = new Size(1.61d, SizeUnit.mm).convertToPixels();
      double pin1OffsetY = new Size(1.37d, SizeUnit.mm).convertToPixels();
      double midX = BOARD_WIDTH.convertToPixels() - DEBUG_PAD_OFFSET_X.convertToPixels() - pin1OffsetX;
      double midY = BOARD_LENGTH.convertToPixels() - DEBUG_PAD_OFFSET_Y.convertToPixels() - pin1OffsetY;

      relativeOffsets[40][0] = midX - spacing;
      relativeOffsets[40][1] = midY;
      relativeOffsets[41][0] = midX;
      relativeOffsets[41][1] = midY;
      relativeOffsets[42][0] = midX + spacing;
      relativeOffsets[42][1] = midY;
    } else {
      // SWD Debug Header (40..42) at bottom center, aligned with bottom row of pins
      double swdX = rowSpacing / 2.0 - spacing;
      double swdY = 19 * spacing;
      for (int i = 0; i < 3; i++) {
        relativeOffsets[40 + i][0] = swdX + i * spacing;
        relativeOffsets[40 + i][1] = swdY;
      }
    }

    rotatePoints(firstPoint, relativeOffsets);
  }

  @Override
  public Shape getBodyShape() {
    Point2D p0 = controlPoints[0];
    double x = p0.getX();
    double y = p0.getY();
    double boardW = BOARD_WIDTH.convertToPixels();
    double boardH = BOARD_LENGTH.convertToPixels();
    double pin1OffsetX = new Size(1.61d, SizeUnit.mm).convertToPixels();
    double pin1OffsetY = new Size(1.37d, SizeUnit.mm).convertToPixels();
    double boardX = x - pin1OffsetX;
    double boardY = y - pin1OffsetY;

    Area boardArea = new Area(new Rectangle2D.Double(boardX, boardY, boardW, boardH));

    // the H variant ships with headers already soldered on and has plain edges instead of the
    // castellated ones
    if (!headers) {
      double spacing = PIN_SPACING.convertToPixels();
      double pinY = boardY + pin1OffsetY;
      subtractCastellationNotches(boardArea, pinY, 20, spacing, boardX);
      subtractCastellationNotches(boardArea, pinY, 20, spacing, boardX + boardW);
    }

    return boardArea;
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    if (checkPointsClipped(g2d.getClip())) {
      return;
    }

    Point2D p0 = controlPoints[0];
    double x = p0.getX();
    double y = p0.getY();

    AffineTransform oldTx = g2d.getTransform();
    if (orientation != Orientation.DEFAULT) {
      g2d.rotate(orientation.toRadians(), x, y);
    }

    double boardW = BOARD_WIDTH.convertToPixels();
    double boardH = BOARD_LENGTH.convertToPixels();
    double pin1OffsetX = new Size(1.61d, SizeUnit.mm).convertToPixels();
    double pin1OffsetY = new Size(1.37d, SizeUnit.mm).convertToPixels();
    double boardX = x - pin1OffsetX;
    double boardY = y - pin1OffsetY;

    Shape boardShape = getBodyShape();

    Composite oldComposite = applyAlpha(g2d, componentState);

    context.getObserver().startTracking();
    g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : bodyColor);
    g2d.fill(boardShape);

    g2d.setColor(getFinalBorderColor(componentState, context));
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1.5f));
    g2d.draw(boardShape);

    if (!context.isOutlineMode()) {
      // Mounting holes, 2mm in from the top and bottom edges and symmetrical around the center line
      double holeDiameter = MOUNTING_HOLE_DIAMETER.convertToPixels();
      double holeDistX = MOUNTING_HOLE_DISTANCE_X.convertToPixels() / 2.0;
      double holeMarginY = MOUNTING_HOLE_MARGIN_Y.convertToPixels();
      double holeCenterX = boardX + boardW / 2.0;
      double topHoleY = boardY + holeMarginY;
      double bottomHoleY = boardY + boardH - holeMarginY;
      MakerBoardPainter.drawMountingHole(g2d, holeCenterX - holeDistX, topHoleY, holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, holeCenterX + holeDistX, topHoleY, holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, holeCenterX - holeDistX, bottomHoleY, holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, holeCenterX + holeDistX, bottomHoleY, holeDiameter);

      double usbW = USB_MICRO_WIDTH.convertToPixels();
      double usbH = USB_MICRO_LENGTH.convertToPixels();
      double usbOverhang = new Size(1.3d, SizeUnit.mm).convertToPixels();
      MakerBoardPainter.drawMicroUsb(g2d, boardX + (boardW - usbW) / 2.0, boardY - usbOverhang, usbW, usbH, "USB");

      // BOOTSEL button, sitting left of the board center line
      double btnW = BOOTSEL_WIDTH.convertToPixels();
      double btnH = BOOTSEL_LENGTH.convertToPixels();
      double btnCenterX = boardX + boardW / 2.0 - BOOTSEL_OFFSET_X.convertToPixels();
      double btnX = btnCenterX - btnW / 2.0;
      double btnY = boardY + BOOTSEL_OFFSET_Y.convertToPixels();
      MakerBoardPainter.drawButton(g2d, btnX, btnY, btnW, btnH);

      // the label does not fit next to the button unless it is turned to read bottom to top,
      // the way the real board prints it
      g2d.setColor(SILK_COLOR);
      g2d.setFont(SILK_FONT_SMALL);
      double labelX = btnX - BOOTSEL_LABEL_OFFSET.convertToPixels();
      double labelY = btnY + btnH / 2.0;
      AffineTransform oldLabelTx = g2d.getTransform();
      g2d.rotate(-Math.PI / 2, labelX, labelY);
      StringUtils.drawCenteredText(g2d, "BOOTSEL", labelX, labelY, HorizontalAlignment.CENTER,
          VerticalAlignment.CENTER);
      g2d.setTransform(oldLabelTx);

      // RP2040 chip
      double chipSize = new Size(7.0d, SizeUnit.mm).convertToPixels();
      double chipX = boardX + (boardW - chipSize) / 2.0;
      double chipY = isW()
          ? boardY + new Size(23.0d, SizeUnit.mm).convertToPixels() - new Size(0.1d, SizeUnit.in).convertToPixels()
          : boardY + new Size(23.0d, SizeUnit.mm).convertToPixels();
      MakerBoardPainter.drawChip(g2d, chipX, chipY, chipSize, chipSize, isV2() ? "RP2350" : "RP2040");

      // Model name, in the gap the board leaves between the BOOTSEL button and the chip
      g2d.setColor(SILK_COLOR);
      g2d.setFont(SILK_FONT);
      StringUtils.drawCenteredText(g2d, getVersion().toString(), boardX + boardW / 2.0,
          chipY - MODEL_LABEL_OFFSET.convertToPixels(), HorizontalAlignment.CENTER,
          VerticalAlignment.CENTER);

      if (isW()) {
        double spacing = PIN_SPACING.convertToPixels();
        double midDebugX = boardX + boardW - DEBUG_PAD_OFFSET_X.convertToPixels();
        double midDebugY = boardY + boardH - DEBUG_PAD_OFFSET_Y.convertToPixels();

        // DEBUG silkscreen text above SWD pins
        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "DEBUG", midDebugX, midDebugY - new Size(2.2d, SizeUnit.mm).convertToPixels(),
            HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

        // Silkscreen outline box around 3 debug pins
        double boxMarginX = new Size(1.2d, SizeUnit.mm).convertToPixels();
        double boxMarginY = new Size(1.2d, SizeUnit.mm).convertToPixels();
        g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
        g2d.draw(new Rectangle2D.Double(
            midDebugX - spacing - boxMarginX,
            midDebugY - boxMarginY,
            2 * spacing + 2 * boxMarginX,
            2 * boxMarginY));

        // Shielded CYW43439 wireless module, occupying the spot the Pi logo takes on the
        // non-wireless boards
        double wifiW = WIFI_WIDTH.convertToPixels();
        double wifiH = WIFI_LENGTH.convertToPixels();
        double wifiX = boardX + (boardW - wifiW) / 2.0;
        double wifiY = boardY + boardH - WIFI_OFFSET_Y.convertToPixels() - wifiH / 2.0;
        MakerBoardPainter.drawMetalConnector(g2d, wifiX, wifiY, wifiW, wifiH, "");
      } else {
        // Raspberry Pi Logo at bottom of the board (~9mm height)
        double logoSize = new Size(9.0d, SizeUnit.mm).convertToPixels();
        double logoWidth = logoSize * 72.515 / 92.604;
        double logoX = boardX + (boardW - logoWidth) / 2.0;
        double logoY = boardY + new Size(35.5d, SizeUnit.mm).convertToPixels();
        MakerBoardLogos.drawRaspberryPiLogo(g2d, logoX, logoY, logoSize);

        // DEBUG silkscreen text above SWD pins
        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "DEBUG", boardX + boardW / 2.0, boardY + new Size(47.8d, SizeUnit.mm).convertToPixels(),
            HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      }
    }

    context.getObserver().stopTracking();

    if (!headers) {
      drawCastellatedPads(g2d, boardX, boardY, boardW, boardH, pin1OffsetX, pin1OffsetY,
          context.isOutlineMode(), context.getObserver());
    }

    g2d.setTransform(oldTx);

    if (headers) {
      drawPinHeader(g2d, 0, controlPoints.length, context.isOutlineMode(), context.getObserver());
    }

    g2d.setComposite(oldComposite);
  }

  @Override
  protected Size getCastellatedPadSize() {
    return PAD_SIZE;
  }

  @Override
  protected Size getCastellatedHoleSize() {
    return HOLE_SIZE;
  }

  @Override
  protected Size getCastellatedNotchSize() {
    return NOTCH_SIZE;
  }

  protected void drawCastellatedPads(Graphics2D g2d, double boardX, double boardY, double boardW, double boardH,
      double pin1OffsetX, double pin1OffsetY, boolean outlineMode, IDrawingObserver drawingObserver) {
    if (outlineMode) return;

    double spacing = PIN_SPACING.convertToPixels();
    int padD = getClosestOdd((int) Math.round(PAD_SIZE.convertToPixels()));
    int holeD = getClosestOdd((int) Math.round(HOLE_SIZE.convertToPixels()));
    double padR = padD / 2.0;
    double holeR = holeD / 2.0;
    double pinY = boardY + pin1OffsetY;
    double rightEdge = boardX + boardW;

    // Left row (pins 0..19) and right row (pins 20..39)
    drawCastellatedPads(g2d, boardX + pin1OffsetX, pinY, 20, spacing, boardX, outlineMode, drawingObserver);
    drawCastellatedPads(g2d, rightEdge - pin1OffsetX, pinY, 20, spacing, rightEdge, outlineMode,
        drawingObserver);

    drawingObserver.startTrackingContinuityArea(true);

    // SWD Debug Header (pins 40..42): standard round solder pads
    if (isW()) {
      double midX = boardX + boardW - DEBUG_PAD_OFFSET_X.convertToPixels();
      double midY = boardY + boardH - DEBUG_PAD_OFFSET_Y.convertToPixels();
      for (int i = 0; i < 3; i++) {
        double px = midX + (i - 1) * spacing;
        double py = midY;

        Area swdPadArea = new Area(new Ellipse2D.Double(px - padR, py - padR, padD, padD));
        swdPadArea.subtract(new Area(new Ellipse2D.Double(px - holeR, py - holeR, holeD, holeD)));

        g2d.setColor(PAD_COLOR);
        g2d.fill(swdPadArea);
        g2d.setColor(PAD_COLOR.darker());
        g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
        g2d.draw(swdPadArea);

        // Inner through-hole drill hole (white circle)
        g2d.setColor(Constants.CANVAS_COLOR);
        g2d.fill(new Ellipse2D.Double(px - holeR, py - holeR, holeD, holeD));
        g2d.setColor(PAD_COLOR.darker());
        g2d.draw(new Ellipse2D.Double(px - holeR, py - holeR, holeD, holeD));
      }
    } else {
      double swdX = boardX + (boardW - 2 * spacing) / 2.0;
      double swdY = boardY + pin1OffsetY + 19 * spacing;
      for (int i = 0; i < 3; i++) {
        double px = swdX + i * spacing;
        double py = swdY;

        Area swdPadArea = new Area(new Ellipse2D.Double(px - padR, py - padR, padD, padD));
        swdPadArea.subtract(new Area(new Ellipse2D.Double(px - holeR, py - holeR, holeD, holeD)));

        g2d.setColor(PAD_COLOR);
        g2d.fill(swdPadArea);
        g2d.setColor(PAD_COLOR.darker());
        g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
        g2d.draw(swdPadArea);

        // Inner through-hole drill hole (white circle)
        g2d.setColor(Constants.CANVAS_COLOR);
        g2d.fill(new Ellipse2D.Double(px - holeR, py - holeR, holeD, holeD));
        g2d.setColor(PAD_COLOR.darker());
        g2d.draw(new Ellipse2D.Double(px - holeR, py - holeR, holeD, holeD));
      }
    }

    drawingObserver.stopTrackingContinuityArea();
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.setColor(RPI_GREEN);
    g2d.fill(new RoundRectangle2D.Double(6, 2, width - 12, height - 4, 3, 3));
    g2d.setColor(RPI_GREEN.darker());
    g2d.draw(new RoundRectangle2D.Double(6, 2, width - 12, height - 4, 3, 3));

    g2d.setColor(PAD_COLOR);
    for (int y = 5; y <= height - 6; y += 3) {
      g2d.fillRect(6, y, 3, 2);
      g2d.fillRect(width - 9, y, 3, 2);
    }

    g2d.setColor(USB_METAL_COLOR);
    g2d.fillRect(11, 2, 10, 3);

    // RP2040 chip
    g2d.setColor(IC_BODY_COLOR);
    g2d.fillRect(11, 12, 10, 10);

    g2d.setColor(SILK_COLOR);
    g2d.setFont(ICON_FONT);
    StringUtils.drawCenteredText(g2d, "PICO", width / 2, height / 2 + 10, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
  }

  public enum PicoVersion {
    PICO("Pi Pico"),
    PICO_W("Pi Pico W"),
    PICO_2("Pi Pico 2"),
    PICO_2_W("Pi Pico 2 W");

    private final String label;

    PicoVersion(String label) {
      this.label = label;
    }

    @Override
    public String toString() {
      return label;
    }
  }
}
