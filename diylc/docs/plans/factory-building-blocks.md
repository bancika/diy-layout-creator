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
  (D8 in `composite-building-blocks.md`) and whose switches are inert (D6). Placing it as separate
  components is one popup item away.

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
components. Separate components are placed ungrouped, because the user almost always takes a block
apart to wire it in; anyone who wants it kept together groups it while it is still selected. Every
block in this plan is set to separate components.

- **Storage.** `Project.blockMode` is written on the root element of the block file
  (`<blockMode>SEPARATE</blockMode>`). The setter stores `null` for `COMPOSITE` and the getter returns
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
`blocks.xml` with `createdOn` set to the release date and `blockMode` set to `SEPARATE`.

`DefaultBlocksTest` (done) checks that:

- names are unique without regard to case, and every block has `createdOn` and components;
- no block contains a `CompositeComponent`;
- every block placed as separate components has a file-name-safe name, and its netlist in every
  switch position matches `diylc-library/src/test/resources/factory-blocks/<block name>.txt`. A
  missing file fails the test and prints the block's netlist. That output is reviewed against the
  circuit's source before it is saved as the expected file. This is the only check that the wiring
  is electrically right, and it catches a later change to a component's pin order that silently
  rewires a factory block.

Each block is also opened and inspected in the running application before it ships: placement,
snapping of the open ends, and a look at the netlist.

## 3. Conventions for every block

- **Textbook values, sourced.** Each block uses the values found in the classic circuit it stands
  for, such as the 12AX7 stage in the Fender and Marshall preamps. The source is noted next to the
  block's entry in section 4.
- **Open ends on the grid.** Every terminal the user connects to ends in a short wire stub on a grid
  point, so that it snaps.
- **Net labels only.** Schematic blocks name nets with `Common Node` tags, which connect in the
  netlist: `B+1` (output transformer), `B+2` (screens), `B+3` (preamp and phase inverter),
  `-Vbias`, `Vref`, `9V`. Blocks placed together are therefore connected without editing. Nothing
  else: no captions, titles or explanatory text.
- **Part labels.** Resistors, caps, diodes and pots show name and value (`R2 100K`). Tubes show
  only the name, because a longer label runs into the cathode lead.
- **Ground one grid below** in new blocks: a ground symbol hangs on a one-grid wire stub below its
  node. The gain stage, cathode-bias push-pull and FMV blocks follow this; the other tube blocks
  still place grounds on part ends.
- **One kind per block.** A block is either schematic symbols joined by `StraightLine` (`Line`
  connects nothing), or physical parts joined by `HookupWire`. Never both.
- **Compact and readable.** Signal flows left to right, supply at the top and ground at the bottom.
  Children are named the way a fresh project would name them.

## 4. Scope

### 4.1 Tube amps (schematic) (done)

Eleven blocks shipped in 6.14.0. Blocks are generated by a throwaway program from grid
coordinates, rendered to PNG for review, and their netlists checked before saving them as expected
files.

| Block | Values and source |
| --- | --- |
| Triode Gain Stage | 12AX7, grid leak 1M, grid stopper 10k, plate 100k, cathode 1.5k with 22uF, coupling 22nF |
| Cathode Follower | 12AX7, DC-coupled, cathode 100k (Marshall) |
| Long-Tail Pair Phase Inverter | 12AX7 pair, 82k/100k plates, 470 bias, 10k tail, 1M grid leaks, 22nF in and out, 100nF AC shunt (Marshall JCM800) |
| Cathodyne Phase Inverter | 12AX7, 56k plate and cathode loads, 1.5k bias, 1M grid leak, 100nF outputs (Fender 5E3) |
| Single-Ended Output | 6V6, 220k grid leak, 1.5k stopper, 470 screen, 470 cathode with 22uF, OT (Champ style; the Champ has no screen resistor) |
| Push-Pull Output (Fixed Bias) | 6L6 pair, 1.5k stoppers, 470 screens, 220k bias feeds to `-Vbias`, centre-tapped OT (Fender AB763) |
| Push-Pull Output (Cathode Bias) | 6V6 pair, 1.5k stoppers, 470 screens, 220k grid leaks, shared 250 cathode with 25uF (Fender 5E3, which has neither stoppers nor screen resistors) |
| FMV Tone Stack | 250pF, 100k slope, 100nF, 47nF, 250k treble, 250k bass, 10k mid (Fender AB763) |
| Power Supply Filter Chain (Tube Rectifier) | GZ34, 32uF, 1k, 22uF, 10k, 22uF for B+1 to B+3 (typical, no single source) |
| Power Supply Filter Chain (Solid-State Rectifier) | Two 1N4007 for a centre-tapped winding, same chain |
| Fixed Bias Supply | 1N4007, 50uF, 1k, 50uF, 25k pot with 15k to ground so the bias cannot reach 0V (typical) |

