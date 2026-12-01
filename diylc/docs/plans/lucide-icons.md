# Lucide Icons

Menu, toolbar and dialog icons are [Lucide](https://lucide.dev) icons, vendored as SVG into the jar
so the application stays fully offline, and painted as vectors so they are sharp at any display
scale.

Status: done on branch `lucide-icons`. Core, library and swing tests pass. Not yet checked by eye in
the running application (section 4).

## 1. How it works

- `org.diylc.utils.IconLoader` is the only icon enum. A constant whose value has no extension is a
  Lucide icon, named after it in the PascalCase Lucide uses for its own exports (`grid-2x2-x` is
  `Grid2x2X`); any other constant is a raster image in `/diylc-swing-images/`.
- The SVGs live in `diylc-swing/src/main/resources/diylc-swing-icons/` with Lucide's `LICENSE`.
  `fetch-lucide-icons.sh` reads the names from `IconLoader`, downloads them from
  `lucide-static@1.80.0` and removes icons no longer used. Re-run it after adding a Lucide constant;
  bump its `VERSION` only deliberately, since Lucide renames and drops icons between releases
  (`alert-triangle` became `triangle-exclamation-point`).
- `SvgIcon` loads an SVG through the vendored svgSalamander 1.1.2.4, which needs two workarounds,
  both applied when the SVG text is read:
  - `currentColor` is not supported (the icon paints nothing), so it is replaced with the icon
    colour, `#333333`.
  - Compact arc flags (`a3 2.5 0 016 0`) are not parsed, so path data is rewritten with every
    argument separated. Without this five of the 105 icons fail to load and others could parse
    into the wrong shape.
- `SvgIcon` extends `ImageIcon` because look-and-feels derive the disabled appearance only from an
  `ImageIcon`; for any other `Icon` the Aqua look and feel returns none, so a disabled label would
  lose its icon. It keeps a 1x/2x rendering for that and for `getImage()` (window icons), and
  paints the vector itself.
- `getIcon()` is 16 px; `getIcon(int size)` gives other sizes. Callers whose old image was not
  16 px pass its size so layouts are unchanged: `Brain` 48 (AI analysis dialog), `Package` 32
  (toolbox), `CircleQuestionMark` 32 (`InfoDialog`), `CloudDownload` and `CloudUpload` 32 (cloud
  results), `ImageOff` 192 (missing cloud thumbnail), `TextSearch` 14 (inside the search field).
  Icons are parsed once per constant and size, lazily.
- The core module no longer has an icon loader. The Schaller logo drawn by `SchallerMegaSwitch` is
  in `diylc-library-images`.
- `IconLoaderTest` loads every constant, paints one icon to check `currentColor` is handled, and
  checks the arc-flag rewrite.

## 2. Raster images kept

Window and installer icons (`IconSmall`, `IconMedium`, `IconLarge`, `icons/`), the six splash
images, the animated `Spinning` GIF, `CloudBg` (the cloud browser background) and `CloudDelete`,
`CloudEdit`, `CloudWait` (cloud features left alone for now). Flags and the component toolbox icons
(drawn by `drawIcon()`) are unaffected.

`Patreon` is the one non-Lucide SVG: Lucide has no brand icons, so the Patreon logo from Wikimedia
Commons (public domain, trademarked) is `diylc-swing-images/patreon.svg` in its own colours.
`IconLoader` paints any value ending in `.svg` as a vector from `/diylc-swing-images/`; the fetch
script only picks up extensionless values, so it leaves this file alone.

The vendored `lib/app-framework-1.0.jar` and `lib/swing-framework-1.1.jar` carry their own raster
icons. Two are replaced from the DIYLC side:

- The status bar update lightbulb: `StatusBar`'s `UpdateLabel` subclass overrides `setIcon` and
  swaps the framework's `lightbulb_on.png` / `lightbulb_off.png` (recognised by the `ImageIcon`
  description) for `Lightbulb` / `LightbulbOff`.
- Undo and Redo in the Edit menu: `EditMenuPlugin` sets `Undo2` / `Redo2` on the framework's
  actions, which assign their icon only once, in the constructor.

Two are still the framework's, because they sit in private fields with no way to set them: the
canvas corner button in `RulerScrollPane` (`move_small.png`) and the warning shown by
`DoubleTextField` / `DoubleArrayTextField` in measure editors (`warning.png`). Replacing them means
updating the framework jars.

The look and feel's own tree folder icons are replaced too: `TreePanel`'s `ComponentCellRenderer`
gives category nodes `Folder` when collapsed and `FolderOpen` when expanded.

## 3. Renames

Every caller was renamed. Constants that ended up on the same icon were merged:

