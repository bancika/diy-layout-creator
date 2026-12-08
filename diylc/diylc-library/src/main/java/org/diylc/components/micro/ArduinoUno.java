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

import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;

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
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.BomPolicy;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("Control point 0 is the reserved first pin of the power header on the bottom edge (NC, or "
    + "BOOT on R4_MINIMA and R4_WIFI). With 'Orientation' DEFAULT the power header and A0-A5 run "
    + "right from it, and the digital header runs along the top edge 1.9in above it, numbered "
    + "right to left from D0")
@AiNote("Netlist names are D0-D13, A0-A5, 3.3V, 5V, VIN, IOREF, RESET, AREF, SDA and SCL; the "
    + "board prints RX0, TX1, ~3, 3V3 and bare numbers. SDA and SCL are separate nodes from A4 "
    + "and A5 (from D2 and D3 on LEONARDO), and the ICSP pins (MISO, SCK, MOSI, RST_ICSP and the "
    + "*_16U2 header) from the header pins. The main ICSP header's 5V_1 and GND_4 join 5V and "
    + "GND")
@AiNote("Only REV3 and R4_WIFI have the second ICSP header (*_16U2). R4_WIFI adds an OFF, GND, "
    + "VRTC header whose GND joins the board ground, and R4_MINIMA's SWD connector is a single "
    + "control point named SWD")
@ComponentDescriptor(name = "Arduino Uno", category = "Controllers",
    author = "Branislav Stojkovic",
    description = "Arduino Uno R3 / R4 WiFi / R4 Minima / Leonardo Microcontroller Board",
    instanceNamePrefix = "MCU", zOrder = IDIYComponent.BOARD,
    bomPolicy = BomPolicy.SHOW_ONLY_TYPE_NAME, keywordPolicy = KeywordPolicy.SHOW_TYPE_NAME,
    enableCache = true)
public class ArduinoUno extends AbstractMakerBoard {

  private static final long serialVersionUID = 1L;

  private ArduinoUnoVersion version = ArduinoUnoVersion.REV3;

  public static Size BOARD_WIDTH = new Size(68.6d, SizeUnit.mm);
  public static Size BOARD_HEIGHT = new Size(53.4d, SizeUnit.mm);

  // Top left corner of the Minima's 10-pin SWD connector, measured from the board's top left corner
  public static Size SWD_X = new Size(61.0d, SizeUnit.mm);
  public static Size SWD_Y = new Size(9.5d, SizeUnit.mm);
  public static Size SWD_WIDTH = new Size(2.5d, SizeUnit.mm);
  public static Size SWD_HEIGHT = new Size(6.0d, SizeUnit.mm);

  // Pin names in sequence (44 pins total)
  public static final String[] PIN_NAMES = new String[] {
      // Power Header (0..7)
      "NC", "IOREF", "RESET", "3.3V", "5V", "GND_1", "GND_2", "VIN",
      // Analog Header (8..13)
      "A0", "A1", "A2", "A3", "A4", "A5",
      // Digital Low (14..21)
      "D0 (RX)", "D1 (TX)", "D2", "D3 (~)", "D4", "D5 (~)", "D6 (~)", "D7",
      // Digital High (22..31)
      "D8", "D9 (~)", "D10 (~)", "D11 (~)", "D12", "D13", "GND_3", "AREF", "SDA", "SCL",
      // Main ICSP Header (32..37, ATmega328P)
      "MISO", "5V_1 (ICSP)", "SCK", "MOSI", "RST_ICSP", "GND_4 (ICSP)",
      // Top-Left ICSP Header (38..43, ATmega16U2)
      "MISO_16U2", "5V_16U2", "SCK_16U2", "MOSI_16U2", "RST_16U2", "GND_16U2"
  };