The treble-cutting snubber cap across the plate resistor is left out of the gain stage. Most amps
do without it, and the user adds it where wanted.

Tube amp layouts (turret and eyelet boards) are out of scope. Their placement depends on the
board and chassis, so a fixed block would rarely fit.

### 4.2 Guitar wiring (layout, without pickups) (done)

Eight blocks shipped in 6.14.0, generated and reviewed the same way as the tube blocks.

| Block | Contents and wiring |
| --- | --- |
| Strat Harness | Fender 5-way (`DP3T_5pos`): deck A takes the pickups (bridge, middle, neck) and feeds the volume; deck B feeds the two tone wipers, its common jumpered to deck A's. Tone lug 1s tied, one cap to ground. 250K log pots, 0.047uF |
| HSS Strat Harness | The Strat harness with deck B's bridge lug jumpered to its middle lug, so the second tone (`Tone Middle/Bridge`) also covers the bridge humbucker. 250K, 0.047uF |
| Tele Harness | Modern Fender 3-way (`DP3T`): bridge lead on deck A's first two lugs, neck lead on deck B's last two, both commons to the volume input. Tone fed from the volume input. 250K, 0.047uF |
| Les Paul Harness | Modern Gibson, seen from the back with the bridge pots on the left: each cap from the volume input lug to the tone wiper, tone lug 1 to ground. 500K, two 0.022uF |
| Les Paul '50s Harness | As the modern one, but each cap from the volume wiper to the tone wiper; the tone pots sit 3 grid units right so the caps stay vertical. 500K, two 0.022uF |
| Les Paul Coil Split Harness | The modern one with a push-pull DPDT on the back of each tone pot, lying sideways below the caption. One pole splits: coil tap on the middle lug, an outer lug wired to the pot-back ground point; the other pole is free |
| Jazz Bass Harness | Two volumes in parallel, tone after them. 250K, 0.047uF |
| P Bass Harness | Volume, tone fed from the volume input. 250K, 0.047uF. Suits any single-pickup instrument |

Conventions for the harnesses:

- **Grounds on the pot backs.** A ground point on a pot back is where wire ends meet: volume lug 1,
  tone cap or tone lug 1, jack sleeve, and the ground wire bonding the pots. Ends at the same point
  connect, so the grounds form one net with no change to the pot component.
- **Pickup lugs left open.** Pickup hot leads go on the switch lugs (or volume lug 3 where there is
  no switch); pickup ground leads go on a ground point.
- **Named pots** (`Volume`, `Tone Neck`), which placement keeps while the project leaves the name
  free.
- **Wire colours:** blue for the hot path, yellow for the output to the jack tip, green for tone,
  black for ground. Wires are routed around lugs and pot captions.
- **Tone caps** are Orange Drop 225P from the film capacitor datasheet, drawn at half size (body
  and lead spacing) so that they fit beside the pot captions, and placed last in the block so that
  they draw over the wires.

The wiring follows the standard Fender and Gibson schemes; the Strat tone wiring matches the
sample strat in `diylc-regression-data`. No manufacturer diagram was consulted. Each switch position
was checked once with temporary net labels on the pickup lugs. The stored netlists cannot catch a
mistake on the pickup side of a switch, because nothing is attached to those lugs in the block.

### 4.3 Pedals (done)

Six blocks shipped in 6.14.0. Values are typical textbook values, not taken from a named pedal.

| Block | Kind | Contents |
| --- | --- | --- |
| 3PDT True Bypass Wiring | Layout | 3PDT seen from the lugs, up is the effect: left pole switches the output, middle pole grounds the LED cathode, right pole switches the input, a jumper across the bottom lugs bypasses. 4.7K LED resistor. Board wires land on `IN`, `OUT`, `9V` and `GND` tags. Every ground ends on the input jack's sleeve |
| Power Input and Vref | Schematic | 1N5817 Schottky in series, 100uF, 10K/10K divider with 47uF to `Vref`. No DC jack: there is no schematic symbol for one |
| BJT Common-Emitter Stage | Schematic | 2N5088, 100K/22K bias, 4.7K collector, 1K emitter (collector near 4.4V), 100nF in, 1uF out |
| JFET Source Follower | Schematic | J201, 1M gate resistor to `Vref`, 10K source, 100nF in, 1uF out |
| Op-Amp Non-Inverting Stage | Schematic | TL072 with the symbol flipped so + is on top, 1M bias to `Vref`, 100K feedback, 10K and 1uF to ground (gain 11), 100nF in, 1uF out |
| Diode Clipper | Schematic | Two 1N4148 back to back to ground, no series resistor |

