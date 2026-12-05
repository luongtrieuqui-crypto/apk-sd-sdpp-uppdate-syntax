#![deny(warnings)]
#![forbid(unsafe_code)]

mod diagnostics;
mod heap;

pub use diagnostics::{compile_strict, CompileFailure, Diagnostic, Severity};
pub use heap::{CollectionStats, Heap, HeapError, HeapPointer, Value};
