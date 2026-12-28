# Toroidal Transformer

A chassis-mount toroidal mains transformer, seen from the top or the bottom: a round body sized by
its diameter, any number of coils, and one terminal per lead on the edge for the user to wire up.

Status: implemented.

## 1. Scope

- New class `ToroidalTransformer` in `org.diylc.components.passive`, category `Passive`, prefix `T`.
- Separate from the bell-end `Transformer` of `audio-coverage-roadmap.md` §7.1: a round body with
  leads at any angle shares neither outline nor terminal layout with it (roadmap D3). The winding
  model of §3 is meant to be reused there.
- Out of scope: a schematic symbol (`Transformer Coil` + `Transformer Core` cover it), Gerber output
  (no PCB footprint), and any electrical check of VA against the windings.

## 2. Design decisions

| # | Decision | Rationale |
|---|---|---|
| D1 | `Diameter` alone sets the size; `Core VA` is a rating shown on the part and in the BOM. A datasheet model sets both | Diameter does not follow from VA: in the series of §6 the 60 VA part is wider (91.5 mm) than the 80 VA one (87.5 mm). Resizing a drawn part because its rating was edited would also move every terminal |
| D2 | `Core VA` is a whole number, not `Power` | `Power` only knows watts, and VA is not watts |
| D3 | Control point 0 is the center of the body and never connects; the leads follow it, coil by coil | As on `TubeSocket`. The body stays put when coils are added, retapped or moved |
| D4 | A coil has a name, a position and an ordered list of lead names. A tap is simply another lead between the first and the last | `0, 115, 230` is a tapped primary and `275, CT, 275` a center-tapped HT winding, with no separate tap settings |
| D4a | A coil has an optional current, left empty for a primary | A winder needs the current of every secondary, which `Core VA` alone does not give. That of a primary follows from the rating |
| D5 | Position is a whole hour, 1 to 12, seen from the top with 12 at the top | It is part of the design ordered from the winder, so it describes the transformer and not how it is drawn |
| D6 | `Angle` turns the whole part by any number of degrees, on top of the positions, and never changes them | The same transformer can be bolted down any way round. As on `TubeSocket` |
| D7 | `View` is `Bottom` (default) or `Top`. Bottom is the top mirrored left to right: 12 stays at the top and 3 o'clock is drawn on the left | Layouts mostly show the inside of the chassis, which sees the bottom. The positions still read as ordered in either view |
| D8 | The view is applied before the angle, so a positive angle always turns clockwise on screen | Otherwise the rotate command would turn a bottom view the wrong way |
| D9 | Leads are ordered clockwise seen from the top, and centered on the coil's position | One rule that holds all the way round; the bottom view shows them counterclockwise, as in reality |
| D10 | Coils at the same position share it: they sit side by side in list order, one lead's gap apart, and the whole group is centered | Normal on real parts: the series of §6 specifies "Pri/Sec leads 0 deg", every lead leaving at one place |
| D11 | Coils at different positions are never pushed apart, even if their leads overlap on a small core | The position asked for is the position drawn; the overlap is visible and moving a coil fixes it |
| D12 | Terminals sit right on the edge of the body, with no lead drawn. There is no lead color | The wire the user draws from the terminal is the lead, and has a color of its own |
| D13 | No connection between the leads of a coil in continuity or the netlist | A winding is a component, not a wire: joining its ends would report a short across the mains |
| D14 | Rotates, does not mirror | `View` already gives the mirror image that exists in reality |

## 3. Model

```java
public class ToroidalTransformer extends AbstractAngledComponent<String>
    implements IDatasheetSupport {
  private String value = "";          // part number
  private int coreVA;
  private Size diameter;
  private Size plateDiameter;         // 0 draws an open center hole
  private Size leadSpacing;           // along the edge
  private View view;                  // TOP, BOTTOM
  private Display display;            // name, value and rating on the plate
  private Coil[] coils;
  private Point2D[] controlPoints;    // [0] is the center
}                                     // the angle is inherited

public final class Coil {             // immutable, with equals/hashCode
  private final String name;          // "Pri 1"
  private final int position;         // 1 to 12
  private final String[] leads;       // "0", "115", "230"
  private final Current current;      // what it has to supply, null when not specified
}
```

- `Coil` is a class, not a record: XStream 1.4.21 has to read it back from project files, and it
  must be immutable because `AbstractComponent.clone()` copies the array by reference.
- It is an array because `AbstractComponent.compareObjects` compares arrays element by element,
  which change detection and undo rely on, and the AI property parser already reads arrays.

### Terminals

With `R` the radius of the body, `s` the lead spacing and a group of `n` slots (the leads, plus one
empty slot between coils sharing the position), slot `i` is drawn at

    local  = position * 30 + (i - (n - 1) / 2) * s / R * 180 / pi
    screen = (Bottom ? -local : local) + Angle          (degrees clockwise from the top)

- `getControlPointNodeName(i)`: `<coil>.<lead>` with spaces as underscores, e.g. `Pri_1.115`.
  Leads that `Node.railName` would read as the same net, such as repeated names or `CT_1` and
  `CT_2`, get a letter (`HT.275A`, `HT.275B`), or the netlist would short them.
- Leads are sticky, the center is not. `canControlPointOverlap` is true for all, or an overlap (D11)
  would make the component impossible to drag.