  // What the board actually prints next to the headers, which is not the node name: both grounds
  // of the power header are silkscreened "GND", the supply is "3V3" rather than "3.3V", the digital
  // pins carry bare numbers with a "~" on the PWM-capable ones, and the reserved first power pin is
  // left blank. The ICSP pins are printed nowhere on the board, so their entries only keep this
  // array parallel to PIN_NAMES.
  public static final String[] SILK_NAMES = new String[] {
      // Power Header (0..7)
      "", "IOREF", "RESET", "3V3", "5V", "GND", "GND", "VIN",
      // Analog Header (8..13)
      "A0", "A1", "A2", "A3", "A4", "A5",
      // Digital Low (14..21)
      "RX0", "TX1", "2", "~3", "4", "~5", "~6", "7",
      // Digital High (22..31)
      "8", "~9", "~10", "~11", "12", "13", "GND", "AREF", "SDA", "SCL",
      // Main ICSP Header (32..37)
      "MISO", "5V", "SCK", "MOSI", "RST", "GND",
      // Top-Left ICSP Header (38..43)
      "MISO", "5V", "SCK", "MOSI", "RST", "GND"
  };

  // The Leonardo has no ATmega16U2 - the 32U4 speaks USB natively - so it carries only the main
  // ICSP header, and I2C is shared with D2 / D3 rather than living solely on A4 / A5.
  public static final String[] PIN_NAMES_LEONARDO = new String[] {
      // Power Header (0..7)
      "NC", "IOREF", "RESET", "3.3V", "5V", "GND_1", "GND_2", "VIN",
      // Analog Header (8..13)
      "A0", "A1", "A2", "A3", "A4", "A5",
      // Digital Low (14..21)
      "D0 (RX)", "D1 (TX)", "D2 (SDA)", "D3 (~, SCL)", "D4", "D5 (~)", "D6 (~)", "D7",
      // Digital High (22..31)
      "D8", "D9 (~)", "D10 (~)", "D11 (~)", "D12", "D13", "GND_3", "AREF", "SDA", "SCL",
      // Main ICSP Header (32..37, ATmega32U4)
      "MISO", "5V_1 (ICSP)", "SCK", "MOSI", "RST_ICSP", "GND_4 (ICSP)"
  };

  public static final String[] SILK_NAMES_LEONARDO = new String[] {
      // Power Header (0..7)
      "", "IOREF", "RESET", "3V3", "5V", "GND", "GND", "VIN",
      // Analog Header (8..13)
      "A0", "A1", "A2", "A3", "A4", "A5",
      // Digital Low (14..21)
      "RX0", "TX1", "2", "~3", "4", "~5", "~6", "7",
      // Digital High (22..31)
      "8", "~9", "~10", "~11", "12", "13", "GND", "AREF", "SDA", "SCL",
      // Main ICSP Header (32..37)
      "MISO", "5V", "SCK", "MOSI", "RST", "GND"
  };

  // The Minima has no USB bridge chip either - the RA4M1 has native USB - so it drops the second
  // ICSP header, and without the WiFi module it has no OFF / GND / VRTC header. In their place it
  // carries a 10-pin SWD debug connector in the top right corner, modelled as a single node.
  public static final String[] PIN_NAMES_R4_MINIMA = new String[] {
      // Power Header (0..7)
      "BOOT", "IOREF", "RESET", "3.3V", "5V", "GND_1", "GND_2", "VIN",
      // Analog Header (8..13)
      "A0", "A1", "A2", "A3", "A4", "A5",
      // Digital Low (14..21)
      "D0 (RX)", "D1 (TX)", "D2", "D3 (~)", "D4", "D5 (~)", "D6 (~)", "D7",
      // Digital High (22..31)
      "D8", "D9 (~)", "D10 (~)", "D11 (~)", "D12", "D13", "GND_3", "AREF", "SDA", "SCL",
      // Main ICSP Header (32..37, RA4M1)
      "MISO", "5V_1 (ICSP)", "SCK", "MOSI", "RST_ICSP", "GND_4 (ICSP)",
      // SWD Connector (38)
      "SWD"
  };

  // Both R4 boards use the power header pin the R3 leaves reserved to select boot mode, and print
  // "BOOT" next to it
  public static final String[] SILK_NAMES_R4_MINIMA = new String[] {
      // Power Header (0..7)
      "BOOT", "IOREF", "RESET", "3V3", "5V", "GND", "GND", "VIN",
      // Analog Header (8..13)
      "A0", "A1", "A2", "A3", "A4", "A5",
      // Digital Low (14..21)
      "RX0", "TX1", "2", "~3", "4", "~5", "~6", "7",
      // Digital High (22..31)
      "8", "~9", "~10", "~11", "12", "13", "GND", "AREF", "SDA", "SCL",
      // Main ICSP Header (32..37)
      "MISO", "5V", "SCK", "MOSI", "RST", "GND",
      // SWD Connector (38)
      "SWD"
  };