| New constant | Replaces |
| --- | --- |
| `AlignStartVertical` | `AlignDistribute`, `AlignLeft` |
| `Blocks` | `ApplicationEdit`, `Node` |
| `Brain` | `Brain`, `BrainBig` (48 px) |
| `ChartSpline` | `Loadline`, `LoadlineAdd` |
| `CircleQuestionMark` | `Faq`, `Help` |
| `CloudUpload` | `CloudUp`, `CloudUpload` |
| `Globe` | `Earth`, `Web` |
| `Magnet` | `GraphEdgeDirected` (Config > Snap submenu), `SnapToComponents` |
| `Package` | `Component`, `ComponentLarge` (32 px) |
| `Spline` | `FlexibleLeads`, `TraceMask` |
| `Trash` | `Delete`, `Garbage` |

`StarBlue`/`StarGrey` became `Star`/`StarOff` and `PinGreen`/`PinGrey` became `Pin`/`PinOff`, so no
state depends on colour. Full mapping, for merging other branches that still use the old names:

| Old constant | Old loader | Lucide | New constant |
| --- | --- | --- | --- |
| `About` | swing | `info` | `Info` |
| `AlignBottom` | swing | `align-end-horizontal` | `AlignEndHorizontal` |
| `AlignCenterHorizontal` | swing | `align-center-vertical` | `AlignCenterVertical` |
| `AlignCenterVertical` | swing | `align-center-horizontal` | `AlignCenterHorizontal` |
| `AlignDistribute` | swing | `align-start-vertical` | `AlignStartVertical` |
| `AlignLeft` | swing | `align-start-vertical` | `AlignStartVertical` |
| `AlignRight` | swing | `align-end-vertical` | `AlignEndVertical` |
| `AlignTop` | swing | `align-start-horizontal` | `AlignStartHorizontal` |
| `ApplicationEdit` | swing | `blocks` | `Blocks` |
| `Back` | swing | `send-to-back` | `SendToBack` |
| `Barcode` | swing | `barcode` | `Barcode` |
| `BOM` | swing | `clipboard-list` | `ClipboardList` |
| `Brain` | swing | `brain` | `Brain` |
| `BrainBig` | swing | `brain` | `Brain` |
| `BranchAdd` | swing | `git-branch-plus` | `GitBranchPlus` |
| `BriefcaseAdd` | swing | `layers-plus` | `LayersPlus` |
| `BriefcaseInto` | swing | `layer-arrow-down` | `LayerArrowDown` |
| `Bug` | swing | `bug` | `Bug` |
| `Cloud` | swing | `cloud` | `Cloud` |
| `CloudDownload` | swing | `cloud-download` | `CloudDownload` |
| `CloudGear` | swing | `cloud-cog` | `CloudCog` |
| `CloudUp` | swing | `cloud-upload` | `CloudUpload` |
| `CloudUpload` | swing | `cloud-upload` | `CloudUpload` |
| `CoffeebeanEdit` | swing | `puzzle` | `Puzzle` |
| `Component` | swing | `package` | `Package` |
| `ComponentAdd` | swing | `package-plus` | `PackagePlus` |
| `ComponentLarge` | swing | `package` | `Package` |
| `Copy` | swing | `copy` | `Copy` |
| `CSV` | core | `file-spreadsheet` | `FileSpreadsheet` |
| `Cut` | swing | `scissors` | `Scissors` |
| `Dashboard` | swing | `gauge` | `Gauge` |
| `DataFind` | swing | `file-search` | `FileSearch` |
| `Decimal` | swing | `decimals-arrow-right` | `DecimalsArrowRight` |
| `Delete` | swing | `trash` | `Trash` |
| `DiskBlue` | swing | `save` | `Save` |
| `DistributeCentersHorizontal` | swing | `align-horizontal-distribute-center` | `AlignHorizontalDistributeCenter` |
| `DistributeCentersVertical` | swing | `align-vertical-distribute-center` | `AlignVerticalDistributeCenter` |
| `DistributeSpacingHorizontal` | swing | `align-horizontal-space-between` | `AlignHorizontalSpaceBetween` |
| `DistributeSpacingVertical` | swing | `align-vertical-space-between` | `AlignVerticalSpaceBetween` |
| `DocumentEdit` | swing | `file-pen` | `FilePen` |
| `DocumentInfo` | swing | `notebook-text` | `NotebookText` |
| `DocumentPlain` | swing | `file` | `File` |
| `DocumentsGear` | swing | `file-cog` | `FileCog` |
| `DocumentX2` | swing | `factory` | `Factory` |
| `Donate` | swing | `hand-heart` | `HandHeart` |
| `Download` | swing | `download` | `Download` |
| `Earth` | swing | `globe` | `Globe` |
| `EditComponent` | swing | `square-pen` | `SquarePen` |
| `ElementInto` | swing | `import` | `Import` |
| `Elements` | swing | `graph-path` | `GraphPath` |
| `ElementsSelection` | swing | `square-dashed-mouse-pointer` | `SquareDashedMousePointer` |
| `Excel` | core | `sheet` | `Sheet` |
| `Exit` | swing | `log-out` | `LogOut` |
| `Eye` | swing | `eye` | `Eye` |
| `Faq` | swing | `circle-question-mark` | `CircleQuestionMark` |
| `Find` | swing | `search` | `Search` |
| `FitToSize` | swing | `move` | `Move` |
| `FlexibleLeads` | swing | `spline` | `Spline` |
| `FlipHorizontal` | swing | `square-axis-dashed-vertical` | `SquareAxisDashedVertical` |
| `FlipVertical` | swing | `square-axis-dashed-horizontal` | `SquareAxisDashedHorizontal` |
| `FolderOut` | swing | `folder-open` | `FolderOpen` |
| `FolderPreferences` | swing | `folder-cog` | `FolderCog` |
| `Front` | swing | `bring-to-front` | `BringToFront` |
| `Garbage` | swing | `trash` | `Trash` |
| `GraphEdgeDirected` | swing | `magnet` | `Magnet` |
| `GraphNodes` | swing | `unlink` | `Unlink` |
| `Group` | swing | `group` | `Group` |
| `Hammer` | swing | `hammer` | `Hammer` |
| `Help` | swing | `circle-question-mark` | `CircleQuestionMark` |
| `History` | swing | `rotate-ccw-clock` | `RotateCcwClock` |
| `HTML` | core | `file-code` | `FileCode` |
| `IdCard` | swing | `id-card` | `IdCard` |
| `IdCardAdd` | swing | `user-plus` | `UserPlus` |
| `IdCardEdit` | swing | `user-pen` | `UserPen` |
| `Image` | swing+core | `image` | `Image` |
| `ImportNetlist` | swing | `graph-star` | `GraphStar` |
| `KeyEdit` | swing | `key-round` | `KeyRound` |
| `LaserPointer` | swing | `flashlight` | `Flashlight` |
| `Loadline` | swing | `chart-spline` | `ChartSpline` |
| `LoadlineAdd` | swing | `chart-spline` | `ChartSpline` |
| `Lock` | swing | `lock` | `Lock` |
| `MagicWand` | swing | `wand-sparkles` | `WandSparkles` |
| `Manual` | swing | `book-open-text` | `BookOpenText` |
| `Megaphone` | swing | `megaphone` | `Megaphone` |
| `Messages` | swing | `messages-square` | `MessagesSquare` |
| `MissingImage` | swing | `image-off` | `ImageOff` |
| `Node` | swing | `blocks` | `Blocks` |
| `Paste` | swing | `clipboard-paste` | `ClipboardPaste` |
| `PDF` | swing | `file-text` | `FileText` |
| `Pens` | swing | `palette` | `Palette` |
| `PinGreen` | swing | `pin` | `Pin` |
| `PinGrey` | swing | `pin-off` | `PinOff` |
| `Print` | swing | `printer` | `Printer` |
| `Project` | swing | `box` | `Box` |
| `RotateCCW` | swing | `rotate-ccw` | `RotateCcw` |
| `RotateCW` | swing | `rotate-cw` | `RotateCw` |
| `ScrollInformation` | swing | `scroll-text` | `ScrollText` |
| `SearchBox` | swing | `text-search` | `TextSearch` |
| `Selection` | swing | `mouse-pointer-2` | `MousePointer2` |
| `Silkscreen` | swing | `whole-word` | `WholeWord` |
| `Size` | swing | `ruler-dimension-line` | `RulerDimensionLine` |
| `SnapToComponents` | swing | `magnet` | `Magnet` |
| `SnapToGrid` | swing | `grid-3x3` | `Grid3x3` |
| `SnapToNone` | swing | `grid-2x2-x` | `Grid2x2X` |
| `Sort` | swing | `arrow-up-down` | `ArrowUpDown` |
| `StarBlue` | swing | `star` | `Star` |
| `StarGrey` | swing | `star-off` | `StarOff` |
| `Tables` | swing | `table` | `Table` |
| `TapeMeasure` | swing | `ruler` | `Ruler` |
| `TraceMask` | swing | `spline` | `Spline` |
| `TraceProximity` | swing | `gap-horizontal` | `GapHorizontal` |
| `Ungroup` | swing | `ungroup` | `Ungroup` |
| `Unlock` | swing | `lock-open` | `LockOpen` |
| `User` | swing | `user` | `User` |
| `Warning` | swing | `triangle-exclamation-point` | `TriangleExclamationPoint` |
| `Web` | swing | `globe` | `Globe` |

## 4. Next steps

1. Run the application and look at every menu, the action bar, the toolbox, the tree, the cloud
   browser and the Align/Distribute toolbar at 1x and 2x, including disabled items. The regression
   suite does not cover icons.
2. Confirm the icon colour and the stroke width (Lucide's default 2 is used).
3. Watch the merges that put one icon twice in the same place: `AlignStartVertical` (Align submenu
   and Align Left) and `CircleQuestionMark` (FAQ and Help, both in the Help menu).
4. Optional: replace the `Spinning` GIF with a rotating `loader-circle`, and the cloud raster icons.
