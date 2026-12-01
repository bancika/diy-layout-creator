# Running DIYLC from the command line

DIYLC is a desktop application, but you can also start it from a terminal. You can use this to
open a project directly, or to export a project to PNG or PDF without using the window. Export
mode is handy for scripts, batch conversion and build pipelines.

## Use the launcher, not the jar

Always start DIYLC through a launcher that ships with your download:

| Platform | Launcher |
| --- | --- |
| Windows | `diylc.exe` from the installer, or `run.bat` from the universal zip |
| macOS | the executable inside `DIYLC.app/Contents/MacOS/`, or `run.sh` from the universal zip |
| Linux | `run.sh` |

The launcher sets the memory limits and Java options DIYLC needs. If you run `java -jar diylc.jar`
directly, DIYLC warns you and asks whether to continue before it opens the main window.

The examples below use `./run.sh` for Linux and macOS and `diylc.exe` for Windows. Run them
from the folder that contains the launcher, or put the launcher's full path in front. On Windows
that folder is usually `C:\Program Files\DIYLC`.

**On Windows, `diylc.exe` writes no messages to the Command Prompt.** It runs DIYLC without a
console, so read the log file to see what happened (see *Messages and logs* below). It still
reports the result through its exit code. If you want the messages in the console as well, use
`run.bat` from the universal zip instead. It takes the same arguments and needs Java 21 or newer
on your `PATH`.

## Opening a project

Pass the path of a `.diy` file to open it in the main window.

Linux / macOS:

```bash
./run.sh ~/projects/fuzz-face.diy
```

Windows:

```bat
diylc.exe "C:\Projects\fuzz-face.diy"
```

With no argument, DIYLC opens an empty project. If you turned on the template dialog in
the settings, DIYLC shows it at startup.

## Exporting to PNG or PDF

Linux / macOS:

```bash
./run.sh <input.diy> --export [--force] <output.png|output.pdf>
```

Windows:

```bat
diylc.exe <input.diy> --export [--force] <output.png|output.pdf>
```

- **The input file comes first.** DIYLC always treats the first argument as the project to load.
- **The output file comes last.** It must end in `.png` or `.pdf` (any letter case). DIYLC picks
  the format from that extension.
- **`--export`** turns on export mode. DIYLC shows no splash screen, main window or dialogs. It
  writes the file and exits.
- **`--force`** lets DIYLC overwrite an existing output file. Without it, DIYLC refuses to
  replace a file that already exists.

Flags are not case-sensitive, and `--force` can go anywhere between the input and output. Put
quotes around paths that contain spaces.

### Examples

Export a layout to a PNG image.

Linux / macOS:

```bash
./run.sh ~/projects/fuzz-face.diy --export ~/exports/fuzz-face.png
```

Windows:

```bat
diylc.exe "C:\Projects\fuzz-face.diy" --export "C:\Exports\fuzz-face.png"
```

Export to PDF, replacing the previous export.

Linux / macOS:

```bash
./run.sh ~/projects/fuzz-face.diy --export --force ~/exports/fuzz-face.pdf
```

Windows:

```bat
diylc.exe "C:\Projects\fuzz-face.diy" --export --force "C:\Exports\fuzz-face.pdf"
```

Batch-convert every project in a folder to PNG, next to the original.

Linux / macOS:

```bash
for f in ~/projects/*.diy; do
  ./run.sh "$f" --export --force "${f%.diy}.png"
done
```

Windows, in a `.bat` file:

```bat
for %%f in ("C:\Projects\*.diy") do (
  diylc.exe "%%~ff" --export --force "%%~dpnf.png"
)
```

To type this loop straight into the Command Prompt instead, write `%f` in place of `%%f`.

### What the output looks like

- **PNG** files are rendered at 300 DPI.
- **PDF** files contain the drawing as a single page.
- The export uses the zoom-independent size of the project, so your zoom level does not matter.
  The grid is never included.
- Two view settings from the app carry over: **Outline mode** and **Fade far side** (on by
  default). Change them in the app first if you want the export to look different.

### Exit codes

| Code | Meaning |
| --- | --- |
| `0` | The file was exported. |
| non-zero | Export failed and no file was written. Possible causes: the project could not be opened, no output file was given, the output file exists and `--force` was not used, the extension is not `.png` or `.pdf`, or writing the file failed. The code is `255` on Linux and macOS and `-1` on Windows. |

A project that opens with warnings, for example one saved by a newer version of DIYLC, is still
exported. The warnings are written to the log, and the exit code is `0`.

Check the exit code in scripts.

Linux / macOS:

```bash
./run.sh board.diy --export board.png || echo "Export failed"
```

Windows:

```bat
diylc.exe board.diy --export board.png
if %ERRORLEVEL% neq 0 echo Export failed
```

On Windows, test with `%ERRORLEVEL% neq 0` rather than `if errorlevel 1`. The failure code is
negative, and `if errorlevel 1` does not catch it.

In a `.bat` file, each `diylc.exe` line waits for the export to finish before the next line
runs. When you type a command straight into the Command Prompt, the prompt comes back before
the export is done, because Windows does not wait for windowed programs there. To wait and get
the exit code at the prompt, use `start /wait`. The empty `""` is the window title that `start`
expects first:

```bat
start /wait "" diylc.exe board.diy --export board.png
echo %ERRORLEVEL%
```

### Messages and logs

DIYLC prints progress and errors to the terminal. It also writes them to a new log file for
every run, under `diylc/logs/` in your home folder: `~/diylc/logs/` on Linux and macOS, and
`%USERPROFILE%\diylc\logs\` on Windows. If an export fails, look there first.

## Things to know

- **A display is still required.** Export mode never opens a window, but the export step still
  needs a graphical environment. Windows and macOS always have one. On a Linux server without a
  desktop, run DIYLC under a virtual display such as `xvfb-run ./run.sh ...`.
- **Exporting a project adds it to the Recent Files list** in the app, just as opening it would.
- **Only PNG and PDF are supported from the command line.** For other formats, such as Gerber
  files, a bill of materials or a netlist, use the **File** menu in the app.