- Each terminal is a small tinned dot that is its continuity area. Terminals lie on a circle and so
  off the grid; the dot gives a wire snapped to the grid something to land on.
- `AngledComponentTransformer` rotates it unchanged: it moves the points around the pivot, center
  included, and then sets the angle, which recomputes the leads from the center.

### Bill of materials

`getValueForDisplay` gives the part number, the rating and every coil, enough to order the part:
`50 VA; Pri 1 0-115 @12:00; Sec 1 0-15 1.67A @6:00`. It has no commas, for the CSV export. As it is
too long for a keyword, the keyword is the type name.

## 4. Appearance

- Body in the color of the wrapping tape with faint winding lines and a tinned dot per terminal.
- The middle tells the views apart. The top shows the dished mounting plate, sized by
  `Plate Diameter`, and the mounting bolt. The bottom shows the center hole of the core with the inside of
  the plate behind it, and in the middle the mounting hole, the size of the bolt, an actual opening that serves as the
  reference for drilling the chassis. The rubber pads are not drawn.
- Outline mode and dragging show only the edge of the body, the center hole, the mounting hole, the
  terminals and the labels, in either view.
- Lead names run along the radius just inside the edge, turned to stay readable on the left half.
  Coil names follow the circle further in, each at its own leads. Coils sharing a position stack
  theirs when they are too long for that, and are drawn without names when the stack would reach the
  plate. Default and datasheet names are short (`Pri 1`) so that they fit even on the 15 VA body. No text is ever mirrored, in either view.
- Name and rating go on the plate, between the edge of the center hole and the bolt, where no coil can reach. With no plate they go
  in the center hole.
- A new part is 50 VA, 81 mm, with two `0, 115` primaries at 12 and two `0, 15` secondaries at 6,
  so the first thing the user sees is several coils and that they can sit in different places.

## 5. Editing the coils

A table is too big for a row of the property editor, so it opens in a dialog of its own, as
the color picker does:

- `CoilsEditor` in `org.diylc.swing.gui.editor` is what the property editor shows: a summary such as
  `4 coils, 11 leads` that opens the dialog when clicked, following `ColorEditor`. Registered in
  `FieldEditorFactory` by property type.
- `CoilsDialog`, a modal `ButtonDialog`, holds the table: a row per coil with Name, Position (1:00
  to 12:00), Leads (`0, 115, 230`) and Current (`150mA`), and buttons to add, remove and reorder. OK commits a cell that is
  still being edited; Cancel leaves the property alone.
- As the dialog is separate, Enter in the table does not reach the property editor's OK.
- OK rejects an empty list, a coil with fewer than two leads, and blank names.
- `ComponentProcessor` compares arrays by content, so two selected parts with identical coils do not
  show as having different values.
- The AI sets properties from text. `AiPropertyApplier` splits arrays on `/` and reads
  each entry with the static parse method of its type, `Coil.parse("HT @ 5, 150mA: 275, CT, 275")`
  here. The catalog and the project export write the same form. An `@AiNote` documents it and the
  order of the terminals.
- `PinoutAnalyzer` has no domain for this type and lists the pins of the default part as fixed,
  so the note says that the coils decide the terminals.

## 6. Datasheet

Multicomp MCTA general purpose series, 65 models, all with 2 x 115 V primaries and two equal
secondaries. Source: [data sheet V1.0, 20/01/17](https://www.logosfoundation.org/instrum_gwr/per/datasheets/Multicomp_toroidal.pdf).

| VA | Diameter | Height | Plate | Secondaries (2 x V) |
| --- | --- | --- | --- | --- |
| 15 | 64.5 mm | 30.5 mm | 50 mm | 6, 9, 12, 15, 18 |
| 30 | 73 mm | 31 mm | 50 mm | 6, 9, 12, 15, 18, 25 |
| 50 | 81 mm | 34.5 mm | 50 mm | 6, 9, 12, 15, 18, 25, 55 |
| 60 | 91.5 mm | 39 mm | 70 mm | 9, 12, 15, 18, 25 |
| 80 | 87.5 mm | 39 mm | 70 mm | 9, 12, 15, 18, 25, 55 |
| 100 | 91 mm | 46 mm | 70 mm | 12, 15, 18, 25 |
| 120 | 95 mm | 47 mm | 70 mm | 12, 15, 18, 25, 55 |
| 160 | 105 mm | 47 mm | 90 mm | 12, 15, 18, 25, 30, 55 |
| 225 | 110.5 mm | 51 mm | 90 mm | 12, 15, 18, 25, 30, 55 |
| 250 | 119.5 mm | 53.5 mm | 90 mm | 12, 18, 25, 30, 35, 40, 45, 50 |
| 300 | 125.5 mm | 54 mm | 90 mm | 25, 30, 35, 55 |
| 1000 | 167 mm | 70.5 mm | 145 mm | 40, 50, 55 |

- Row: `Group,VA,Model,Diameter,Plate,Primary,Secondary`. A model replaces the coils: the
  primaries take the position of the first coil on the part and the secondaries that of the last. The
  current of each secondary is half the rating divided by its voltage.
- The sheet asks for 5 mm more than the diameter; the drawing uses the plain diameter.
- Not sourced: the size of the center hole and of the mounting bolt (6 mm).
- Hammond 182 and Antek would cover tube amp voltages. Neither could be retrieved yet.
