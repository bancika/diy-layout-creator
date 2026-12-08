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
import java.awt.geom.*;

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
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.utils.Constants;

@AiNote("Control point 0 is GPIO header pin 1. With 'Orientation' DEFAULT the odd pins run right "
    + "from it and each even pin sits 0.1in above the odd pin before it, so control point n is "
    + "header pin n+1 for the 40 GPIO pins; points 40-43 are the 2x2 PoE header")
@AiNote("Netlist names are 3.3V, 5V, GND, ID_SD, ID_SC and GPIOn with any function, such as "
    + "GPIO2/SDA or GPIO14/TXD; all GND pins are one net, as are the 5V and the 3.3V pins. Points "
    + "44 and 45 are the DISP and CAM connectors on PI_3_B and PI_4_B; PI_5 has PCIe, MIPI 1, "
    + "MIPI 0 and UART at points 44-47")
@ComponentDescriptor(name = "Raspberry Pi", category = "Controllers",
    author = "Branislav Stojkovic", description = "Raspberry Pi 3/4/5 Single Board Computer with 40-pin GPIO",
    instanceNamePrefix = "SBC", zOrder = IDIYComponent.BOARD,
    bomPolicy = BomPolicy.SHOW_ONLY_TYPE_NAME, keywordPolicy = KeywordPolicy.SHOW_TYPE_NAME,
    enableCache = true)
public class RaspberryPi extends AbstractMakerBoard {

  private static final long serialVersionUID = 1L;

  public static Size BOARD_WIDTH = new Size(85.0d, SizeUnit.mm);
  public static Size BOARD_HEIGHT = new Size(56.0d, SizeUnit.mm);

  public static final String[] PIN_NAMES = new String[] {
      "3.3V (Pin 1)", "5V (Pin 2)",
      "GPIO2/SDA (Pin 3)", "5V (Pin 4)",
      "GPIO3/SCL (Pin 5)", "GND (Pin 6)",
      "GPIO4 (Pin 7)", "GPIO14/TXD (Pin 8)",
      "GND (Pin 9)", "GPIO15/RXD (Pin 10)",
      "GPIO17 (Pin 11)", "GPIO18 (Pin 12)",
      "GPIO27 (Pin 13)", "GND (Pin 14)",
      "GPIO22 (Pin 15)", "GPIO23 (Pin 16)",
      "3.3V (Pin 17)", "GPIO24 (Pin 18)",
      "GPIO10/MOSI (Pin 19)", "GND (Pin 20)",
      "GPIO9/MISO (Pin 21)", "GPIO25 (Pin 22)",
      "GPIO11/SCLK (Pin 23)", "GPIO8/CE0 (Pin 24)",
      "GND (Pin 25)", "GPIO7/CE1 (Pin 26)",
      "ID_SD (Pin 27)", "ID_SC (Pin 28)",
      "GPIO5 (Pin 29)", "GND (Pin 30)",
      "GPIO6 (Pin 31)", "GPIO12 (Pin 32)",
      "GPIO13 (Pin 33)", "GND (Pin 34)",
      "GPIO19 (Pin 35)", "GPIO16 (Pin 36)",
      "GPIO26 (Pin 37)", "GPIO20 (Pin 38)",
      "GND (Pin 39)", "GPIO21 (Pin 40)",
      "PoE TR0 (Pin 1)", "PoE TR1 (Pin 2)",
      "PoE TR2 (Pin 3)", "PoE TR3 (Pin 4)",
      "PCIe", "MIPI 1", "MIPI 0", "UART"
  };

  private RaspberryPiVersion version = RaspberryPiVersion.PI_5;

  @org.diylc.core.annotations.EditableProperty(name = "Version")
  public RaspberryPiVersion getVersion() {
    return version;
  }

  public void setVersion(RaspberryPiVersion version) {
    this.version = version;
    updateControlPoints();
    invalidateCache();
  }

  @Override
  protected String getVariantLabel() {
    RaspberryPiVersion version = getVersion();
    return version == null ? null : version.toString();
  }

  public RaspberryPi() {
    super();
    this.bodyColor = RPI_GREEN;
    updateControlPoints();
  }

