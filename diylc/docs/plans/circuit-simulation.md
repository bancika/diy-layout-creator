# Circuit Simulation and NAM Export

Playing a guitar clip through the circuit in a project, and exporting that circuit as training audio
for a Neural Amp Modeler (NAM) model.

## 1. Goal

A pedal or amp drawn in DIYLC can be heard before it is built, wiring mistakes included. The same
rendering produces the dry/wet audio pair that NAM's trainer turns into a `.nam` file.

The simulator is the feature; NAM export is one of its outputs. Nothing is implemented in DIYLC yet.
A prototype outside the repository (§3) covers the path from `.diy` file to `.nam`.

## 2. Design decisions

| # | Decision | Choice | Rationale |
|---|---|---|---|
| S1 | Simulator | Our own transient solver in plain Java, in `diylc-core` | It matches ngspice on the prototype circuits and adds no dependency. ngspice stays a development-time check and does not ship. |
| S2 | How a part describes itself | A new interface in core, `ISimulatedComponent`, implemented by components in `diylc-library`. A part adds primitives (resistor, capacitor, diode, transistor, tube, op-amp) between its own terminals | Core must not know concrete component types. Same shape as `IGerberComponentSimple`. Layout parts and schematic symbols then share one path. |
| S3 | Connectivity | The existing netlist extraction without switch combinations, which uses each switch's `getSelectedPosition()` | One simulation needs one switch setup. Enumerating every combination fails on large projects: the limit is 1024, and `LargeBandMaster` has 16,777,216. |
| S4 | Knob position | A new nullable field on the potentiometer, set from the simulation panel; `null` reads as 50% | Switches already keep their position on the component. A map keyed by name would break, because names repeat within a project (31 of 94 sample projects). |
| S5 | Project settings | One nullable `SimulationSettings` object on `Project`: input, output, supply voltages, source and load resistance | Typed, and absent from projects that never use it. |
| S6 | Input, output and supply | The user picks them in the panel. Jacks, `IN`, `OUT` and supply labels, batteries and voltage source symbols are offered as defaults | Most drawings do not mark them: 75 of 94 sample projects have no ground symbol. |
| S7 | Device models | A data file per device family in `diylc-library`, looked up by part value, each row with its source | The value (`J201`, `12AX7`) is what users already enter. |
| S8 | Missing data | List every gap and do not run | A guessed model or value gives a plausible but wrong sound, and training hides the error. |
| S9 | NAM training | Not in DIYLC. Export the WAV pair and link to the instructions for TONE3000 and the local trainer | The trainer needs Python and PyTorch. TONE3000 trains a pair for free on its web page, but no API for it is documented. |
| S10 | Model scope | One `.nam` per knob setting | Knob-aware NAM models exist only in forks; upstream has not adopted them (issue 694). |

### Explicitly out of scope

- Lead dress, stray capacitance and noise. A layout and a schematic of the same circuit sound the
  same.
- Real-time playing through the circuit.
- Delay, reverb, chorus and tremolo in the NAM export. NAM does not capture them well.
- Digital chips and maker boards.

## 3. Evidence from the prototype

The prototype is in `~/GitHub/diylc-sim-prototype` on the maintainer's machine; its `README.md` has
the steps. It draws three schematics with DIYLC components, saves and reloads them, and simulates
them from the extracted netlist.

Error against ngspice at 4x oversampling, as error-to-signal ratio (ESR, lower is better):

| Circuit | 0.1 V peak input | 1 V peak input |
|---|---|---|
| JFET boost | 4e-11 | 2e-10 |
| Op-amp overdrive | 6e-9 | 2e-8 |
| Two-transistor fuzz | 6e-7 | 6e-5 |

- Every time step converged. Rendering takes 0.7 to 1.8 seconds per second of audio on a 2019 i7
  that is not throttled.
- Both simulators use the same device equations and typical part values, so this validates the
  solver, not how close the sound is to a real pedal.
- NAM's A2-Lite network, trained on 80 seconds of the overdrive's simulated audio, scores an ESR of
  0.0031 against the simulation on a guitar passage it never saw. Training took an hour on four CPU
  cores. All guitar signals so far are synthesized, and the listening test is pending.
- A separate benchmark of 12AX7 stages took 2 seconds per second of audio at 21 nodes and 10 at 61.
  It used a simpler solver, and some steps did not converge at 41 nodes and above. Output
  transformers, pentodes and feedback around a tube amp are untested.

### Solver design to carry over

- Nodal analysis with Newton iteration, SPICE junction limiting and step halving on failure.
- TR-BDF2 integration, which does not ring on clipping edges as the trapezoidal rule can.
- 4x oversampling, low-pass filtered before dropping to 48 kHz. Skipping the filter folds distortion
  harmonics into the audible range.

## 4. Gaps in today's data

Counts are from the 97 projects in `diylc-regression-data/input`.

| Gap | Extent | Needed for |
|---|---|---|
| Parts with no value | 45 of 78 `DIL_IC`, 90 of 155 `DiodePlastic`, 37 of 91 `TubeSocket` | Reported to the user (S8) |
| `TransformerCoil` and `AudioTransformer` have no electrical properties | All | Step 5 |
| Parts with both ends on one net | 12 of 92 projects | Step 4. Cause not investigated: the drawing or the extraction |

The new fields are nullable, so old files keep loading. Older versions of DIYLC open a newer file
with a warning about unknown properties; confirm this with a released build before shipping S4 and S5.

### The existing SPICE export

`SpiceSumarizer` cannot feed the simulator or ngspice: it writes no node 0 and no device models, and
it repeats part names. `Unit.getSpiceSuffix()` gives the right suffix for values that have a unit.

## 5. Changes by module

### diylc-core

- `org.diylc.simulation`: circuit description, solver, resampling, `ISimulatedComponent`, and the
  check that lists missing data.
- `Project`: `SimulationSettings` (S5).

### diylc-library

- `ISimulatedComponent` on resistors, capacitors, potentiometers, diodes, transistors and op-amps,
  symbols and physical parts alike.
- Potentiometers: position (S4). The symbol and the physical parts already have a value and a taper.
- Device model files (S7).

### diylc-swing

- A plugin with **Analyze > Simulate Circuit**: input, output and supply, knobs and switches, the
  list of missing data, clip selection, Listen, Export WAV and Export for NAM.
- Rendering on a background task with progress and cancel.
- Short dry guitar clips that we have the right to distribute, and a training signal.
- All text in every language file, and an entry in `update.xml`.

## 6. Steps

1. **Listening test.** Compare the circuit and the NAM model by ear, then repeat with a real DI
   recording. Stop here if the result is not convincing.
2. **Schematic pedals.** Solver, interface, diode, JFET, BJT and op-amp models, the panel and Listen.
3. **NAM export.** The WAV pair, the scale factor and the instructions (S9).
4. **Layouts.** The interface on physical parts, and warnings for shorted and unconnected parts.
5. **Tube amps.** Triodes and pentodes with grid current, output transformers, speaker load and supply
   sag. Prototype one complete amp against ngspice before committing to this step.

## 7. Testing

- Solver unit tests against circuits with exact answers (RC filter, divider, diode bias) and against
  stored ngspice output for the three prototype circuits.
- A netlist-to-circuit test for each implementing component, so that a wrong pin order fails.
- A test that every device model row parses and has a source.
- The regression suite after S4 and S5, because they change serialized classes.

## 8. Open questions

- Which device models can be redistributed under the GPL, and which must be fitted from datasheets.
- Whether the solver stays fast and convergent on a complete tube amp.
- Whether "sounds like the real pedal" can be checked against a build with a known schematic.