  public static final String[] SILK_NAMES_R4_WIFI = new String[] {
      // Power Header (0..7)
      "BOOT", "IOREF", "RESET", "3V3", "5V", "GND", "GND", "VIN",
      // Analog Header (8..13)
      "A0", "A1", "A2", "A3", "A4", "A5",
      // Digital Low (14..21)
      "RX0", "TX1", "2", "~3", "4", "~5", "~6", "7",
      // Digital High (22..31)
      "8", "~9", "~10", "~11", "12", "13", "GND", "AREF", "SDA", "SCL",
      // Main ICSP Header (32..37)
      "MISO", "5V", "SCK", "MOSI", "RST", "GND",
      // Top-Left ICSP Header (38..43)
      "MISO", "5V", "SCK", "MOSI", "RST", "GND",
      // RTC Header (44..46)
      "OFF", "GND", "VRTC"
  };

  public ArduinoUno() {
    super();
    this.bodyColor = ARDUINO_TEAL;
    updateControlPoints();
  }

  @EditableProperty(name = "Version")
  public ArduinoUnoVersion getVersion() {
    if (version == null) {
      version = ArduinoUnoVersion.REV3;
    }
    return version;
  }

  public void setVersion(ArduinoUnoVersion version) {
    this.version = version;
    // The two generations are different colours, but the board follows the version only while its
    // colour is still one of ours; a colour the user chose survives a version switch.
    if (ARDUINO_TEAL.equals(bodyColor) || ARDUINO_BLUE.equals(bodyColor)) {
      this.bodyColor = isR4() ? ARDUINO_BLUE : ARDUINO_TEAL;
    }
    updateControlPoints();
    invalidateCache();
  }

  @Override
  protected String getVariantLabel() {
    return getVersion().toString();
  }

  /**
   * True for the Renesas RA4M1 generation, which shares a USB-C connector and the RA4M1 in place of
   * the ATmega328P.
   */
  private boolean isR4() {
    return getVersion() == ArduinoUnoVersion.R4_WIFI || getVersion() == ArduinoUnoVersion.R4_MINIMA;
  }

  /**
   * The second 2x3 ICSP header belongs to the USB bridge chip. The Leonardo's 32U4 and the Minima's
   * RA4M1 speak USB natively, so neither board carries it.
   */
  private boolean hasBridgeIcspHeader() {
    return getVersion() == ArduinoUnoVersion.REV3 || getVersion() == ArduinoUnoVersion.R4_WIFI;
  }

  private String[] getPinNames() {
    switch (getVersion()) {
      case LEONARDO:
        return PIN_NAMES_LEONARDO;
      case R4_MINIMA:
        return PIN_NAMES_R4_MINIMA;
      default:
        return PIN_NAMES;
    }
  }

  private String[] getSilkNames() {
    switch (getVersion()) {
      case LEONARDO:
        return SILK_NAMES_LEONARDO;
      case R4_MINIMA:
        return SILK_NAMES_R4_MINIMA;
      case R4_WIFI:
        return SILK_NAMES_R4_WIFI;
      default:
        return SILK_NAMES;
    }
  }

  @Override
  protected String getSilkPinLabel(int index) {
    String[] silkNames = getSilkNames();
    if (index >= 0 && index < silkNames.length) {
      return silkNames[index];
    }
    return super.getSilkPinLabel(index);
  }

  @Override
  public String getControlPointNodeName(int index) {
    // The WiFi shares the R3 pin table except for the reserved power header pin, which both R4
    // boards use for boot mode selection - the Minima says so in its own table
    if (index == 0 && getVersion() == ArduinoUnoVersion.R4_WIFI) {
      return "BOOT";
    }
    String[] pinNames = getPinNames();
    if (index >= 0 && index < pinNames.length) {
      return pinNames[index];
    }
    if (getVersion() == ArduinoUnoVersion.R4_WIFI) {
      if (index == 44) return "OFF";
      if (index == 45) return "GND";
      if (index == 46) return "VRTC";
    }
    return "Pin " + (index + 1);
  }

