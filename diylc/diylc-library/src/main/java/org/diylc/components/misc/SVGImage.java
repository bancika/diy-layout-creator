/*
 * 
 * DIY Layout Creator (DIYLC). Copyright (c) 2009-2025 held jointly by the individual authors.
 * 
 * This file is part of DIYLC.
 * 
 * DIYLC is free software: you can redistribute it and/or modify it under the terms of the GNU
 * General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 * 
 * DIYLC is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
 * the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
 * Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License along with DIYLC. If not, see
 * <http://www.gnu.org/licenses/>.
 */
package org.diylc.components.misc;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.util.Random;
import org.apache.log4j.Logger;
import org.apache.poi.util.IOUtils;

import com.kitfox.svg.SVGDiagram;
import com.kitfox.svg.SVGException;
import com.kitfox.svg.SVGUniverse;

import org.diylc.common.ObjectCache;
import org.diylc.common.Orientation;
import org.diylc.common.Percentage;
import org.diylc.components.AbstractTransparentComponent;
import org.diylc.components.transform.ImageTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.*;

@AiNote("With 'Sizing Mode' Scale the single control point is the top-left corner and 'Scale' "
    + "sets the size; with TwoPoints the drawing is stretched between its two control points as "
    + "opposite corners, which can distort it. 'Orientation' rotates it around the top-left "
    + "corner")
@ComponentDescriptor(name = "SVG Image", author = "Branislav Stojkovic", category = "Misc",
    description = "Scalable Vector Graphics", instanceNamePrefix = "Svg",
    zOrder = IDIYComponent.COMPONENT, flexibleZOrder = true, bomPolicy = BomPolicy.NEVER_SHOW,
    transformer = ImageTransformer.class)
public class SVGImage extends AbstractTransparentComponent<Void> {

  private static final Logger LOG = Logger.getLogger(SVGImage.class);

  private static final long serialVersionUID = 1L;
  public static String DEFAULT_TEXT = "Double click to edit text";

  private Point2D.Double point = new Point2D.Double(0, 0);
  private Point2D.Double secondPoint = null;

  private Orientation orientation;
  
  @Override
  public String getControlPointNodeName(int index) {
    return null;
  }

  private byte[] data;
  @Deprecated
  private Byte scale;
  @Deprecated
  private Byte newScale;
  private Percentage scalePercent = new Percentage(100);
  private ImageSizingMode sizingMode = ImageSizingMode.Scale;
  private transient SVGDiagram svgDiagram;

