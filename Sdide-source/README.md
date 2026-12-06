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

The Android IDE includes an Sd / Sd++ interpreter, strict syntax and semantic
diagnostics, step debugging, and an `sdc -S` transpiler that displays generated C99 source.
The C99 output is source code and is not compiled into an executable by the
transpiler. A separate limited backend emits raw CPU instruction bytes for a
standalone integer-returning `main`; the app does not load those bytes. The
project does not bundle Rust, Go, Lua, assembly, Kotlin, or C++ compiler backends.
Any compiler diagnostic, including a warning, blocks output and execution.

The editor offers keyword and built-in completion while typing, plus insertion
templates for common Sd / Sd++ constructs.

Version 7 adds custom simulated registers named `name_xN` (for example
`work_x1`) and `0Namex` (for example `0Workx`) alongside `0Ax`–`0Dx`.
Register load/nullify blocks support up to
256 entries, and the debugger shows registers in a scrollable two-column grid.
Use **Tạo thanh ghi** in the debugger to insert a load statement at the editor
cursor. These are virtual interpreter registers, not physical CPU registers.
The generated C backend uses a dynamic register bank for the same names.

The console now includes an interactive stdin field while a program is running.
It focuses when the program waits for input, supports Enter/Send and Up/Down
history, and stays visible above the keyboard so input does not cover the
workbench.

Version 8 adds **Máy SdM v11**, an isolated assembler and bounded simulator for
the book's 32-bit SdM machine (chapters 24–30). It supports the documented
registers and word memory, instruction encoding, labels, `dd`, memory access,
branches, stack calls, and output. Use the overflow menu to open the SdM
editor, modify the sample, and assemble/run it. This is a virtual-machine
simulation; it neither generates nor executes native code on the phone.

The searchable book catalog now lists chapters 1–41 and labels implementation
status. Workspace and ZIP projects accept `.sdm` and `.sdme`; pressing **Chạy**
on either machine source uses its own assembler and bounded virtual machine.
SdM-E implements chapters 31–32 as a separate 16-bit ISA simulator with
relative branches, 16-bit words, `lh`, stack calls, output, and modeled
instruction cycles. A sample exercises its loop syntax and links back to SdM
control flow in chapters 27–28. Sd++ v11 Chapters 34–38 run in the interpreter,
with curriculum samples for repeat, `nclean`, `int(n)`, `ids.res`,
`ids.forceTransfer`, strict/lenient behavior, `const`, `ids.assert`, `enum`,
and `ids.match`. C99 export reports unsupported constructs rather than
emitting incomplete code. Chapter 39 has an early Native IR mapping but no
hardware backend; Chapter 33's Verilog/RTL toolchain and Chapter 40's
JSON/fuzzing toolchain are not implemented. Module visibility and generic
functions remain specification-only. The sample library is curated and does
not yet include every code listing in both textbooks.

## Foreign-language blocks and typed exports

Foreign blocks are top-level declarations. The opening and closing directives
must each occupy their own line and match exactly:

```text
%C
// sd export: int add(int left, int right)
int64_t add(int64_t left, int64_t right) { return left + right; }
%endC

%Java
// sd export: int add(int left, int right)
public static long add(long left, long right) { return left + right; }
%endJava

sta(main){
  iid: ref* C.add(20 ' 22) ed
}
```

`%language C` and `%language Java` can be used instead of the short `%C` and
`%Java` tags; close either generic block with `%endlanguage`. The original
language-specific closing tags remain supported.

`// sd export:` is an explicit, language-neutral ABI declaration written as a
valid C/Java line comment. Export signatures support `int`, `float`, `bool`,
`str`, and `void` returns; parameters support the first four. Their C/Java
types are respectively `int64_t`/`long`, `double`/`double`,
`bool`/`boolean`, and `const char*`/`String`. Calls must be qualified
(`C.add(...)` or `Java.add(...)`); unqualified names never resolve to an
external export. Duplicate exports in the same language, duplicate parameter
names, collisions with C/Sd functions, and mismatched or nested block markers
are rejected. An identically named C and Java export is allowed because its
call-site language is explicit. `%` remains the Sd remainder operator outside
standalone block-marker lines, and Sd comments are checked before recognizing
markers.

The C99 exporter includes C blocks and emits qualified `C` calls as normal C
function calls. `Java` blocks are exposed as a separate generated
`SdForeignJava.java` source file in the source viewer; Java calls are not yet
bridged into C, and neither foreign language executes in the app interpreter.
Attempting to run an exported foreign call reports E502 rather than silently
skipping it. Java/JNI integration, imported-library foreign blocks, and
toolchain compilation remain future work; the current feature type-checks
interfaces and generates source, not a runnable mixed-language APK.

Chapter 41, **Dùng mã C và Java trong Sd/Sd++**, is available in the in-app
curriculum with a sample project. Load it and generate C99 to see how C exports
are included and how same-named C/Java exports remain unambiguous through
`C.` and `Java.` qualifiers. The sample intentionally calls only C: Java source
is generated separately, and neither language runs in the app interpreter.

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
remains a separate disassembly format, and its executable VM is not implemented.
The SdM Studio described below is a separate educational virtual machine.

The simulated Heap supports `mem.collect()`, which scans active variables,
registers, aggregates, and reachable Heap blocks before reclaiming unreachable
blocks. Allocation pressure invokes the same collector before returning an
out-of-memory diagnostic. The collector never accesses memory outside the
SD/SD++ runtime.
The C99 exporter currently refuses programs using `mem.collect()` rather than
emit code with different memory semantics; the interpreter still supports them.

The separate Rust crate in `sd-core/` provides strict diagnostic gating and a
bounded safe Heap implementation as an incremental migration foundation. It is
not yet wired into the Android app or a complete Rust compiler. Run
`cargo test --manifest-path sd-core/Cargo.toml` to validate it.

## Windows desktop IDE

`desktop/` is a standalone JVM desktop application and shares the platform
independent engine sources with Android. It can be built and tested without an
Android SDK. Read [`desktop/README.md`](./desktop/README.md) for Windows
installer, portable ZIP, file association, Git, terminal, and C toolchain
details. The Windows installer is unsigned until a publisher code-signing
certificate is configured.
