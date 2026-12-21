# Missing Components

Parts DIYLC cannot draw today, collected in one place so they can be prioritized. Nothing here is
ranked. Corpus figures (files in `diylc-regression-data/input` that draw the part by hand) and the
reasoning behind each item come from `audio-coverage-roadmap.md`; gaps found while building the
factory blocks come from `factory-building-blocks.md`. Checked against the 170 components the
library registers.

## Rules for what counts

- A part that can be assembled honestly from components that already ship is a **factory building
  block**, not a class (roadmap D7). Those are listed in the last section, not as gaps.
- A new variant of an existing footprint is an enum constant or a `Version` property on the
  existing class, not a new class.

## Schematic symbols

| Part | What exists | Notes |
| --- | --- | --- |
| Voltage regulator (78xx/79xx, LM317) | TO-220 package for layouts only | Blocks the 78xx factory block. Box with IN, GND, OUT (ADJ for LM317) |
| DC jack | `Plastic DC Jack` for layouts only | Pedal power block starts at a bare wire because of it |
| Bridge rectifier | `Bridge Rectifier` package for layouts only | The factory block draws four `Diode` symbols, which works; a single symbol would be optional |
| Speaker | nothing | 25 corpus files. Pairs with the physical speaker below |
| Momentary switch / push button | `Tactile Micro-Switch` for layouts, `Switch (Latching)` symbol | The one missing switch primitive |
| Relay | `Mini Relay` for layouts only | |
| Photoresistor (LDR), opto-isolator | nothing | Opto-isolator follows once the LDR symbol exists |
| Thermistor, varistor | nothing | |
| SCR, triac | nothing | |
| Crystal | `Crystal Oscillator` for layouts only | |
| Beam tetrode, dual-triode envelope | `Triode`, `Pentode` | A 12AX7 is drawn as two separate triodes |
| Chassis and earth ground | `Ground` with Default and Triangle types | Matters for amp safety drawings; likely a new `GroundSymbolType` constant |

## Physical parts

| Part | What exists | Notes |
| --- | --- | --- |
| Power and output transformer | `Mini Signal Transformer`, `Transformer Coil` + `Transformer Core` symbols | 27 files label an OT, 15 a PT. Planned as one `Transformer` class with a Power / Output / Choke type |
| Choke | nothing | 21 files. Rides on the transformer class as its third type |
| Speaker | nothing | Round frame, diameter, two terminals, impedance |
| Footswitch (3PDT stomp body) | `Mini Toggle Switch` does 3PDT electrically | ~20 files. Round body, 3x3 lug grid; reuse `ToggleSwitchType`. Add a momentary SPST |
| Photoresistor (LDR) | dormant `LDRSensorModule` breakout only | 10 files. Two-lead part |
| Reverb tank | nothing | 6 files |
| Hi-fi connectors: XLR, binding post, banana, speakON, 5-pin DIN, BNC | `RCA Jack`, `Phono Jack` | No corpus hits; hi-fi is the weakest area of the library |
| Power packages TO-247, TO-264, TO-3P, and a bolt-on heat sink | TO-92 to TO-3, `Heat Sink Resistor` | A current power amp cannot be drawn |
| Mains safety parts: NTC inrush thermistor, MOV, X and Y capacitors | nothing | 1 corpus file mentions an NTC |
| Pickups: Jazzmaster, lipstick, Rickenbacker toaster, gold foil, piezo | Single coil, humbucker, P-90, bass pickups | No corpus hits |

## Finished code that is switched off

These classes exist with their `@ComponentDescriptor` commented out:

| Class | State |
| --- | --- |
| `passive/AirCoreInductor` | Body works; uncomment and restore imports. Prerequisite for speaker crossovers |
| `passive/BoxTrimmer` | Body works, transformer exists; uncomment and restore imports |
| `misc/Loadline` | Body works; uncomment and restore imports |
| `passive/AxialAirCoreInductor` | Stub extending the wrong base class; rewrite or delete |

## Not gaps: composable as factory blocks

Decided to ship as blocks rather than classes:

- **Push-pull pot**: `Potentiometer` + DPDT `Mini Toggle Switch`. The switch drawn over the pot must
  not short its lugs, since the pot's back does not conduct.
- **Dual-concentric pot**: two `Potentiometer` instances at one position.
- **Transformer symbol with taps**: `Transformer Coil` x2 + `Transformer Core`, as the tube amp
  output blocks already do.
- **Vactrol**: `LED` + the photoresistor above, once it exists.

Rejected: a casing terminal on `Potentiometer`. Wire ends meeting at the same point on the pot's
back already join grounds, and a new terminal would change a class placed in 195 corpus projects.
