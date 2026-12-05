# Sd/SD++ Rust core

This crate is the first isolated Rust migration slice. It provides:

- strict compilation gating: any diagnostic, including a warning, rejects output;
- a safe, bounded Heap with checked pointers, reachability-based collection, and
  collection before reporting capacity exhaustion.

The Android IDE still uses its Kotlin parser/interpreter. This crate is not yet
a complete Sd/SD++ compiler and is not wired into the APK. The old non-C99
export options have been removed until real target-specific code generation is
available.

Run its tests with:

```sh
cargo test
```
