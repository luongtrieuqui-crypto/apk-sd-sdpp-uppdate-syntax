# Sd IDE for Windows

The desktop application shares the Sd/Sd++ parser, interpreter, diagnostic
engine, curriculum examples, and SdM/SdM-E assemblers and virtual machines
with the Android app. It is a standalone JVM desktop program, not an Android
APK wrapped in an emulator.

## Included desktop tools

- Multi-file project explorer, editor tabs, line numbers, syntax highlighting,
  unsaved-change markers, and project entry selection.
- Sd/Sd++ syntax checks, interpreter execution, stdin, breakpoints, step and
  continue debugging, call stack, variables, virtual Heap, and register views.
- Separate bounded SdM and SdM-E assembly/run support for `.sdm` and `.sdme`.
- Bundled curriculum samples from the Android project.
- Searchable command palette and persisted, configurable keyboard shortcuts.
- Integrated Windows command terminal and local Git status, diff, history,
  stage-all (with confirmation), and staged commit actions.
- C99 export and native executable build via an installed `clang` or
  MinGW-w64 `gcc` toolchain.

The native C build is a real external compiler invocation. It does not silently
substitute the limited raw CPU-byte inspection backend when no C compiler is
installed. Install LLVM/Clang or MinGW-w64 separately and ensure its `bin`
directory is on `PATH`. Git is also an external prerequisite for Git actions.

## Run and test

Requires JDK 17 and Gradle 9.3.1 or later:

```powershell
gradle test
gradle installDist
```

The standalone Gradle settings let these commands run without the Android SDK.
To build the Windows setup EXE and self-contained portable ZIP, run on Windows
10/11 x64:

```powershell
gradle packageWindows
```

The Windows packaging task uses `jpackage`; the EXE installer requires the
WiX Toolset available on `PATH`. The repository's Windows workflow runs the
tests and packaging and uploads both files as downloadable workflow artifacts.
The installer registers `.sd`, `.sdpp`, `.sdall`, `.sdm`, and `.sdme` file
associations, includes the app icon and Java runtime. The portable ZIP
contains the application image and runtime without installing the application.

The installer and portable image are unsigned. They are installable, but
Windows may display a SmartScreen/unrecognized-publisher warning. A trusted
publisher signature requires the publisher's own code-signing certificate;
no certificate or signing secret is included in this repository.
