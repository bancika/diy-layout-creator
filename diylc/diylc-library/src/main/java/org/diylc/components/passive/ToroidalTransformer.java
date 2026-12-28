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

import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import org.diylc.awt.StringUtils;
import org.diylc.common.Display;
import org.diylc.common.HorizontalAlignment;
import org.diylc.common.ObjectCache;
import org.diylc.common.VerticalAlignment;
import org.diylc.components.AbstractAngledComponent;
import org.diylc.components.transform.AngledComponentTransformer;
import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;
import org.diylc.core.IDIYComponent;
import org.diylc.core.IDatasheetSupport;
import org.diylc.core.VisibilityPolicy;
import org.diylc.core.annotations.AiNote;
import org.diylc.core.annotations.ComponentDescriptor;
import org.diylc.core.annotations.EditableProperty;
import org.diylc.core.annotations.KeywordPolicy;
import org.diylc.core.annotations.PositiveMeasureValidator;
import org.diylc.core.annotations.RequiredPositiveNonZeroMeasureValidator;
import org.diylc.core.measures.Current;
import org.diylc.core.measures.CurrentUnit;
import org.diylc.core.measures.Size;
import org.diylc.core.measures.SizeUnit;
import org.diylc.netlist.Node;
import org.diylc.utils.Constants;

@AiNote("The first control point is the center of the core, not a terminal. The terminals follow on the edge of the core, one per lead, coil by coil in the order of 'Coils', so 'Coils' decides how many terminals there are and what they are called")
@AiNote("'Coils' lists the windings separated by /, each as 'name @ hour, current: leads', e.g. 'Primary @ 12: 0, 115, 230 / HT @ 5, 150mA: 275, CT, 275'. The current is what a secondary has to supply and is left out for a primary. Leads between the first and the last are taps. The hour, 1 to 12, is where the leads leave the core seen from the top, and coils may share one")
@AiNote("'View' BOTTOM, the default, is how the transformer looks from inside the chassis: the top mirrored left to right, so a coil at 3 is drawn on the left. 'Angle' then turns the whole part clockwise in degrees")
@AiNote("'Core VA' is only a rating; the size is set by 'Diameter'. A datasheet model sets both and replaces the coils")
@ComponentDescriptor(name = "Toroidal Transformer", author = "Branislav Stojkovic",
    category = "Passive", instanceNamePrefix = "T",
    description = "Chassis mounted toroidal transformer with any number of tapped coils",
    zOrder = IDIYComponent.COMPONENT, keywordPolicy = KeywordPolicy.SHOW_TYPE_NAME,
    enableCache = true, transformer = AngledComponentTransformer.class, enableDatasheet = true,
    datasheetCreationStepCount = 3, datasheetModelColumn = 2)
