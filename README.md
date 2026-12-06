# Sd / Sd++ Android IDE

The original APK is preserved as `SD-SDPP-Fix-20261120-Android.apk`.
The Android Studio source project is in [`Sdide-source/`](./Sdide-source/).

The IDE provides an Sd / Sd++ interpreter, strict diagnostics, step debugging,
syntax templates, contextual keyword/built-in completion, and an `sdc -S` C99
source transpiler. A limited native backend also emits raw CPU instruction bytes for
ARM64, ARMv7, x86-64, and x86 when a standalone `main` returns a constant
integer expression. This output is not an ELF executable and is not loaded by
the APK; normal program execution continues through the in-app interpreter.
The C99 transpiler output is source code. The app does not claim to generate
Rust, Go, Lua, assembly, Kotlin, or C++ programs. The separate Rust core under
`Sdide-source/sd-core` currently provides strict diagnostic gating and safe
Heap/collector primitives; it is not yet integrated into the Android runtime.

The APK also includes `Project Mini` from `Project_Mini.zip`. Its C module bus
is compiled with the Android NDK and exposed through JNI. The app toolbar has
a `Project Mini` button that runs the module demo, sends a Draft-to-Document
message, tests a rejected Run-to-Draft message, and broadcasts Run events.
The native library is packaged for arm64-v8a, armeabi-v7a, x86, and x86_64.
The editor also includes automatic indentation, literal find/replace in the
active file, and validated line navigation.

## Windows desktop

The separate desktop app reuses the Sd/Sd++ parser, interpreter, diagnostics,
curriculum examples, and SdM/SdM-E virtual machines. It provides a multi-file
project explorer and editor, command palette, configurable shortcuts, debugger,
project samples, an integrated command terminal, Git status/diff/history/stage/
commit actions, and a C99-to-native build action using an installed Clang or
MinGW-w64 GCC toolchain. Windows setup and portable packages are produced by
the [Windows build workflow](.github/workflows/build-windows.yml) on a Windows
runner; the package includes its Java runtime and registers `.sd`, `.sdpp`,
`.sdall`, `.sdm`, and `.sdme` files.

The installer is currently unsigned because no publisher code-signing
certificate was supplied. Windows SmartScreen may therefore show an
unrecognized-publisher warning. See [`Sdide-source/desktop/README.md`](./Sdide-source/desktop/README.md)
for build and toolchain details.

## Compiler and source export status

Only C99 is currently exported from the Android IDE. The previous Rust, Go,
Lua, Assembly, Kotlin, and C++ options only wrapped C99 text and have been
removed rather than presented as translations. The Rust core is being migrated
incrementally; validate its standalone primitives with
`cargo test --manifest-path Sdide-source/sd-core/Cargo.toml`.

## Ecosystem v4

The IDE now provides a searchable library/reference catalog for I/O, math,
strings, memory, files, system, arrays, JSON, drawing, and Project Mini.
Runtime implementations include math/geometry, string transforms, array
operations, JSON normalization, file bridge operations, random/platform data,
and memory helpers. The debugger exposes call frames, locals/globals, heap
blocks, registers, breakpoints, step-in, step-over, continue, stop, and live
diagnostics. Only the C99 exporter is currently exposed; native machine code for external
languages is not bundled.

## Sd/Sd++ self-hosting v5

Version 5 compiles the Sd/Sd++ AST directly into a native-style instruction
module and disassembly wordcode. This path does not depend on C99 as an
intermediate format. The IDE includes the searchable v11 book catalog and
workspace packages for I/O, math, strings, memory, files, system, arrays,
JSON, drawing, and Project Mini. Native IR is displayed with every function,
statement, branch, loop, register, Heap, and scope operation represented.

## Sd/Sd++ Studio v6

Version 6 (`6.0-sd-studio`) adds validated ZIP project import/export, active-file
find and replace, and line navigation. The debug APK builds for arm64-v8a,
armeabi-v7a, x86, and x86_64. Raw CPU bytes remain a limited inspection/export
feature; normal Sd/Sd++ programs run in the in-app interpreter.

## Sd/Sd++ Studio v7

The Android IDE supports user-defined simulated registers such as `work_x1`
and `0Workx`, alongside the built-in `0Ax`–`0Dx` registers. The debugger displays registers
in a scrollable grid, and its create-register action inserts a register load
at the editor cursor. Register blocks can contain up to 256 entries. These
registers are virtual and do not access the device CPU.

The workbench console accepts interactive stdin while a program runs, focuses
on prompts, supports input history, and remains accessible with the keyboard
open. The C99 transpiler uses dynamic register storage for custom names; normal
program execution continues in the interpreter.

Compilation rejects every diagnostic, including warnings. The simulated Heap
supports `mem.collect()` and automatically scans/reclaims unreachable blocks
before reporting an allocation limit. The book catalog documents decentralization,
automatic memory, and the project's strict/safe design principles.
The C99 exporter refuses programs using `mem.collect()` until it can preserve
the interpreter's collection semantics; those programs remain runnable in the
interpreter.

## Sd/Sd++ v11 and SdM Studio v8

The searchable curriculum now lists chapters 1–41 from the v11 book and marks
which material is executable in the app. **Máy SdM v11** in the overflow menu
provides a separate assembler and bounded 32-bit virtual-machine simulator for
chapters 24–30: eight registers, 65,536 word-addressed memory cells, labels,
data, branches, arithmetic/logic, stack calls, and printed output. The simulator
does not execute device-native code.

The IDE also recognizes `.sdm` and `.sdme` source files in workspaces and ZIP
projects and routes **Chạy** to the matching machine. Chapters 31–32 have a
separate 16-bit SdM-E assembler and bounded simulator: 4,096 words, relative
branches, 16-bit wraparound, `lh`, stack calls, output, and modeled 2/3-cycle
instruction costs. A runnable SdM-E loop sample links these chapters back to
the SdM control-flow chapters. Sd++ v11 Chapters 34–38 run in the interpreter,
with curriculum samples for `ids.repeat`, `nclean`, bounded `int(n)`,
`ids.forceTransfer`, `ids.res`, `ok`, `errcode`, `code('A')`/`char(n)`,
strict/lenient rules, `const`, `ids.assert`, `enum`, and `ids.match`. C99 export
reports unsupported constructs instead of emitting incomplete code. Chapter
39 is available as an early Native IR mapping, not executable hardware code;
Chapter 33's Verilog/RTL toolchain and Chapter 40's JSON/fuzzing toolchain
remain unimplemented. Module visibility and generic functions from Chapter 38
remain explicitly specification-only. The sample library is curated and
runnable; it does not yet contain every code listing in both textbooks. The
book's described `sdc` self-hosting compiler is also not included.

Chapter 41, **Dùng mã C và Java trong Sd/Sd++**, includes an in-app sample
showing matched `%C`/`%Java` blocks, typed exports, and language-qualified
calls. Load the sample from the curriculum and generate C99 to inspect the
result; the interpreter does not execute foreign-language calls.

Version 9 supports isolated `%C ... %endC` and `%Java ... %endJava` source
blocks with typed `// sd export:` signatures. The equivalent generic form is
`%language C` or `%language Java`, closed by `%endlanguage`; the older forms
remain supported. C exports can be called from Sd and included in generated
C99; Java blocks are emitted separately as `SdForeignJava.java`. The app
interpreter does not execute foreign calls (E502), and Java/JNI runtime
bridging is not yet implemented.

To build a debug APK, use Gradle with Android SDK API 36.1 installed:

```sh
gradle -p Sdide-source :app:assembleDebug
```