  private double[][] getRelativeOffsets() {
    double spacing = PIN_SPACING.convertToPixels(); // 20px for 0.1" (100 mils)
    double gap02 = new Size(0.2d, SizeUnit.in).convertToPixels(); // 40px for 0.2"

    // Reference: Pin 0 (NC) is at (boardX + 220.0, boardY + 400.0) [1100 mils, 100 mils from bottom-left]
    // Board is 539.78px wide, 419.78px high
    // Only the WiFi adds the OFF / GND / VRTC header on top of the names listed for the version
    int numPins =
        getVersion() == ArduinoUnoVersion.R4_WIFI ? PIN_NAMES.length + 3 : getPinNames().length;
    double[][] relativeOffsets = new double[numPins][2];

    // Power header pins 0..7 (bottom left row)
    for (int i = 0; i < 8; i++) {
      relativeOffsets[i][0] = i * spacing;
      relativeOffsets[i][1] = 0;
    }
    // Analog pins 8..13 (bottom right row, separated from VIN by 0.2" = 40px)
    double analogStartX = 7 * spacing + gap02; // 180px
    for (int i = 0; i < 6; i++) {
      relativeOffsets[8 + i][0] = analogStartX + i * spacing;
      relativeOffsets[8 + i][1] = 0;
    }
    // Digital Low pins 14..21 (top right row: D0..D7)
    double topRowY = -new Size(1.9d, SizeUnit.in).convertToPixels(); // -380px
    double d0X = new Size(1.4d, SizeUnit.in).convertToPixels(); // 280px (aligns with A5)
    for (int i = 0; i < 8; i++) {
      relativeOffsets[14 + i][0] = d0X - i * spacing;
      relativeOffsets[14 + i][1] = topRowY;
    }
    // Digital High pins 22..31 (top left row: D8..D13, GND, AREF, SDA, SCL)
    // Gap between D7 (140px) and D8 is 0.16" = 32px
    double d7X = 7 * spacing; // 140px
    double d7d8Gap = new Size(0.16d, SizeUnit.in).convertToPixels(); // 32px
    double d8X = d7X - d7d8Gap; // 108px
    for (int i = 0; i < 10; i++) {
      relativeOffsets[22 + i][0] = d8X - i * spacing;
      relativeOffsets[22 + i][1] = topRowY;
    }
    // Main ICSP header (2x3 pins, 32..37) located on right side of board
    double icspX = new Size(1.405d, SizeUnit.in).convertToPixels(); // 281.0 px
    double icspY = -new Size(1.1d, SizeUnit.in).convertToPixels();  // -220.0 px
    relativeOffsets[32] = new double[] {icspX, icspY};
    relativeOffsets[33] = new double[] {icspX + spacing, icspY};
    relativeOffsets[34] = new double[] {icspX, icspY + spacing};
    relativeOffsets[35] = new double[] {icspX + spacing, icspY + spacing};
    relativeOffsets[36] = new double[] {icspX, icspY + 2 * spacing};
    relativeOffsets[37] = new double[] {icspX + spacing, icspY + 2 * spacing};

    // Top-Left ICSP header (2x3 pins, 38..43) for ATmega16U2
    if (hasBridgeIcspHeader()) {
      double icsp2X = -new Size(0.28d, SizeUnit.in).convertToPixels(); // -56.0 px
      // far enough below the digital header for its rotated pin names to fit above the connector
      double icsp2Y = -new Size(1.77d, SizeUnit.in).convertToPixels()
          + new Size(3.5d, SizeUnit.mm).convertToPixels();
      relativeOffsets[38] = new double[] {icsp2X, icsp2Y};
      relativeOffsets[39] = new double[] {icsp2X, icsp2Y + spacing};
      relativeOffsets[40] = new double[] {icsp2X - spacing, icsp2Y};
      relativeOffsets[41] = new double[] {icsp2X - spacing, icsp2Y + spacing};
      relativeOffsets[42] = new double[] {icsp2X - 2 * spacing, icsp2Y};
      relativeOffsets[43] = new double[] {icsp2X - 2 * spacing, icsp2Y + spacing};
    }

    if (getVersion() == ArduinoUnoVersion.R4_WIFI) {
      relativeOffsets[44] = new double[] {-4 * spacing, 0}; // OFF
      relativeOffsets[45] = new double[] {-3 * spacing, 0}; // GND
      relativeOffsets[46] = new double[] {-2 * spacing, 0}; // VRTC
    }

    // The SWD connector (38) gets a single point in the middle of its body, the way the Pi models
    // its flat-flex connectors, rather than ten points 1.27mm apart that nothing could reach
    if (getVersion() == ArduinoUnoVersion.R4_MINIMA) {
      relativeOffsets[38] = new double[] {
          SWD_X.convertToPixels() + SWD_WIDTH.convertToPixels() / 2.0
              - new Size(1.1d, SizeUnit.in).convertToPixels(),
          SWD_Y.convertToPixels() + SWD_HEIGHT.convertToPixels() / 2.0
              - new Size(2.0d, SizeUnit.in).convertToPixels()};
    }

    return relativeOffsets;
  }