public class ToroidalTransformer extends AbstractAngledComponent<String>
    implements IDatasheetSupport {

  private static final long serialVersionUID = 1L;

  public static Color BODY_COLOR = Color.decode("#E8C34A");
  public static Color LABEL_COLOR = Color.black;
  public static Color PLATE_COLOR = Color.decode("#B8BCC0");
  public static Color PLATE_LABEL_COLOR = Color.black;
  public static Color BOLT_COLOR = Color.decode("#D8D8D8");
  public static Color TERMINAL_COLOR = Color.decode("#C8C8C8");
  public static Size DEFAULT_DIAMETER = new Size(81d, SizeUnit.mm);
  public static Size DEFAULT_PLATE_DIAMETER = new Size(50d, SizeUnit.mm);
  public static Size DEFAULT_LEAD_SPACING = new Size(0.1d, SizeUnit.in);
  public static Size TERMINAL_SIZE = new Size(0.06d, SizeUnit.in);
  public static Size BOLT_SIZE = new Size(6d, SizeUnit.mm);
  public static Current DEFAULT_CURRENT = new Current(1.67d, CurrentUnit.A);
  public static int DEFAULT_VA = 50;

  private static final int TURN_COUNT = 72;
  // how far a turn drifts around the core between its inner and its outer edge
  private static final double TURN_SKEW = 0.12;
  // the center hole, which the plate covers from the top
  private static final double HOLE_RATIO = 0.35;
  private static final double PLATE_RIDGE_RATIO = 0.7;
  private static final double LABEL_FONT_RATIO = 0.8;
  private static final double LABEL_GAP = 4;

  private String value = "";
  private int coreVA = DEFAULT_VA;
  private Size diameter = DEFAULT_DIAMETER;
  private Size plateDiameter = DEFAULT_PLATE_DIAMETER;
  private Size leadSpacing = DEFAULT_LEAD_SPACING;
  private View view = View.BOTTOM;
  private Coil[] coils = new Coil[] {new Coil("Pri 1", 12, "0", "115"),
      new Coil("Pri 2", 12, "0", "115"), new Coil("Sec 1", 6, DEFAULT_CURRENT, "0", "15"),
      new Coil("Sec 2", 6, DEFAULT_CURRENT, "0", "15")};
  private Display display = Display.BOTH;
  private Color bodyColor = BODY_COLOR;
  private Color labelColor = LABEL_COLOR;

  // the center, followed by the leads of each coil
  private Point2D[] controlPoints = new Point2D[] {new Point2D.Double(0, 0)};

  public ToroidalTransformer() {
    super();
    updateControlPoints();
  }

  public ToroidalTransformer(String[] model) {
    this();

    applyModel(model);
  }

  // columns: group, rating, model, diameter, plate diameter, primary voltage, secondary voltage;
  // there are two of each winding, and they stay where the first and the last coil were
  @Override
  public void applyModel(String[] model) {
    setCoreVA(Integer.parseInt(model[1].split(" ")[0]));
    setValue(model[2]);
    setDiameter(Size.parseSize(model[3]));
    setPlateDiameter(Size.parseSize(model[4]));
    // the secondaries share the rating equally
    double amperes = coreVA / 2d / Double.parseDouble(model[6]);
    Current current = new Current(Math.round(amperes * 100) / 100d, CurrentUnit.A);
    int primary = coils[0].getPosition();
    int secondary = coils[coils.length - 1].getPosition();
    setCoils(new Coil[] {new Coil("Pri 1", primary, "0", model[5]),
        new Coil("Pri 2", primary, "0", model[5]),
        new Coil("Sec 1", secondary, current, "0", model[6]),
        new Coil("Sec 2", secondary, current, "0", model[6])});
  }

  @Override
  protected void updateControlPoints() {
    Point2D center = controlPoints[0];
    double radius = getRadius();
    List<Point2D> points = new ArrayList<Point2D>();
    points.add(center);
    for (int i = 0; i < coils.length; i++) {
      double firstSlot = getFirstSlot(i);
      for (int j = 0; j < coils[i].getLeadCount(); j++) {
        double theta = getScreenAngle(coils[i].getPosition(), firstSlot + j);
        points.add(new Point2D.Double(center.getX() + Math.cos(theta) * radius,
            center.getY() + Math.sin(theta) * radius));
      }
    }
    controlPoints = points.toArray(new Point2D[0]);
  }

  private double getRadius() {
    return diameter.convertToPixels() / 2;
  }

  /**
   * Coils that share a position sit side by side in list order with an empty slot between them, and
   * the group is centered on the position.
   * 
   * @return slot of the first lead of the coil, relative to the center of its group
   */
  private double getFirstSlot(int coilIndex) {
    int before = 0;
    int total = -1;
    for (int i = 0; i < coils.length; i++) {
      if (coils[i].getPosition() == coils[coilIndex].getPosition()) {
        int slots = coils[i].getLeadCount() + 1;
        total += slots;
        if (i < coilIndex) {
          before += slots;
        }
      }
    }
    return before - (total - 1) / 2d;
  }

  /**
   * @param position hour, seen from the top
   * @param slot lead slots clockwise from it, seen from the top
   * @return where that is drawn, as an angle in radians clockwise from the positive X axis
   */
  private double getScreenAngle(int position, double slot) {
    double theta = Math.toRadians(position * 360d / Coil.HOURS)
        + slot * leadSpacing.convertToPixels() / getRadius();
    // the view comes first, so that the angle turns the part clockwise in either of them
    return (view == View.BOTTOM ? -theta : theta) + getAngle().getValueRad() - Math.PI / 2;
  }

  public Shape[] getBody() {
    if (body == null) {
      Area bodyArea = new Area(circle(getRadius()));
      if (!hasPlate() || view == View.BOTTOM) {
        bodyArea.subtract(new Area(circle(getHoleRadius())));
      }
      if (hasPlate() && view == View.BOTTOM) {
        bodyArea.add(getPlate());
        bodyArea.subtract(new Area(circle(getBoltRadius())));
      }
      body = new Shape[] {bodyArea};
    }
    return body;
  }

  private boolean hasPlate() {
    return plateDiameter != null && plateDiameter.getValue() > 0;
  }

  private double getHoleRadius() {
    return getRadius() * HOLE_RATIO;
  }

  // from the bottom only the part of the plate behind the center hole shows
  private Area getPlate() {
    double radius = plateDiameter.convertToPixels() / 2;
    Area plate = new Area(circle(Math.min(radius, getInnerRadius())));
    if (view == View.BOTTOM) {
      plate.subtract(new Area(circle(getBoltRadius())));
    }
    return plate;
  }

  // the bolt shows on the top, and the hole it goes through on the bottom
  private double getBoltRadius() {
    return BOLT_SIZE.convertToPixels() / 2;
  }

  /**
   * @return distance from the center to where the windings start to show
   */
  private double getInnerRadius() {
    return hasPlate() && view == View.TOP
        ? Math.min(plateDiameter.convertToPixels() / 2, getRadius())
        : getHoleRadius();
  }

  private Shape circle(double radius) {
    return new Ellipse2D.Double(controlPoints[0].getX() - radius,
        controlPoints[0].getY() - radius, 2 * radius, 2 * radius);
  }

  @Override
  public void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context) {
    boolean outline = context.isOutlineMode();
    boolean highlight =
        componentState == ComponentState.SELECTED || componentState == ComponentState.DRAGGING;
    Color borderColor = highlight ? SELECTION_COLOR
        : outline ? context.getTheme().getOutlineColor() : getBodyColor().darker();
    // dragging shows only the outlines, whatever the mode
    boolean hollow = outline || componentState == ComponentState.DRAGGING;
    Shape bodyShape = getBody()[0];

    g2d.setStroke(ObjectCache.getInstance().fetchBasicStroke(1));
    Composite oldComposite = applyAlpha(g2d, componentState);
    if (componentState != ComponentState.DRAGGING) {
      g2d.setColor(outline ? Constants.TRANSPARENT_COLOR : getBodyColor());
      g2d.fill(bodyShape);
    }
    context.getObserver().stopTracking();
    if (!hollow) {
      g2d.setColor(getBodyColor().darker());
      g2d.draw(getTurns());
      if (hasPlate()) {
        drawPlate(g2d);
      }
    }
    g2d.setComposite(oldComposite);
    g2d.setColor(borderColor);
    if (hollow) {
      g2d.draw(circle(getRadius()));
      g2d.draw(circle(getHoleRadius()));
      if (hasPlate()) {
        g2d.draw(circle(getBoltRadius()));
      }
    } else {
      g2d.draw(bodyShape);
    }

    drawTerminals(g2d, context);
    drawCoilLabels(g2d, context, hollow);
    drawMainLabel(g2d, context, hollow);
  }

  private Shape getTurns() {
    double innerRadius = getInnerRadius();
    double radius = getRadius();
    double x = controlPoints[0].getX();
    double y = controlPoints[0].getY();
    Path2D turns = new Path2D.Double();
    for (int i = 0; i < TURN_COUNT; i++) {
      double theta = 2 * Math.PI * i / TURN_COUNT;
      turns.moveTo(x + Math.cos(theta) * innerRadius, y + Math.sin(theta) * innerRadius);
      turns.lineTo(x + Math.cos(theta + TURN_SKEW) * radius,
          y + Math.sin(theta + TURN_SKEW) * radius);
    }
    return turns;
  }

  private void drawPlate(Graphics2D g2d) {
    Shape plate = getPlate();
    g2d.setColor(PLATE_COLOR);
    g2d.fill(plate);
    g2d.setColor(PLATE_COLOR.darker());
    g2d.draw(plate);
    if (view == View.TOP) {
      g2d.draw(circle(getInnerRadius() * PLATE_RIDGE_RATIO));
      Shape bolt = circle(getBoltRadius());
      g2d.setColor(BOLT_COLOR);
      g2d.fill(bolt);
      g2d.setColor(BOLT_COLOR.darker());
      g2d.draw(bolt);
    }
  }

  private void drawTerminals(Graphics2D g2d, DrawingContext context) {
    double size = TERMINAL_SIZE.convertToPixels();
    for (int i = 1; i < controlPoints.length; i++) {
      Shape terminal = new Ellipse2D.Double(controlPoints[i].getX() - size / 2,
          controlPoints[i].getY() - size / 2, size, size);
      g2d.setColor(context.isOutlineMode() ? Constants.TRANSPARENT_COLOR : TERMINAL_COLOR);
      context.getObserver().startTrackingContinuityArea(true);
      g2d.fill(terminal);
      context.getObserver().stopTrackingContinuityArea();
      g2d.setColor(context.isOutlineMode() ? context.getTheme().getOutlineColor()
          : TERMINAL_COLOR.darker().darker());
      g2d.draw(terminal);
    }
  }

  private void drawCoilLabels(Graphics2D g2d, DrawingContext context, boolean hollow) {
    Font font = context.getProject().getFont();
    g2d.setFont(font.deriveFont((float) (font.getSize2D() * LABEL_FONT_RATIO)));
    g2d.setColor(hollow ? context.getTheme().getOutlineColor() : getLabelColor());
    FontMetrics fontMetrics = g2d.getFontMetrics();

    double leadRadius = getRadius() - TERMINAL_SIZE.convertToPixels() / 2 - LABEL_GAP;
    if (leadSpacing.convertToPixels() >= fontMetrics.getAscent()) {
      for (int i = 0; i < coils.length; i++) {
        for (int j = 0; j < coils[i].getLeadCount(); j++) {
          drawRadialText(g2d, coils[i].getLead(j), leadRadius,
              getScreenAngle(coils[i].getPosition(), getFirstSlot(i) + j));
        }
      }
    }

    for (int hour = 1; hour <= Coil.HOURS; hour++) {
      drawCoilNames(g2d, hour, leadRadius, fontMetrics);
    }
  }

  /**
   * Draws the names of the coils at the hour, each at its own leads when they all have the room
   * and stacked towards the center otherwise. Names that would not all fit in front of the plate
   * are left out, as a partial list would pass for a complete one.
   */
  private void drawCoilNames(Graphics2D g2d, int hour, double leadRadius,
      FontMetrics fontMetrics) {
    List<Integer> group = new ArrayList<Integer>();
    double leadLabelWidth = 0;
    boolean sideBySide = true;
    for (int i = 0; i < coils.length; i++) {
      if (coils[i].getPosition() == hour) {
        group.add(i);
        for (int j = 0; j < coils[i].getLeadCount(); j++) {
          leadLabelWidth =
              Math.max(leadLabelWidth, fontMetrics.stringWidth(coils[i].getLead(j)));
        }
      }
    }
    double lineHeight = fontMetrics.getHeight();
    double nameRadius = leadRadius - leadLabelWidth - LABEL_GAP - lineHeight / 2;
    double slotWidth = leadSpacing.convertToPixels() * nameRadius / getRadius();
    if (group.size() > 1) {
      for (int i : group) {
        double room = (coils[i].getLeadCount() + 1) * slotWidth - LABEL_GAP;
        sideBySide &= fontMetrics.stringWidth(coils[i].getName()) <= room;
      }
    }

    double lastRadius = sideBySide ? nameRadius : nameRadius - (group.size() - 1) * lineHeight;
    if (lastRadius < getInnerRadius() + lineHeight / 2) {
      return;
    }
    for (int i : group) {
      double slot = sideBySide ? getFirstSlot(i) + (coils[i].getLeadCount() - 1) / 2d : 0;
      drawTangentialText(g2d, coils[i].getName(), nameRadius, getScreenAngle(hour, slot));
      if (!sideBySide) {
        nameRadius -= lineHeight;
      }
    }
  }

  /** Draws the text along the radius, ending at the specified distance from the center. */
  private void drawRadialText(Graphics2D g2d, String text, double radius, double theta) {
    boolean flip = Math.cos(theta) < -1e-6;
    drawRotatedText(g2d, text, radius, theta, flip ? theta + Math.PI : theta,
        flip ? HorizontalAlignment.LEFT : HorizontalAlignment.RIGHT);
  }

  /** Draws the text square to the radius, centered at the specified distance from the center. */
  private void drawTangentialText(Graphics2D g2d, String text, double radius, double theta) {
    boolean flip = Math.sin(theta) > 1e-6;
    drawRotatedText(g2d, text, radius, theta, theta + (flip ? -Math.PI / 2 : Math.PI / 2),
        HorizontalAlignment.CENTER);
  }

  private void drawRotatedText(Graphics2D g2d, String text, double radius, double theta,
      double rotation, HorizontalAlignment alignment) {
    double x = controlPoints[0].getX() + Math.cos(theta) * radius;
    double y = controlPoints[0].getY() + Math.sin(theta) * radius;
    AffineTransform oldTransform = g2d.getTransform();
    g2d.rotate(rotation, x, y);
    StringUtils.drawCenteredText(g2d, text, x, y, alignment, VerticalAlignment.CENTER);
    g2d.setTransform(oldTransform);
  }

  // goes on the plate, or in the center hole without one, where no coil can reach
  private void drawMainLabel(Graphics2D g2d, DrawingContext context, boolean hollow) {
    List<String> lines = new ArrayList<String>();
    if (getDisplay() == Display.NAME || getDisplay() == Display.BOTH) {
      lines.add(getName());
    }
    if (getDisplay() == Display.VALUE || getDisplay() == Display.BOTH) {
      lines.add(getValue());
      lines.add(getRatingForDisplay());
    }
    lines.removeIf(line -> line == null || line.isEmpty());

    g2d.setFont(context.getProject().getFont());
    if (hollow || !hasPlate()) {
      g2d.setColor(context.getTheme().getOutlineColor());
    } else {
      g2d.setColor(PLATE_LABEL_COLOR);
    }
    double lineHeight = g2d.getFontMetrics().getHeight();
    double y = controlPoints[0].getY() - (lines.size() - 1) * lineHeight / 2;
    if (hasPlate()) {
      // clear of the bolt, and of the center hole that outline mode shows
      y -= (getHoleRadius() + getBoltRadius()) / 2;
    }
    for (String line : lines) {
      StringUtils.drawCenteredText(g2d, line, controlPoints[0].getX(), y,
          HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
      y += lineHeight;
    }
  }

  @Override
  public void drawIcon(Graphics2D g2d, int width, int height) {
    double center = width / 2d;
    double radius = width / 2d - 3;
    Shape disc = new Ellipse2D.Double(center - radius, center - radius, 2 * radius, 2 * radius);
    g2d.setColor(BODY_COLOR);
    g2d.fill(disc);
    g2d.setColor(BODY_COLOR.darker());
    g2d.draw(disc);
    double innerRadius = radius * 0.45;
    for (int i = 0; i < 16; i++) {
      double theta = i * Math.PI / 8;
      g2d.drawLine((int) (center + Math.cos(theta) * innerRadius),
          (int) (center + Math.sin(theta) * innerRadius),
          (int) (center + Math.cos(theta + 0.2) * radius),
          (int) (center + Math.sin(theta + 0.2) * radius));
    }
    Shape plate = new Ellipse2D.Double(center - innerRadius, center - innerRadius,
        2 * innerRadius, 2 * innerRadius);
    g2d.setColor(PLATE_COLOR);
    g2d.fill(plate);
    g2d.setColor(PLATE_COLOR.darker());
    g2d.draw(plate);
    for (int hour : new int[] {11, 12, 1, 5, 6, 7}) {
      double theta = Math.toRadians(hour * 30 - 90);
      int x = (int) Math.round(center + Math.cos(theta) * radius);
      int y = (int) Math.round(center + Math.sin(theta) * radius);
      g2d.setColor(TERMINAL_COLOR);
      g2d.fillOval(x - 2, y - 2, 4, 4);
      g2d.setColor(TERMINAL_COLOR.darker().darker());
      g2d.drawOval(x - 2, y - 2, 4, 4);
    }
  }

  @Override
  public Rectangle2D getCachingBounds() {
    double extent = getRadius() + TERMINAL_SIZE.convertToPixels();
    return new Rectangle2D.Double(controlPoints[0].getX() - extent,
        controlPoints[0].getY() - extent, 2 * extent, 2 * extent);
  }

  @Override
  public int getControlPointCount() {
    return controlPoints.length;
  }

  @Override
  public Point2D getControlPoint(int index) {
    return controlPoints[index];
  }

  @Override
  public void setControlPoint(Point2D point, int index) {
    controlPoints[index].setLocation(point);
    // Reset body shape
    body = null;
  }

  @Override
  public boolean isControlPointSticky(int index) {
    return index > 0;
  }

  // leads of coils that are too close for the core may overlap, which must not pin the part down
  @Override
  public boolean canControlPointOverlap(int index) {
    return true;
  }

  @Override
  public boolean canPointMoveFreely(int pointIndex) {
    return false;
  }

  @Override
  public VisibilityPolicy getControlPointVisibilityPolicy(int index) {
    return VisibilityPolicy.NEVER;
  }

  @Override
  public String getControlPointNodeName(int index) {
    if (index == 0) {
      return null;
    }
    // the netlist joins pins of a part that name the same rail, which would short out a winding, so
    // such leads get a letter, e.g. the two ends of a center-tapped one
    String name = getLeadName(index);
    String rail = Node.railName(name);
    int before = 0;
    int total = 0;
    for (int i = 1; i < controlPoints.length; i++) {
      if (rail.equals(Node.railName(getLeadName(i)))) {
        total++;
        if (i < index) {
          before++;
        }
      }
    }
    return total == 1 ? name : Node.sanitizeNodeName(name) + (char) ('A' + before);
  }

  private String getLeadName(int index) {
    int lead = index - 1;
    int coil = 0;
    while (lead >= coils[coil].getLeadCount()) {
      lead -= coils[coil].getLeadCount();
      coil++;
    }
    return (coils[coil].getName() + "." + coils[coil].getLead(lead)).replace(' ', '_');
  }

  // everything needed to order the part, e.g.
  // 50 VA; Pri 1 0-115 @12:00; Sec 1 0-15 1.67A @6:00
  @Override
  public String getValueForDisplay() {
    String value = getValue() == null ? "" : getValue();
    StringBuilder text = new StringBuilder((value + " " + getRatingForDisplay()).trim());
    for (Coil coil : coils) {
      text.append("; ").append(coil.getSummary());
    }
    return text.toString();
  }

  private String getRatingForDisplay() {
    return coreVA > 0 ? coreVA + " VA" : "";
  }

  @Override
  @EditableProperty
  public String getValue() {
    return value;
  }

  @Override
  public void setValue(String value) {
    this.value = value;
  }

  @EditableProperty(name = "Core VA",
      validatorClass = RequiredPositiveNonZeroMeasureValidator.class)
  public int getCoreVA() {
    return coreVA;
  }

  public void setCoreVA(int coreVA) {
    this.coreVA = coreVA;
  }

  @EditableProperty(validatorClass = RequiredPositiveNonZeroMeasureValidator.class)
  public Size getDiameter() {
    return diameter;
  }

  public void setDiameter(Size diameter) {
    this.diameter = diameter;
    updateControlPoints();
    // Reset body shape
    body = null;
  }

  @EditableProperty(name = "Plate Diameter", validatorClass = PositiveMeasureValidator.class)
  public Size getPlateDiameter() {
    return plateDiameter;
  }

  public void setPlateDiameter(Size plateDiameter) {
    this.plateDiameter = plateDiameter;
    // Reset body shape
    body = null;
  }

  @EditableProperty(name = "Lead Spacing",
      validatorClass = RequiredPositiveNonZeroMeasureValidator.class)
  public Size getLeadSpacing() {
    return leadSpacing;
  }

  public void setLeadSpacing(Size leadSpacing) {
    this.leadSpacing = leadSpacing;
    updateControlPoints();
  }

  @EditableProperty
  public View getView() {
    return view;
  }

  public void setView(View view) {
    this.view = view;
    updateControlPoints();
    // Reset body shape
    body = null;
  }

  @EditableProperty
  public Coil[] getCoils() {
    return coils;
  }

  public void setCoils(Coil[] coils) {
    this.coils = coils;
    updateControlPoints();
  }

  @EditableProperty
  public Display getDisplay() {
    return display;
  }

  public void setDisplay(Display display) {
    this.display = display;
  }

  @EditableProperty(name = "Body")
  public Color getBodyColor() {
    return bodyColor;
  }

  public void setBodyColor(Color bodyColor) {
    this.bodyColor = bodyColor;
  }

  @EditableProperty(name = "Label")
  public Color getLabelColor() {
    return labelColor;
  }

  public void setLabelColor(Color labelColor) {
    this.labelColor = labelColor;
  }

  public static enum View {

    TOP("Top"), BOTTOM("Bottom");

    private final String title;

    private View(String title) {
      this.title = title;
    }

    @Override
    public String toString() {
      return title;
    }
  }
}