  @Override
  public String getControlPointNodeName(int index) {
    if (index == 44 && version != RaspberryPiVersion.PI_5) {
      return "DISP";
    }
    if (index == 45 && version != RaspberryPiVersion.PI_5) {
      return "CAM";
    }
    if (index >= 0 && index < PIN_NAMES.length) {
      return PIN_NAMES[index];
    }
    return "Pin " + (index + 1);
  }

  @Override
  protected void updateControlPoints() {
    Point2D firstPoint = controlPoints[0];
    double spacing = PIN_SPACING.convertToPixels();

    // 2x20 header: Pin 1 at (0,0), Pin 2 at (0, -spacing), Pin 3 at (spacing, 0), Pin 4 at (spacing, -spacing)...
    int numPins = (version == RaspberryPiVersion.PI_5) ? PIN_NAMES.length : PIN_NAMES.length - 2;
    double[][] relativeOffsets = new double[numPins][2];
    for (int col = 0; col < 20; col++) {
      int pinOdd = col * 2;      // Pin 1, 3, 5... (bottom/inner row of header)
      int pinEven = col * 2 + 1; // Pin 2, 4, 6... (top/outer row of header)
      relativeOffsets[pinOdd][0] = col * spacing;
      relativeOffsets[pinOdd][1] = 0;
      relativeOffsets[pinEven][0] = col * spacing;
      relativeOffsets[pinEven][1] = -spacing;
    }

    // 2x2 PoE header (pins 40..43)
    double pin1OffsetX = new Size(8.37d, SizeUnit.mm).convertToPixels();
    double pin1OffsetY = new Size(3.5d, SizeUnit.mm).convertToPixels() + spacing / 2.0;
    double poeHoleY = (version == RaspberryPiVersion.PI_5) ? 52.5d : 3.5d;
    double poeDir = (version == RaspberryPiVersion.PI_5) ? -6.0d : 6.0d;
    double poeCenterX = new Size(61.5d, SizeUnit.mm).convertToPixels() - pin1OffsetX;
    double poeCenterY = new Size(poeHoleY + poeDir, SizeUnit.mm).convertToPixels() - pin1OffsetY;

    relativeOffsets[40] = new double[] {poeCenterX - spacing / 2.0, poeCenterY - spacing / 2.0};
    relativeOffsets[41] = new double[] {poeCenterX - spacing / 2.0, poeCenterY + spacing / 2.0};
    relativeOffsets[42] = new double[] {poeCenterX + spacing / 2.0, poeCenterY - spacing / 2.0};
    relativeOffsets[43] = new double[] {poeCenterX + spacing / 2.0, poeCenterY + spacing / 2.0};

    // Left edge connector (pin 44): PCIe for PI 5, MIPI (DISP) for PI 3 and 4
    double leftEdgeCenterX;
    double leftEdgeCenterY;
    if (version == RaspberryPiVersion.PI_5) {
      double pcieW = new Size(3.0d, SizeUnit.mm).convertToPixels();
      leftEdgeCenterX = new Size(0.1d, SizeUnit.in).convertToPixels() - new Size(1.0d, SizeUnit.mm).convertToPixels() + pcieW / 2.0 - pin1OffsetX;
      leftEdgeCenterY = new Size(1.0d, SizeUnit.in).convertToPixels() + new Size(0.75d, SizeUnit.mm).convertToPixels() - pin1OffsetY;
    } else {
      leftEdgeCenterX = new Size(4.0d, SizeUnit.mm).convertToPixels() - pin1OffsetX;
      leftEdgeCenterY = BOARD_HEIGHT.convertToPixels() - new Size(28.0d, SizeUnit.mm).convertToPixels() - pin1OffsetY;
    }
    relativeOffsets[44] = new double[] {leftEdgeCenterX, leftEdgeCenterY};

    // MIPI 1 (pin 45) and MIPI 0 (pin 46) connectors on bottom edge
    double camH = (version == RaspberryPiVersion.PI_5) ? 15.5d : 22.0d;
    double mipiH = new Size(camH, SizeUnit.mm).convertToPixels();
    double offset = (version == RaspberryPiVersion.PI_5) ? new Size(1.0d, SizeUnit.mm).convertToPixels() : 0.0d;
    double mipiCenterY = BOARD_HEIGHT.convertToPixels() - offset - mipiH / 2.0 - pin1OffsetY;
    double camXOffset = (version == RaspberryPiVersion.PI_4_B) ? 46.5d : 45.0d;
    double mipi1CenterX = (version == RaspberryPiVersion.PI_5) ? new Size(48.5d, SizeUnit.mm).convertToPixels() - pin1OffsetX : new Size(camXOffset, SizeUnit.mm).convertToPixels() - pin1OffsetX;
    relativeOffsets[45] = new double[] {mipi1CenterX, mipiCenterY};
    if (version == RaspberryPiVersion.PI_5) {
      double mipi0CenterX = new Size(54.5d, SizeUnit.mm).convertToPixels() - pin1OffsetX;
      relativeOffsets[46] = new double[] {mipi0CenterX, mipiCenterY};
      double uartCenterX = new Size(32.5d, SizeUnit.mm).convertToPixels() - pin1OffsetX;
      double uartCenterY = new Size(52.5d, SizeUnit.mm).convertToPixels() - pin1OffsetY;
      relativeOffsets[47] = new double[] {uartCenterX, uartCenterY};
    }

    rotatePoints(firstPoint, relativeOffsets);
  }