  @Override
  protected void updateControlPoints() {
    rotatePoints(controlPoints[0], getRelativeOffsets());
  }

  @Override
  public Shape getBodyShape() {
    Point2D p0 = controlPoints[0];
    double x = p0.getX();
    double y = p0.getY();
    double boardX = x - new Size(1.1d, SizeUnit.in).convertToPixels();
    double boardY = y - new Size(2.0d, SizeUnit.in).convertToPixels();

    double boardW = BOARD_WIDTH.convertToPixels();
    double boardH = BOARD_HEIGHT.convertToPixels();

    double notchInset = new Size(0.1d, SizeUnit.in).convertToPixels();
    double topCutoff = new Size(0.16d, SizeUnit.in).convertToPixels();
    double y12 = new Size(0.06d, SizeUnit.in).convertToPixels();
    double y102 = new Size(0.51d, SizeUnit.in).convertToPixels();
    double y122 = new Size(0.61d, SizeUnit.in).convertToPixels();
    double y380 = new Size(1.9d, SizeUnit.in).convertToPixels();
    double y400 = new Size(2.0d, SizeUnit.in).convertToPixels();
    double cornerRadius = new Size(1.0d, SizeUnit.mm).convertToPixels();
    double c1 = cornerRadius * (1 - 0.5523);
    double c2 = cornerRadius * 0.5523;
    double y412 = boardH - cornerRadius;

    Path2D.Double path = new Path2D.Double();
    path.moveTo(boardX + boardW - topCutoff, boardY);
    path.lineTo(boardX + boardW - notchInset, boardY + y12);
    path.lineTo(boardX + boardW - notchInset, boardY + y102);
    path.lineTo(boardX + boardW, boardY + y122);
    path.lineTo(boardX + boardW, boardY + y380);
    path.lineTo(boardX + boardW - notchInset, boardY + y400);
    path.lineTo(boardX + boardW - notchInset, boardY + y412);
    path.curveTo(boardX + boardW - notchInset, boardY + boardH - c1, boardX + boardW - notchInset - c2, boardY + boardH, boardX + boardW - notchInset - cornerRadius, boardY + boardH);
    path.lineTo(boardX + cornerRadius, boardY + boardH);
    path.curveTo(boardX + c1, boardY + boardH, boardX, boardY + boardH - c1, boardX, boardY + boardH - cornerRadius);
    path.lineTo(boardX, boardY + cornerRadius);
    path.curveTo(boardX, boardY + c1, boardX + c1, boardY, boardX + cornerRadius, boardY);
    path.lineTo(boardX + boardW - topCutoff, boardY);
    path.closePath();
    return path;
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

    double boardX = x - new Size(1.1d, SizeUnit.in).convertToPixels();
    double boardY = y - new Size(2.0d, SizeUnit.in).convertToPixels();

    Shape boardShape = getBodyShape();

    Composite oldComposite = applyAlpha(g2d, componentState);

    context.getObserver().startTracking();
    g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : bodyColor);
    g2d.fill(boardShape);
    context.getObserver().stopTracking();

