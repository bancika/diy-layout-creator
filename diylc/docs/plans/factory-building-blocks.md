# Factory Building Blocks

Ship ready-made, wired and valued subcircuits for the areas DIYLC users work in most, so that a
user starts a tube amp, a guitar harness or a pedal from working stages rather than from loose
parts.

## 1. Where things stand

- Factory blocks ship in `diylc-core/src/main/resources/import-defaults/blocks.xml` as a list of
  `BuildingBlock` (name, `createdOn`, components). At startup
  `BuildingBlockManager.importDefaultBlocks` copies every block whose `createdOn` is later than the
  stored import date into the user's blocks folder as `<name>.diy`. From then on the file belongs to
  the user. `DefaultBlocksTest` checks that the file loads.
- Three blocks ship today: *TO-92 w/ 3 Leads*, *TO-92 w/ 2 Leads* and *Title Block*.
- The blocks folder is flat. The toolbox tab and the tree list blocks alphabetically by name.
- A plain click places a block in **composite mode**: one rigid component whose children are frozen
  (D8 in `composite-building-blocks.md`) and whose switches are inert (D6). Group mode is one popup
  item away.

The sample corpus in `diylc-regression-data/input` (97 projects) supports the three areas chosen
below. `PotentiometerPanel` appears in 37 projects, `MiniToggleSwitch` in 22, turret boards in 18,
`TransformerCoil` in 15, tube sockets in 14, vero and perf boards in 25, and triode and pentode
symbols in 7 each.

## 2. Prerequisites

None of the blocks below works as a composite. Placed as a composite, a gain stage's plate resistor
cannot be changed, and a harness's switch drops out of the netlist, so continuity checks and the AI
Assistant analyse the wrong circuit. These three items come before any content.

### P1. Default instantiation mode per block (done)

Each block records how a plain click places it: as a single component (composite) or as separate
components (group). Every block in this plan is set to separate components.

- **Storage.** `Project.blockMode` is written on the root element of the block file
  (`<blockMode>GROUP</blockMode>`). The setter stores `null` for `COMPOSITE` and the getter returns
  `COMPOSITE` for `null`, so ordinary projects and single-component blocks are written exactly as
  before. `BuildingBlock.blockMode` carries the setting in `blocks.xml`, and
  `BuildingBlockPackage.blockModes` carries it in exported packages.