  @Override
  public Shape getBodyShape() {
    Point2D p0 = controlPoints[0];
    double x = p0.getX();
    double y = p0.getY();
    double boardW = BOARD_WIDTH.convertToPixels();
    double boardH = BOARD_HEIGHT.convertToPixels();
    double pin1OffsetX = new Size(8.37d, SizeUnit.mm).convertToPixels();
    double pin1OffsetY = new Size(3.5d, SizeUnit.mm).convertToPixels() + PIN_SPACING.convertToPixels() / 2.0;
    double boardX = x - pin1OffsetX;
    double boardY = y - pin1OffsetY;
    double cornerArc = new Size(6.0d, SizeUnit.mm).convertToPixels();
    return new RoundRectangle2D.Double(boardX, boardY, boardW, boardH, cornerArc, cornerArc);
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
    double boardH = BOARD_HEIGHT.convertToPixels();
    double pin1OffsetX = new Size(8.37d, SizeUnit.mm).convertToPixels();
    double pin1OffsetY = new Size(3.5d, SizeUnit.mm).convertToPixels() + PIN_SPACING.convertToPixels() / 2.0;
    double boardX = x - pin1OffsetX;
    double boardY = y - pin1OffsetY;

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
      // 4 Mounting holes (diameter 2.7mm, spaced 58mm apart horizontally and 49mm vertically)
      double holeDiameter = new Size(2.7d, SizeUnit.mm).convertToPixels();
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(3.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(3.5d, SizeUnit.mm).convertToPixels(), holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(3.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(52.5d, SizeUnit.mm).convertToPixels(), holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(61.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(3.5d, SizeUnit.mm).convertToPixels(), holeDiameter);
      MakerBoardPainter.drawMountingHole(g2d, boardX + new Size(61.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(52.5d, SizeUnit.mm).convertToPixels(), holeDiameter);

      double topDistFromBottom = (version == RaspberryPiVersion.PI_4_B) ? 45.75d : 47.0d;
      double midDistFromBottom = (version == RaspberryPiVersion.PI_4_B) ? 27.0d : 29.0d;
      double botDistFromBottom = (version == RaspberryPiVersion.PI_4_B) ? 9.0d : 10.25d;

      double topCenterY = 56.0d - topDistFromBottom;
      double middleCenterY = 56.0d - midDistFromBottom;
      double bottomCenterY = 56.0d - botDistFromBottom;
      
      double ethernetCenterY = (version == RaspberryPiVersion.PI_4_B) ? topCenterY : bottomCenterY;
      double topUsbCenterY = (version == RaspberryPiVersion.PI_4_B) ? bottomCenterY : topCenterY;

      MakerBoardPainter.drawUsbA(g2d, boardX + boardW - new Size(14.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(topUsbCenterY - 7.0d, SizeUnit.mm).convertToPixels(),
          USB_A_DUAL_LENGTH.convertToPixels(),
          new Size(14.0d, SizeUnit.mm).convertToPixels(), "USB 3.0");

      MakerBoardPainter.drawUsbA(g2d, boardX + boardW - new Size(14.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(middleCenterY - 7.0d, SizeUnit.mm).convertToPixels(),
          USB_A_DUAL_LENGTH.convertToPixels(),
          new Size(14.0d, SizeUnit.mm).convertToPixels(), "USB 2.0");

      MakerBoardPainter.drawMetalConnector(g2d, boardX + boardW - new Size(18.0d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(ethernetCenterY - 8.0d, SizeUnit.mm).convertToPixels(),
          new Size(21.0d, SizeUnit.mm).convertToPixels(),
          new Size(16.0d, SizeUnit.mm).convertToPixels(), "ETHERNET");

      double socW;
      double socH;
      double socX;
      double socY;
      if (version == RaspberryPiVersion.PI_5) {
        socW = new Size(17.0d, SizeUnit.mm).convertToPixels();
        socH = new Size(17.0d, SizeUnit.mm).convertToPixels();
        socX = boardX + new Size(32.5d, SizeUnit.mm).convertToPixels() - new Size(0.3d, SizeUnit.in).convertToPixels();
        socY = boardY + new Size(24.5d, SizeUnit.mm).convertToPixels();
      } else if (version == RaspberryPiVersion.PI_4_B) {
        socW = new Size(14.0d, SizeUnit.mm).convertToPixels();
        socH = new Size(14.0d, SizeUnit.mm).convertToPixels();
        socX = boardX + new Size(28.75d, SizeUnit.mm).convertToPixels() - socW / 2.0;
        socY = boardY + boardH - new Size(32.5d, SizeUnit.mm).convertToPixels() - socH / 2.0;
      } else {
        socW = new Size(14.0d, SizeUnit.mm).convertToPixels();
        socH = new Size(14.0d, SizeUnit.mm).convertToPixels();
        socX = boardX + new Size(20.0d, SizeUnit.mm).convertToPixels();
        socY = boardY + new Size(17.0d, SizeUnit.mm).convertToPixels();
      }

      String socName;
      if (version == RaspberryPiVersion.PI_5) {
        socName = "BCM2712";
      } else if (version == RaspberryPiVersion.PI_4_B) {
        socName = "BCM2711";
      } else {
        socName = "BCM2837";
      }

      g2d.setColor(IC_BODY_COLOR);
      g2d.fill(new Rectangle2D.Double(socX, socY, socW, socH));
      g2d.setColor(IC_BORDER_COLOR);
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
      g2d.draw(new Rectangle2D.Double(socX, socY, socW, socH));

      g2d.setColor(IC_TEXT_COLOR);
      g2d.setFont(SILK_FONT_SMALL);
      StringUtils.drawCenteredText(g2d, socName, socX + socW / 2.0, socY + socH / 2.0, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

      // Bottom edge: USB-C Power & Micro-HDMI connectors
      // PWR (USB-C): center X = 11.2 mm
      double usbCW = USB_C_WIDTH.convertToPixels();
      double usbCH = USB_C_LENGTH.convertToPixels();
      MakerBoardPainter.drawUsbC(g2d, boardX + new Size(11.2d, SizeUnit.mm).convertToPixels() - usbCW / 2.0,
          boardY + boardH - new Size(6.5d, SizeUnit.mm).convertToPixels(),
          usbCW, usbCH, "PWR");

      if (version == RaspberryPiVersion.PI_3_B) {
        double hdmiW = new Size(15.0d, SizeUnit.mm).convertToPixels();
        double hdmiH = new Size(11.5d, SizeUnit.mm).convertToPixels();
        MakerBoardPainter.drawMetalConnector(g2d, boardX + new Size(32.0d, SizeUnit.mm).convertToPixels() - hdmiW / 2.0,
            boardY + boardH - new Size(10.5d, SizeUnit.mm).convertToPixels(),
            hdmiW, hdmiH, "HDMI");
      } else {
        // HDMI0: center X = 25.8 mm
        MakerBoardPainter.drawMetalConnector(g2d, boardX + new Size(22.05d, SizeUnit.mm).convertToPixels(),
            boardY + boardH - new Size(6.5d, SizeUnit.mm).convertToPixels(),
            new Size(7.5d, SizeUnit.mm).convertToPixels(),
            new Size(7.5d, SizeUnit.mm).convertToPixels(), "HDMI0");

        // HDMI1: center X = 39.2 mm
        MakerBoardPainter.drawMetalConnector(g2d, boardX + new Size(35.45d, SizeUnit.mm).convertToPixels(),
            boardY + boardH - new Size(6.5d, SizeUnit.mm).convertToPixels(),
            new Size(7.5d, SizeUnit.mm).convertToPixels(),
            new Size(7.5d, SizeUnit.mm).convertToPixels(), "HDMI1");
      }

      // MIPI CSI/DSI connectors on bottom edge
      double mipiW = new Size(3.5d, SizeUnit.mm).convertToPixels();
      double mipiH = new Size(15.5d, SizeUnit.mm).convertToPixels();
      double mipiY = boardY + boardH - mipiH - new Size(1.0d, SizeUnit.mm).convertToPixels();
      
      if (version == RaspberryPiVersion.PI_5) {
        double mipi1X = boardX + new Size(48.5d, SizeUnit.mm).convertToPixels() - mipiW / 2.0;
        double mipi0X = boardX + new Size(54.5d, SizeUnit.mm).convertToPixels() - mipiW / 2.0;
        MakerBoardPainter.drawFpcConnector(g2d, mipi1X, mipiY, mipiW, mipiH, true, "");
        MakerBoardPainter.drawFpcConnector(g2d, mipi0X, mipiY, mipiW, mipiH, true, "");

        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "MIPI 1", boardX + new Size(48.5d, SizeUnit.mm).convertToPixels(),
            mipiY - new Size(1.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
        StringUtils.drawCenteredText(g2d, "MIPI 0", boardX + new Size(54.5d, SizeUnit.mm).convertToPixels(),
            mipiY - new Size(1.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

        // UART connector (5x3mm, center X = 32.5mm, center Y = 52.5mm)
        double uartW = new Size(5.0d, SizeUnit.mm).convertToPixels();
        double uartH = new Size(3.0d, SizeUnit.mm).convertToPixels();
        double uartX = boardX + new Size(32.5d, SizeUnit.mm).convertToPixels() - uartW / 2.0;
        double uartY = boardY + new Size(52.5d, SizeUnit.mm).convertToPixels() - uartH / 2.0;
        
        g2d.setColor(CONNECTOR_PLASTIC_COLOR);
        g2d.fill(new Rectangle2D.Double(uartX, uartY, uartW, uartH));
        g2d.setColor(CONNECTOR_PLASTIC_BORDER);
        g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
        g2d.draw(new Rectangle2D.Double(uartX, uartY, uartW, uartH));
        
        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "UART", boardX + new Size(32.5d, SizeUnit.mm).convertToPixels(),
            uartY - new Size(1.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      } else {
        double camW = new Size(2.5d, SizeUnit.mm).convertToPixels();
        double camH = new Size(22.0d, SizeUnit.mm).convertToPixels();
        double camXOffsetDraw = (version == RaspberryPiVersion.PI_4_B) ? 46.5d : 45.0d;
        double camX = boardX + new Size(camXOffsetDraw, SizeUnit.mm).convertToPixels() - camW / 2.0;
        double camY = boardY + boardH - camH;
        
        g2d.setColor(DARK_PLASTIC_COLOR);
        g2d.fill(new Rectangle2D.Double(camX, camY, camW, camH));
        g2d.setColor(DARK_PLASTIC_BORDER);
        g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
        g2d.draw(new Rectangle2D.Double(camX, camY, camW, camH));

        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "CAMERA", boardX + new Size(camXOffsetDraw, SizeUnit.mm).convertToPixels(),
            camY - new Size(1.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

        // A/V Jack (4-pole stereo and composite)
        double avBaseW = new Size(7.0d, SizeUnit.mm).convertToPixels();
        double avBaseH = new Size(12.5d, SizeUnit.mm).convertToPixels();
        double avTipW = new Size(5.0d, SizeUnit.mm).convertToPixels();
        double avTipH = new Size(2.5d, SizeUnit.mm).convertToPixels();
        
        double avCenterXOffset = (version == RaspberryPiVersion.PI_4_B) ? 54.0d : 53.5d;
        double avCenterX = boardX + new Size(avCenterXOffset, SizeUnit.mm).convertToPixels();
        double avY = boardY + boardH - avBaseH;

        Path2D.Double avShape = new Path2D.Double();
        avShape.moveTo(avCenterX - avBaseW / 2.0, avY);
        avShape.lineTo(avCenterX + avBaseW / 2.0, avY);
        avShape.lineTo(avCenterX + avBaseW / 2.0, avY + avBaseH);
        avShape.lineTo(avCenterX + avTipW / 2.0, avY + avBaseH);
        avShape.lineTo(avCenterX + avTipW / 2.0, avY + avBaseH + avTipH);
        avShape.lineTo(avCenterX - avTipW / 2.0, avY + avBaseH + avTipH);
        avShape.lineTo(avCenterX - avTipW / 2.0, avY + avBaseH);
        avShape.lineTo(avCenterX - avBaseW / 2.0, avY + avBaseH);
        avShape.closePath();
        
        g2d.setColor(DARK_PLASTIC_COLOR);
        g2d.fill(avShape);
        g2d.setColor(DARK_PLASTIC_BORDER);
        g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
        g2d.draw(avShape);
        
        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "A/V", avCenterX,
            avY - new Size(1.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      }

      // Left edge connector: PCIe for PI 5, MIPI (DISP) for PI 3 and 4
      if (version == RaspberryPiVersion.PI_5) {
        double pcieW = new Size(3.0d, SizeUnit.mm).convertToPixels();
        double pcieH = new Size(10.5d, SizeUnit.mm).convertToPixels();
        double pcieX = boardX + new Size(0.1d, SizeUnit.in).convertToPixels() - new Size(1.0d, SizeUnit.mm).convertToPixels();
        double pcieY = boardY + new Size(1.0d, SizeUnit.in).convertToPixels() + new Size(0.75d, SizeUnit.mm).convertToPixels() - pcieH / 2.0;
        MakerBoardPainter.drawFpcConnector(g2d, pcieX, pcieY, pcieW, pcieH, true, "");

        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "PCIe", pcieX + pcieW / 2.0,
            pcieY - new Size(1.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      } else {
        double dispW = new Size(2.5d, SizeUnit.mm).convertToPixels();
        double dispH = new Size(22.0d, SizeUnit.mm).convertToPixels();
        double dispX = boardX + new Size(4.0d, SizeUnit.mm).convertToPixels() - dispW / 2.0;
        double dispY = boardY + boardH - new Size(28.0d, SizeUnit.mm).convertToPixels() - dispH / 2.0;
        
        g2d.setColor(DARK_PLASTIC_COLOR);
        g2d.fill(new Rectangle2D.Double(dispX, dispY, dispW, dispH));
        g2d.setColor(DARK_PLASTIC_BORDER);
        g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
        g2d.draw(new Rectangle2D.Double(dispX, dispY, dispW, dispH));

        g2d.setColor(SILK_COLOR);
        g2d.setFont(SILK_FONT_SMALL);
        StringUtils.drawCenteredText(g2d, "DISPLAY", dispX + dispW / 2.0,
            dispY - new Size(1.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      }

      // 2x2 PoE header silkscreen label
      double poeLabelHoleY = (version == RaspberryPiVersion.PI_5) ? 52.5d : 3.5d;
      double poeLabelDir = (version == RaspberryPiVersion.PI_5) ? -6.0d : 6.0d;
      double poeX = boardX + new Size(61.5d, SizeUnit.mm).convertToPixels();
      double poeY = boardY + new Size(poeLabelHoleY + poeLabelDir, SizeUnit.mm).convertToPixels();
      g2d.setColor(SILK_COLOR);
      g2d.setFont(SILK_FONT_SMALL);
      double poeTextOffset = (version == RaspberryPiVersion.PI_5) ? 
          -(PIN_SPACING.convertToPixels() + new Size(1.5d, SizeUnit.mm).convertToPixels()) : 
          (PIN_SPACING.convertToPixels() + new Size(1.5d, SizeUnit.mm).convertToPixels());
      StringUtils.drawCenteredText(g2d, "PoE", poeX,
          poeY + poeTextOffset, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

      // "GPIO" silkscreen below the 40-pin header, centered on the header span, which shares its
      // center line with the board title
      g2d.setColor(SILK_COLOR);
      g2d.setFont(SILK_FONT_SMALL);
      StringUtils.drawCenteredText(g2d, "GPIO", boardX + new Size(32.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(7.5d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

      g2d.setColor(SILK_COLOR);
      g2d.setFont(SILK_FONT_TITLE);
      String versionLabel = version.toString();
      if (versionLabel.contains("(")) {
          versionLabel = versionLabel.substring(0, versionLabel.indexOf("(")).trim();
      }
      StringUtils.drawCenteredText(g2d, "Raspberry " + versionLabel, boardX + new Size(32.5d, SizeUnit.mm).convertToPixels(),
          boardY + new Size(14.0d, SizeUnit.mm).convertToPixels(), HorizontalAlignment.CENTER, VerticalAlignment.CENTER);

      // Raspberry Pi Logo to the left of the SoC (shrunk 20% to 10.4mm, moved 0.2" up)
      double logoSize = new Size(10.4d, SizeUnit.mm).convertToPixels();
      double logoX = boardX + new Size(8.3d, SizeUnit.mm).convertToPixels();
      double logoY = boardY + new Size(26.5d, SizeUnit.mm).convertToPixels() - new Size(0.2d, SizeUnit.in).convertToPixels();
      MakerBoardLogos.drawRaspberryPiLogo(g2d, logoX, logoY, logoSize);
    }

    g2d.setTransform(oldTx);

    drawPinHeader(g2d, 0, 44, context.isOutlineMode(), context.getObserver());

    g2d.setComposite(oldComposite);
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    g2d.setColor(RPI_GREEN);
    g2d.fill(new RoundRectangle2D.Double(2, 4, width - 4, height - 8, 4, 4));
    g2d.setColor(RPI_GREEN.darker());
    g2d.draw(new RoundRectangle2D.Double(2, 4, width - 4, height - 8, 4, 4));

    g2d.setColor(USB_METAL_COLOR);
    if (version == RaspberryPiVersion.PI_4_B) {
      g2d.fillRect(width - 9, 5, 7, 6);
      g2d.fillRect(width - 8, 13, 6, 5);
      g2d.fillRect(width - 8, 21, 6, 5);
    } else {
      g2d.fillRect(width - 8, 6, 6, 5);
      g2d.fillRect(width - 8, 13, 6, 5);
      g2d.fillRect(width - 9, 20, 7, 6);
    }

    g2d.setColor(IC_BODY_COLOR);
    if (version == RaspberryPiVersion.PI_5) {
      g2d.fillRect(13, 14, 7, 7);
    } else if (version == RaspberryPiVersion.PI_4_B) {
      g2d.fillRect(11, 11, 5, 5);
    } else {
      g2d.fillRect(10, 11, 5, 5);
    }

    g2d.setColor(HEADER_BODY_COLOR);
    g2d.fillRect(4, 5, 18, 3);

    g2d.setColor(IC_BODY_COLOR);
    if (version == RaspberryPiVersion.PI_5) {
      g2d.setColor(IC_BODY_COLOR);
      g2d.fillRect(2, 13, 1, 5);
      g2d.fillRect(18, height - 10, 1, 6);
      g2d.fillRect(20, height - 10, 1, 6);
      g2d.setColor(CONNECTOR_PLASTIC_COLOR); // UART
      g2d.fillRect(13, height - 5, 2, 1);
    } else {
      g2d.fillRect(3, 11, 1, 7); // DISP
      g2d.fillRect(15, height - 11, 1, 7); // CAMERA vertical
      g2d.fillRect(20, height - 7, 2, 3); // A/V Jack
    }
    g2d.setColor(IC_BODY_COLOR);
    if (version == RaspberryPiVersion.PI_5) {
      g2d.fillRect(width - 11, height - 9, 2, 2);
    } else {
      g2d.fillRect(width - 11, 9, 2, 2);
    }

    g2d.setColor(SILK_COLOR);
    g2d.setFont(ICON_FONT_LARGE);
    StringUtils.drawCenteredText(g2d, "RPi", 14, 25, HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
  }

  public enum RaspberryPiVersion {
    PI_3_B("Pi 3 (Model B+)"),
    PI_4_B("Pi 4 (Model B)"),
    PI_5("Pi 5");

    private String label;

    private RaspberryPiVersion(String label) {
      this.label = label;
    }

    @Override
    public String toString() {
      return label;
    }
  }
}
