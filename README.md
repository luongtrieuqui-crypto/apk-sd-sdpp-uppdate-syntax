# Sd / Sd++ Android IDE

The original APK is preserved as `SD-SDPP-Fix-20261120-Android.apk`.
The Android Studio source project is in [`Sdide-source/`](./Sdide-source/).

The IDE provides an Sd / Sd++ interpreter, diagnostics, step debugging, syntax
templates, contextual keyword/built-in completion, and an `sdc -S` C99 source
transpiler. A limited native backend also emits raw CPU instruction bytes for
ARM64, ARMv7, x86-64, and x86 when a standalone `main` returns a constant
integer expression. This output is not an ELF executable and is not loaded by
the APK; normal program execution continues through the in-app interpreter.
The C99 transpiler output is source code, and native code-generation backends
for Rust, Go, Lua, assembly, Kotlin, or C++ are not included.

The APK also includes `Project Mini` from `Project_Mini.zip`. Its C module bus
is compiled with the Android NDK and exposed through JNI. The app toolbar has
a `Project Mini` button that runs the module demo, sends a Draft-to-Document
message, tests a rejected Run-to-Draft message, and broadcasts Run events.
The native library is packaged for arm64-v8a, armeabi-v7a, x86, and x86_64.
The editor also includes automatic indentation, literal find/replace in the
active file, and validated line navigation.

## Source backend status

Version 3.0 adds source/export targets for C99, Rust, Go, Lua, Assembly,
Kotlin, and C++. These targets emit source or an intermediate representation
for external toolchains. They do not bundle Android/desktop compilers for every
language and do not claim to produce executable machine code for them inside
the APK.

## Ecosystem v4

The IDE now provides a searchable library/reference catalog for I/O, math,
strings, memory, files, system, arrays, JSON, drawing, and Project Mini.
Runtime implementations include math/geometry, string transforms, array
operations, JSON normalization, file bridge operations, random/platform data,
and memory helpers. The debugger exposes call frames, locals/globals, heap
blocks, registers, breakpoints, step-in, step-over, continue, stop, and live
diagnostics. Generated backend source remains an export feature; native
machine code for every external language is not bundled.

## Sd/Sd++ self-hosting v5

Version 5 compiles the Sd/Sd++ AST directly into a native-style instruction
module and disassembly wordcode. This path does not depend on C99 as an
intermediate format. The IDE includes the complete 23-chapter book catalog and
workspace packages for I/O, math, strings, memory, files, system, arrays,
JSON, drawing, and Project Mini. Native IR is displayed with every function,
statement, branch, loop, register, Heap, and scope operation represented.

## Sd/Sd++ Studio v6

Version 6 (`6.0-sd-studio`) adds validated ZIP project import/export, active-file
find and replace, and line navigation. The debug APK builds for arm64-v8a,
armeabi-v7a, x86, and x86_64. Raw CPU bytes remain a limited inspection/export
feature; normal Sd/Sd++ programs run in the in-app interpreter.

To build a debug APK, use Gradle with Android SDK API 36.1 installed:

```sh
gradle -p Sdide-source :app:assembleDebug
```