A wire that has to go around more than one part uses the seven-point `HookupWire`, two curves
joined in the middle.

### 4.4 Later

Not in v1, listed in rough order of value:

- Bridge rectifier with reservoir cap (done): a schematic, four 1N4007 in the usual diamond with the
  AC inputs on the top and bottom corners, - grounded and + to a 1000uF reservoir cap.
- Linear regulator (78xx) with input and output caps. Dropped for now: there is no schematic symbol
  for a regulator, and a TO-220 on stripboard was drafted and not wanted. A stripboard block would
  also need `DefaultBlocksTest` to draw each block first, since connections through strips come
  from the areas recorded while drawing.
- LM386 power amp (done): the datasheet's gain-20 circuit, 10K volume into + with - grounded, 9V
  with a 100uF bypass cap, 10R and 47nF Zobel, 220uF to a bare speaker wire. The 5-pin `IC` symbol
  has no pins 1, 7 and 8, which stay open.
- Eurorack power entry (done): a shrouded 2x5 header on five strips (-12V, three ground, +12V), a
  1N5817 bridging a trace cut in each supply strip, a 10uF Nichicon FW after each, rails labelled
  at the board edge. `DefaultBlocksTest` draws each block before building its netlist, so
  connections through strips are checked.
- Tube socket with a twisted heater pair: not doable as it stands. `Twisted Leads` is one
  conductor drawn as a pair, so a two-wire heater pair cannot be drawn honestly.
- Pickups with colour-coded leads (done): a 4-conductor humbucker with a 2-inch AWG 24 lead on
  each coil end in the maker's colour code. The bare ground lead is left out: the pickup has no
  terminal for it. Full-size: Seymour Duncan, DiMarzio (also
  Tonerider and EMG HZ), Gibson, Fender, Bare Knuckle, Fralin. Single-size rail humbucker (the
  single-coil pickup set to 4 leads): Seymour Duncan, DiMarzio. Codes are from Bare Knuckle's
  conversion chart, which labels every lead by coil end, checked against the Tonerider and
  guitar-repairs.co.uk charts and DiMarzio's FAQ; Fralin rests on the Bare Knuckle chart alone.
  Plain single coils and P-90s are left out: two leads whose colours vary by model and year. The
  stored netlists are empty and catch leads touching each other; the colour on each terminal was
  checked once with temporary net labels on the free ends.
- Tube-Town LND150 FX-Loop (done, 6.15.0): the finished PCB with its send and return jacks and
  wiring pads, drawn by the maintainer. Placed as a single component, unlike the other blocks here,
  because it is a bought module. It has no reviewed netlist: the circuit on the board is not drawn.
- Nothing else queued; Les Paul '50s, HSS Strat and the coil split harness are done (4.2).

## 5. Gaps in the component library

Found while scoping. Parts that are missing outright, such as the regulator and DC jack symbols,
are tracked in `missing-components.md`. The decisions that shape the blocks:

- **Output transformer.** It has no single schematic symbol. It is built from `TransformerCoil` and
  `TransformerCore`, which is fine inside a block.
- **DC jack and regulator symbols.** Neither exists, so the pedal power input block starts at an
  open wire and the 78xx block waits.
- **Pot casing.** `PotentiometerPanel` has no casing terminal and its back does not conduct, so a
  wire end on the back of a pot connects only to other ends at the same point. The harnesses rely
  on that. A conductive back was rejected because a push-pull switch drawn over a pot would short
  its lugs to ground; a casing terminal was rejected as a compatibility risk for little gain.

## 6. Order of work

1. Run the regression suite once for P1, because it touches project serialization.
2. Section 4.4, if wanted, with a `NEW_FEATURE` entry in `update.xml` for each batch that ships.

Each batch can ship on its own. Its `createdOn` date makes existing users pick it up on the next
start.