- **API.** `IBlockProcessor` has `loadBlock(name)` (the block's own mode), `getBlockMode`,
  `setBlockMode` (rewrites only the mode), and `saveSelectionAsBlock(name, mode)`.
- **UI.** The *Save as Building Block* dialog has *Place as: Single component / Separate
  components*. Picking an existing block's name in the drop-down selects that block's setting. The
  block popup in the toolbox and the tree has *Place as Separate Components by Default* and an
  insert item for the other mode: *Insert as Separate Components* or *Insert as Single Component*.
  Every click path (toolbox, tree, favorites, recent items, repeat-last, F-keys) uses the block's
  setting.
- **Older versions.** v6.13 skips project fields it does not know and warns that the file comes from
  a newer version. `BuildingBlockManagerTest.blockFileOpensInAVersionThatDoesNotKnowTheMode` covers
  this. v6.13 has no blocks folder, so only someone who opens a shared block file there sees the
  warning.

The mode is not inferred from the block's contents and is not remembered from the last insert. Both
would change behaviour invisibly. Editable composite children are out of scope.

### P2. Names and grouping

Blocks get plain descriptive names with no area prefix: `Triode Gain Stage`, `Strat Harness`,
`3PDT True Bypass Wiring`. Names become file names, so they avoid `\ / : * ? " < > |`. A factory
block is not imported when the user already has a block of the same name (`findExisting`), so names
should be specific enough not to collide with common user names.

Block names are not translated. They become file names the user owns and can rename.

v1 keeps the flat alphabetical list, with factory blocks mixed in among the user's own.
Sub-categories (subfolders in the blocks folder, shown as tree nodes and toolbox groups) may come
later. They need their own small plan, because favorites, recent items and shortcuts key on the
block name.

### P3. Authoring and verification

Blocks are drawn in DIYLC, saved as blocks, exported with *Export Building Blocks*, and pasted into
`blocks.xml` with `createdOn` set to the release date and `defaultMode` set to `GROUP`.
`DefaultBlocksTest` is extended to check that:

- names are unique and file-name safe, and every block has `createdOn`;
- no block contains a `CompositeComponent`;
- each circuit block's netlist matches an expected connection list written into the test, for
  example `V1.plate - R1.2 - C1.1`. For harnesses the test checks every switch position. This is the
  only check that the wiring is electrically right, and it guards against a later edit to a
  component's pin order that silently rewires a factory block.

Each block is also opened and inspected in the running application before it ships: placement,
snapping of the open ends, and a look at the netlist.

## 3. Conventions for every block

- **Textbook values, sourced.** Each block uses the values found in the classic circuit it stands
  for, such as the 12AX7 stage in the Fender and Marshall preamps. The source is noted next to the
  block's entry in section 4.
- **Open ends on the grid.** Every terminal the user connects to ends in a short wire stub on a grid
  point, so that it snaps.
- **Net labels only.** Schematic blocks label open ends that name a net, where that helps:
  `B+1`, `B+2`, `-Vbias`, `Vref`, `9V`. Nothing else: no captions, titles or explanatory text.
  Part names (`R1`, `C1`, `V1`) and values are shown the way a freshly placed component shows them.
- **One kind per block.** A block is either schematic symbols joined by `OrthogonalLine`, or
  physical parts joined by `HookupWire`. Never both.
- **Compact and readable.** Signal flows left to right, supply at the top and ground at the bottom.
  Children are named the way a fresh project would name them.

## 4. Scope

### 4.1 Tube amps (schematic)

| Block | Contents |
| --- | --- |
| Triode Gain Stage | Triode, plate resistor 100k, cathode resistor 1.5k, cathode bypass 22uF, grid leak 1M, coupling cap 22nF |
| Cathode Follower | DC-coupled triode, cathode resistor 100k (Marshall/Fender style) |
| Long-Tail Pair Phase Inverter | Dual triode, tail resistor, bias resistor, plate resistors 82k/100k, grid leaks, coupling caps |
| Cathodyne Phase Inverter | Triode with equal plate and cathode loads, two coupling caps |
| Single-Ended Output | Pentode, cathode bias resistor and bypass cap, grid leak, grid stopper, OT primary and secondary |
| Push-Pull Output | Two pentodes, grid stoppers, bias feed resistors, centre-tapped OT, secondary |
| FMV Tone Stack | Treble, bass and middle pots, slope resistor, three caps (Fender values) |
| Power Supply Filter Chain | Rectifier, reservoir cap, dropping resistors and filter caps for three B+ nodes |
| Fixed Bias Supply | Diode, dropping resistor, filter caps, bias pot |

The treble-cutting snubber cap across the plate resistor is left out of the gain stage. Most amps
do without it, and the user adds it where wanted.

Tube amp layouts (turret and eyelet boards) are out of scope. Their placement depends on the
board and chassis, so a fixed block would rarely fit.

### 4.2 Guitar wiring (layout, without pickups)

Each harness is a switch, pots, tone cap(s) and an output jack, prewired with `HookupWire`, with the
switch lugs for pickup leads left open.

| Block | Contents |
| --- | --- |
| Strat Harness | 5-way lever switch, volume, two tones, 22nF cap, jack |
| Tele Harness | 3-way lever switch, volume, tone, 22nF cap, jack |
| Les Paul Harness | 3-way toggle (`LPSwitch`), two volumes, two tones, two 22nF caps, jack (modern wiring) |
| Jazz Bass Harness | Two volumes, tone, 47nF cap, jack |
| P Bass / Single Pickup Harness | Volume, tone, cap, jack |

Lug assignments come from the manufacturers' published wiring diagrams, not from memory. Each
harness's netlist is checked in every switch position.

### 4.3 Pedals

| Block | Kind | Contents |
| --- | --- | --- |
| 3PDT True Bypass Wiring | Layout | 3PDT footswitch (`MiniToggleSwitch`), input and output jacks, DC jack, LED and resistor, wired off-board |
| Power Input and Vref | Schematic | DC jack, reverse-polarity diode, filter cap, 9V/2 reference divider with cap |
| BJT Common-Emitter Stage | Schematic | Transistor, collector, emitter and bias resistors, coupling caps |
| JFET Source Follower | Schematic | JFET, source and gate resistors, coupling caps |
| Op-Amp Non-Inverting Stage | Schematic | Op-amp, feedback resistor, gain resistor and cap, Vref input bias |
| Diode Clipper | Schematic | Clipping diode pair to ground |

### 4.4 Later

Not in v1, listed in rough order of value:

- Linear regulator (78xx) with input and output caps, layout and schematic.
- Bridge rectifier with reservoir cap.
- LM386 power amp.
- Eurorack power entry: 10-pin header, protection diodes, decoupling caps.
- Tube socket helpers in the style of the TO-92 blocks: 9-pin socket with a twisted heater pair.
- Les Paul '50s wiring variant, HSS Strat, push-pull coil split.

## 5. Gaps in the component library

Found while scoping. Each needs a decision before the block that depends on it:

- **Output transformer.** It has no single schematic symbol. It is built from `TransformerCoil` and
  `TransformerCore`, which is fine inside a block.
- **Op-amp symbol.** Check that `ICSymbol` draws the triangle form with correct pin roles before
  building the op-amp stage.
- **Pot casing ground.** Guitar harnesses solder grounds to the pot backs. Check whether
  `PotentiometerPanel` exposes a casing point. If it does not, the ground bus runs to a lug.

## 6. Order of work

1. Run the regression suite once for P1, because it touches project serialization.
2. P3 checks in `DefaultBlocksTest`.
3. Tube amp blocks (4.1). They need no new components.
4. Guitar harnesses (4.2), after the pot casing check.
5. Pedal blocks (4.3), after the op-amp symbol check.
6. A `NEW_FEATURE` entry in `update.xml` for each batch that ships.

Each batch can ship on its own. Its `createdOn` date makes existing users pick it up on the next
start.