  public SVGImage() {
    try {
      data = IOUtils.toByteArray(SVGImage.class.getResourceAsStream(
          "/diylc-library-images/diylc.svg"));
    } catch (IOException e) {
      e.printStackTrace();
    }
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    SVGDiagram svgDiagram = getSvgDiagram();
    if (svgDiagram == null || svgDiagram.getWidth() <= 0 || svgDiagram.getHeight() <= 0) {
      return;
    }

    Shape clip = g2d.getClip();
    if (clip != null && !clip.intersects(getImageRectangle())) {
      return;
    }

    double scaleX;
    double scaleY;
    double x;
    double y;
    if (getSizingMode() == ImageSizingMode.Scale) {
      scaleX = scaleY = 1d * getScale().getValue().doubleValue() / 100d;
      x = point.getX();
      y = point.getY();
    } else {
      Point2D secondPoint = getControlPoint(1);
      scaleX = 1d * Math.abs(point.getX() - secondPoint.getX()) / svgDiagram.getWidth();
      scaleY = 1d * Math.abs(point.getY() - secondPoint.getY()) / svgDiagram.getHeight();
      x = Math.min(point.getX(), secondPoint.getX());
      y = Math.min(point.getY(), secondPoint.getY());
    }

    Composite oldComposite = applyAlpha(g2d, componentState);
    AffineTransform oldTx = g2d.getTransform();

    if (getOrientation() != Orientation.DEFAULT) {
      double theta = getOrientation().toRadians();
      g2d.rotate(theta, x, y);
    }

    g2d.scale(scaleX, scaleY);

    g2d.translate(x / scaleX, y / scaleY);

    try {
      svgDiagram.render(g2d);
    } catch (SVGException e) {
      LOG.error("Error rendering SVG", e);
    }

    if (componentState == ComponentState.SELECTED) {
      g2d.translate(-x / scaleX, -y / scaleY);
      g2d.setComposite(oldComposite);
      g2d.scale(1 / scaleX, 1 / scaleY);
      g2d.setColor(SELECTION_COLOR);
      g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1f));
      g2d.drawRect((int) Math.round(x), (int) Math.round(y),
          (int) Math.round(svgDiagram.getWidth() * scaleX),
          (int) Math.round(svgDiagram.getHeight() * scaleY));
    }

    g2d.setTransform(oldTx);
    g2d.setComposite(oldComposite);
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    int factor = 32 / width;
    g2d.setColor(Color.decode("#91D4FF"));
    g2d.fillOval(2 / factor, 2 / factor, width / 2 + 2 / factor, height / 2 + 2 / factor);
    g2d.setColor(Color.decode("#91D4FF").darker());
    g2d.drawOval(2 / factor, 2 / factor, width / 2 + 2 / factor, height / 2 + 2 / factor);
    
    g2d.setColor(Color.decode("#A2D383"));
    g2d.fillRect(width / 2 - 2 / factor, height / 2 - 2 / factor, width / 2, height / 2);
    g2d.setColor(Color.decode("#A2D383").darker());
    g2d.drawRect(width / 2 - 2 / factor, height / 2 - 2 / factor, width / 2, height / 2);
  }

  @Override
  public int getControlPointCount() {
    return getSizingMode() == ImageSizingMode.Scale ? 1 : 2;
  }

  @Override
  public Point2D getControlPoint(int index) {
    if (index == 0)
      return point;
    if (secondPoint == null) {
      SVGDiagram svgDiagram = getSvgDiagram();
      secondPoint = new Point2D.Double(point.getX() + svgDiagram.getWidth(),
          point.getY() + svgDiagram.getHeight());
    }
    return secondPoint;
  }

  private SVGDiagram getSvgDiagram() {
    if (svgDiagram == null) {
      ByteArrayInputStream bis = new ByteArrayInputStream(data);
      SVGUniverse universe = new SVGUniverse();
      try {
        URI url = universe.loadSVG(bis, "SVG-" + Integer.toHexString(new Random(System.currentTimeMillis()).nextInt()));
        svgDiagram = universe.getDiagram(url);  
        svgDiagram.setIgnoringClipHeuristic(true);
      } catch (IOException e) {
        LOG.error("Error loading SVG", e);
      }
    }
    return svgDiagram;
  }

  @Override
  public boolean isControlPointSticky(int index) {
    return false;
  }

  @Override
  public VisibilityPolicy getControlPointVisibilityPolicy(int index) {
    return getSizingMode() == ImageSizingMode.Scale ? VisibilityPolicy.NEVER
        : VisibilityPolicy.WHEN_SELECTED;
  }

  @Override
  public void setControlPoint(Point2D point, int index) {
    if (index == 0) {
      this.point.setLocation(point.getX(), point.getY());
    } else {
      if (secondPoint == null)
        secondPoint = new Point2D.Double(point.getX(), point.getY());
      else
        secondPoint.setLocation(point.getX(), point.getY());
    }
  }

  @ByteArrayProperty(binaryType = BinaryType.SVG)
  @EditableProperty(name = "Image")
  public byte[] getData() {
    return data;
  }

  public void setData(byte[] data) {
    this.data = data;
    this.svgDiagram = null;
  }

  @PercentEditor(minValue = 1, maxValue = 1000)
  @EditableProperty(name = "Scale", defaultable = false)
  public Percentage getScale() {
    if (scalePercent == null) {
      if (newScale != null) {
        scalePercent = new Percentage(newScale * 4);
        newScale = null;
      } else if (scale != null) {
        scalePercent = new Percentage(scale * 2);
        scale = null;
      } else {
        scalePercent = new Percentage(100);
      }
    }
    return scalePercent;
  }

  public void setScale(Percentage scale) {
    this.scalePercent = scale;
  }

  @Override
  public String getName() {
    return super.getName();
  }

  @Override
  public Void getValue() {
    return null;
  }

  @EditableProperty(name = "Sizing Mode")
  public ImageSizingMode getSizingMode() {
    if (sizingMode == null)
      sizingMode = ImageSizingMode.Scale;
    return sizingMode;
  }

  public void setSizingMode(ImageSizingMode sizingMode) {
    this.sizingMode = sizingMode;
  }

  @Override
  public void setValue(Void value) {}

  @EditableProperty
  public Orientation getOrientation() {
    if (orientation == null)
      orientation = Orientation.DEFAULT;
    return orientation;
  }

  public void setOrientation(Orientation orientation) {
    this.orientation = orientation;
  }

  protected Point2D getFinalSecondPoint() {
    Point2D finalSecondPoint;
    if (getSizingMode() == ImageSizingMode.TwoPoints) {
      finalSecondPoint = getControlPoint(1);
    } else {
      double scale = 1d * getScale().getValue().doubleValue() / 100d;
      SVGDiagram diagram = getSvgDiagram();
      double w = (diagram != null && diagram.getWidth() > 0) ? diagram.getWidth() * scale : 0;
      double h = (diagram != null && diagram.getHeight() > 0) ? diagram.getHeight() * scale : 0;
      finalSecondPoint = new Point2D.Double(point.getX() + w, point.getY() + h);
    }
    return finalSecondPoint;
  }

  protected Rectangle2D getImageRectangle() {
    Point2D finalSecondPoint = getFinalSecondPoint();
    double x = Math.min(point.getX(), finalSecondPoint.getX());
    double y = Math.min(point.getY(), finalSecondPoint.getY());
    double w = Math.abs(point.getX() - finalSecondPoint.getX());
    double h = Math.abs(point.getY() - finalSecondPoint.getY());
    Rectangle2D rect = new Rectangle2D.Double(x, y, w, h);
    if (getOrientation() != null && getOrientation() != Orientation.DEFAULT) {
      AffineTransform tx = AffineTransform.getRotateInstance(getOrientation().toRadians(), x, y);
      return tx.createTransformedShape(rect).getBounds2D();
    }
    return rect;
  }

  @Override
  public Rectangle2D getCachingBounds() {
    return getImageRectangle();
  }

  public static enum ImageSizingMode {
    TwoPoints("Opposing Points"), Scale("Scale");

    private String label;

    private ImageSizingMode(String label) {
      this.label = label;
    }

    @Override
    public String toString() {
      return label;
    }
  }
}