    g2d.setColor(getFinalBorderColor(componentState, context));
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1.5f));
    g2d.draw(boardShape);

    if (!context.isOutlineMode()) {
      double holeDiameter = new Size(0.12d, SizeUnit.in).convertToPixels();
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(0.6d, SizeUnit.in).convertToPixels(), boardY + new Size(0.1d, SizeUnit.in).convertToPixels(), holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(0.55d, SizeUnit.in).convertToPixels(), boardY + new Size(2.0d, SizeUnit.in).convertToPixels(), holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(2.6d, SizeUnit.in).convertToPixels(), boardY + new Size(0.7d, SizeUnit.in).convertToPixels(), holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(2.6d, SizeUnit.in).convertToPixels(), boardY + new Size(1.8d, SizeUnit.in).convertToPixels(), holeDiameter);

      if (isR4()) {
        double usbCW = USB_C_WIDTH.convertToPixels();
        double usbCL = USB_C_LENGTH.convertToPixels();
        double usbCY = boardY + new Size(15.5d, SizeUnit.mm).convertToPixels() - usbCW / 2.0;
        MakerBoardPainter.drawUsbC(g2d, boardX - USB_C_OVERHANG.convertToPixels(), usbCY, usbCL, usbCW, "USB-C");
      } else if (getVersion() == ArduinoUnoVersion.LEONARDO) {
        double microW = USB_MICRO_LENGTH.convertToPixels();
        double microH = USB_MICRO_WIDTH.convertToPixels();
        double microY = boardY + new Size(0.6d, SizeUnit.in).convertToPixels() - microH / 2.0;
        MakerBoardPainter.drawMicroUsb(g2d, boardX - USB_MICRO_OVERHANG.convertToPixels(), microY, microW, microH, "USB");
      } else {
        MakerBoardPainter.drawUsbB(g2d, boardX - USB_B_OVERHANG.convertToPixels(),
            boardY + new Size(0.375d, SizeUnit.in).convertToPixels(),
            USB_B_LENGTH.convertToPixels(),
            USB_B_WIDTH.convertToPixels(), "USB");
      }

      MakerBoardPainter.drawChip(g2d, boardX - new Size(0.07d, SizeUnit.in).convertToPixels(),
          boardY + new Size(1.615d, SizeUnit.in).convertToPixels(),
          new Size(0.52d, SizeUnit.in).convertToPixels(),
          new Size(0.355d, SizeUnit.in).convertToPixels(), "DC IN");

      if (isR4()) {
        double boardW = BOARD_WIDTH.convertToPixels();
        double boardH = BOARD_HEIGHT.convertToPixels();

        // The Minima is the same board without the radio: no antenna and no ESP32-S3 module
        if (getVersion() == ArduinoUnoVersion.R4_WIFI) {
          double antW = new Size(5d, SizeUnit.mm).convertToPixels();
          double antH = new Size(15d, SizeUnit.mm).convertToPixels();
          double antX = boardX;
          double antY = boardY + boardH - new Size(13.5d, SizeUnit.mm).convertToPixels() - antH;
          MakerBoardPainter.drawPcbAntenna(g2d, antX, antY, antW, antH);

          double s3W = new Size(14d, SizeUnit.mm).convertToPixels();
          double s3H = new Size(14d, SizeUnit.mm).convertToPixels();
          double s3X = boardX + new Size(5.5d, SizeUnit.mm).convertToPixels();
          double s3Y = boardY + boardH - new Size(14.0d, SizeUnit.mm).convertToPixels() - s3H;
          MakerBoardPainter.drawMetalConnector(g2d, s3X, s3Y, s3W, s3H, "ESP32-S3");
        }

        double raW = new Size(10d, SizeUnit.mm).convertToPixels();
        double raH = new Size(10d, SizeUnit.mm).convertToPixels();
        // The Minima carries the RA4M1 further from the top right corner than the WiFi does
        boolean minima = getVersion() == ArduinoUnoVersion.R4_MINIMA;
        double raShiftX = minima ? new Size(8d, SizeUnit.mm).convertToPixels() : 0;
        double raShiftY = minima ? new Size(4.5d, SizeUnit.mm).convertToPixels() : 0;
        double raX = boardX + boardW - new Size(11.5d, SizeUnit.mm).convertToPixels() - raW - raShiftX;
        double raY = boardY + new Size(12d, SizeUnit.mm).convertToPixels() + raShiftY;
        MakerBoardPainter.drawChip(g2d, raX, raY, raW, raH, "RA4M1");

        if (getVersion() == ArduinoUnoVersion.R4_MINIMA) {
          double swdW = SWD_WIDTH.convertToPixels();
          double swdH = SWD_HEIGHT.convertToPixels();
          double swdX = boardX + SWD_X.convertToPixels();
          double swdY = boardY + SWD_Y.convertToPixels();
          MakerBoardPainter.drawFpcConnector(g2d, swdX, swdY, swdW, swdH, true, "");

          g2d.setColor(SILK_COLOR);
          g2d.setFont(SILK_FONT_SMALL);
          StringUtils.drawCenteredText(g2d, "SWD", swdX + swdW / 2.0,
              swdY + swdH + new Size(1.5d, SizeUnit.mm).convertToPixels(),
              HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        }
      } else if (getVersion() == ArduinoUnoVersion.LEONARDO) {
        // The 32U4 is a square TQFP-44 where the R3 carries its DIP-28
        double chipSize = new Size(0.4d, SizeUnit.in).convertToPixels();
        MakerBoardPainter.drawChip(g2d, boardX + new Size(1.62d, SizeUnit.in).convertToPixels(),
            boardY + new Size(1.255d, SizeUnit.in).convertToPixels(), chipSize, chipSize, "32U4");
      } else {
        MakerBoardPainter.drawChip(g2d, boardX + new Size(1.095d, SizeUnit.in).convertToPixels(),
            boardY + new Size(1.345d, SizeUnit.in).convertToPixels(),
            new Size(1.46d, SizeUnit.in).convertToPixels(),
            new Size(0.22d, SizeUnit.in).convertToPixels(), "ATmega328P");
      }

      double btnW = BUTTON_WIDTH.convertToPixels();
      double btnH = BUTTON_LENGTH.convertToPixels();
      double btnX = boardX + new Size(0.235d, SizeUnit.in).convertToPixels() - btnW / 2.0;
      double btnY = boardY + new Size(0.1d, SizeUnit.in).convertToPixels();
      MakerBoardPainter.drawButton(g2d, btnX, btnY, btnW, btnH);

      g2d.setColor(SILK_COLOR);
      g2d.setFont(SILK_FONT_SMALL);
      StringUtils.drawCenteredText(g2d, "RST", btnX + btnW / 2.0,
          btnY + btnH + new Size(1.0d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

      // The Minima prints its branding lower, in the space the WiFi gives to the radio module
      double brandShiftY = getVersion() == ArduinoUnoVersion.R4_MINIMA
          ? new Size(24d, SizeUnit.mm).convertToPixels() : 0;

      MakerBoardLogos.drawArduinoLogo(g2d, boardX + new Size(1.26d, SizeUnit.in).convertToPixels() - new Size(3.0d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(0.4411d, SizeUnit.in).convertToPixels() - new Size(3.0d, SizeUnit.mm).convertToPixels() + brandShiftY);

      g2d.setColor(SILK_COLOR);
      
      double arduinoX = boardX + new Size(1.5d, SizeUnit.in).convertToPixels() - new Size(3.0d, SizeUnit.mm).convertToPixels();
      double arduinoY = boardY + new Size(0.775d, SizeUnit.in).convertToPixels() - new Size(4.0d, SizeUnit.mm).convertToPixels() + brandShiftY;
      g2d.setFont(SILK_FONT_TITLE);
      StringUtils.drawCenteredText(g2d, "ARDUINO", arduinoX, arduinoY, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      
      String subText = getVersion().toString().toUpperCase(Locale.ROOT);
      double subTextY = arduinoY + new Size(2.5d, SizeUnit.mm).convertToPixels();
      g2d.setFont(SILK_FONT_LARGE);
      StringUtils.drawCenteredText(g2d, subText, arduinoX, subTextY, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

      g2d.setFont(SILK_FONT_SMALL);
      // the header captions sit beyond the rotated pin names, which take up the space right next to
      // the headers themselves
      StringUtils.drawCenteredText(g2d, "POWER", boardX + new Size(1.45d, SizeUnit.in).convertToPixels(),
          boardY + new Size(1.75d, SizeUnit.in).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      StringUtils.drawCenteredText(g2d, "ANALOG IN", boardX + new Size(2.25d, SizeUnit.in).convertToPixels(),
          boardY + new Size(1.75d, SizeUnit.in).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      StringUtils.drawCenteredText(g2d, "DIGITAL (PWM ~)", boardX + new Size(2.05d, SizeUnit.in).convertToPixels(),
          boardY + new Size(0.34d, SizeUnit.in).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
          
      // Text above right-most 3x2 header (ICSP / SPI)
      String icspText = isR4() ? "SPI" : "ICSP";
      double icspLabelX = boardX + new Size(2.505d, SizeUnit.in).convertToPixels() + new Size(0.05d, SizeUnit.in).convertToPixels();
      double icspLabelY = boardY + new Size(0.9d, SizeUnit.in).convertToPixels() - new Size(2.5d, SizeUnit.mm).convertToPixels();
      StringUtils.drawCenteredText(g2d, icspText, icspLabelX, icspLabelY, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

      // Header pin names, printed above the power / analog row and below the digital row the way
      // they are silkscreened on the board
      double[][] relativeOffsets = getRelativeOffsets();
      drawRowPinLabels(g2d, x, y, relativeOffsets, 0, 14, false, SILK_COLOR);
      drawRowPinLabels(g2d, x, y, relativeOffsets, 14, 18, true, SILK_COLOR);
      if (getVersion() == ArduinoUnoVersion.R4_WIFI) {
        drawRowPinLabels(g2d, x, y, relativeOffsets, 44, 3, false, SILK_COLOR);
      }
    }

    g2d.setTransform(oldTx);

    // the Minima's SWD point sits inside the connector body drawn above and gets no header pin
    int headerPinCount = getVersion() == ArduinoUnoVersion.R4_MINIMA
        ? controlPoints.length - 1 : controlPoints.length;
    drawPinHeader(g2d, 0, headerPinCount, context.isOutlineMode(), context.getObserver());

    g2d.setComposite(oldComposite);
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    double boardX = 5;
    double boardY = 3;
    double boardW = width - boardX - 2;
    double boardH = height - 6;

    double usbW = 7;
    double usbH = 8;
    double usbX = 1;
    double usbY = boardY + 2;

    double dcW = 7;
    double dcH = 6;
    double dcX = 1;
    double dcY = boardY + boardH - dcH - 3;

    g2d.setColor(this.bodyColor);
    g2d.fill(new RoundRectangle2D.Double(boardX, boardY, boardW, boardH, 4, 4));
    g2d.setColor(this.bodyColor.darker());
    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    g2d.draw(new RoundRectangle2D.Double(boardX, boardY, boardW, boardH, 4, 4));

    g2d.setColor(USB_METAL_COLOR);
    g2d.fill(new RoundRectangle2D.Double(usbX, usbY, usbW, usbH, 2, 2));
    g2d.setColor(METAL_SHIELD_BORDER);
    g2d.draw(new RoundRectangle2D.Double(usbX, usbY, usbW, usbH, 2, 2));

    g2d.setColor(IC_BODY_COLOR);
    g2d.fill(new RoundRectangle2D.Double(dcX, dcY, dcW, dcH, 2, 2));
    g2d.setColor(Color.BLACK);
    g2d.draw(new RoundRectangle2D.Double(dcX, dcY, dcW, dcH, 2, 2));

    double scale = 15.0 / 95.56;
    double logoW = 95.56 * scale;
    double logoH = 45.33 * scale;
    double logoX = boardX + (boardW - logoW) / 2.0 + 1.0;
    double logoY = boardY + 3.5;
    MakerBoardLogos.drawArduinoLogo(g2d, logoX, logoY, scale);

    g2d.setColor(SILK_COLOR);
    String iconText = getVersion().toString().toUpperCase(Locale.ROOT).replace("UNO R4 ", "R4 ");
    int fontSize = Math.max(5, (int) Math.round(boardH * 0.20));
    g2d.setFont(ICON_FONT.deriveFont((float) fontSize));
    double textY = logoY + logoH + (boardY + boardH - (logoY + logoH)) / 2.0;
    double textX = boardX + (boardW / 2.0) + 0.5;
    StringUtils.drawCenteredText(g2d, iconText, textX, textY, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
  }

  public enum ArduinoUnoVersion {
    LEONARDO("Leonardo"),
    REV3("UNO R3"),
    R4_MINIMA("UNO R4 Minima"),
    R4_WIFI("UNO R4 WiFi");

    private String label;

    private ArduinoUnoVersion(String label) {
      this.label = label;
    }

    @Override
    public String toString() {
      return label;
    }
  }
}
