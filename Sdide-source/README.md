<div align="center">
<img width="1200" height="475" alt="GHBanner" src="https://ai.google.dev/static/site-assets/images/share-ais-513315318.png" />
</div>

# Run and deploy your AI Studio app

This contains everything you need to run your app locally.

View your app in AI Studio: https://ai.studio/apps/c14a841b-f9e8-4421-9a4f-2940778d0983

## Run Locally

**Prerequisites:**  [Android Studio](https://developer.android.com/studio)


1. Open Android Studio
2. Select **Open** and choose the directory containing this project
3. Allow Android Studio to fix any incompatibilities as it imports the project.
4. Create a file named `.env` in the project directory and set `GEMINI_API_KEY` in that file to your Gemini API key (see `.env.example` for an example)
5. Remove this line from the app's `build.gradle.kts` file: `signingConfig = signingConfigs.getByName("debugConfig")`
6. Run the app on an emulator or physical device
7. If you have already published your app in AI Studio, please [request upload key reset](https://support.google.com/googleplay/android-developer/answer/9842756#zippy=%2Crequest-an-upload-key-reset) in Google Play Console.

## Sd / Sd++ capabilities

The Android IDE includes an Sd / Sd++ interpreter, syntax and semantic diagnostics,
step debugging, and an `sdc -S` transpiler that displays generated C99 source.
The C99 output is source code and is not compiled into an executable by the
transpiler. A separate limited backend emits raw CPU instruction bytes for a
standalone integer-returning `main`; the app does not load those bytes. The
project does not bundle Rust, Go, Lua, assembly, Kotlin, or C++ compiler backends.

The editor offers keyword and built-in completion while typing, plus insertion
templates for common Sd / Sd++ constructs.

## Editor and tool layout

The editor indents new lines to match the current block, and adds one level of
indentation after `{`. On compact screens the workbench yields space to the
on-screen keyboard and can be reopened from its toolbar after hiding the
keyboard. Less frequently used tools are grouped in the overflow menu, and
compiler/export dialogs are independently scrollable.
Find/replace operates on the active file with literal matching, optional
case-sensitivity, next-match navigation, single replacement, and replace-all.
The editor can also jump directly to a validated line number.

Projects can be imported from and exported to ZIP archives. Imports are
validated before replacing the current workspace, limited in size, and staged
with rollback/recovery so a bad archive does not overwrite the current project.

The hybrid workflow keeps normal Sd/Sd++ execution in the in-app interpreter
and can also emit raw CPU instruction bytes for ARM64, ARMv7, x86-64, and x86.
The current native backend is intentionally limited to a `main` that returns a
constant integer expression. The raw function bytes are shown for inspection
or export; the APK does not load or execute generated native code. Native IR
remains a separate disassembly format, and an executable bytecode VM is not
implemented yet.
