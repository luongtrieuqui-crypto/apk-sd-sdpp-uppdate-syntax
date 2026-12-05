use sdpp_core::{compile_strict, Diagnostic, Heap, HeapError, Severity, Value};

#[test]
fn strict_compilation_rejects_warnings_and_errors() {
    let warning = Diagnostic::new("W301", "unused variable", 2, 4, Severity::Warning);
    let result = compile_strict("generated code", vec![warning.clone()]);
    assert_eq!(result.unwrap_err().diagnostics, vec![warning]);
    let error = Diagnostic::new("E301", "unknown variable", 3, 5, Severity::Error);
    assert_eq!(
        compile_strict("generated code", vec![error.clone()])
            .unwrap_err()
            .diagnostics,
        vec![error]
    );
    assert_eq!(
        compile_strict("generated code", vec![]).unwrap(),
        "generated code"
    );
}

#[test]
fn collector_follows_nested_heap_references() {
    let mut heap = Heap::new(8);
    let reachable = heap.alloc(2, &[]).unwrap();
    let child = heap.alloc(1, &[]).unwrap();
    let garbage = heap.alloc(3, &[]).unwrap();
    heap.write(reachable, Value::Pointer(child)).unwrap();

    let stats = heap.collect(&[Value::Aggregate(vec![Value::Pointer(reachable)])]);

    assert_eq!(stats.blocks_before, 3);
    assert_eq!(stats.blocks_after, 2);
    assert_eq!(stats.slots_reclaimed, 3);
    assert!(heap.read(child).is_ok());
    assert_eq!(heap.read(garbage), Err(HeapError::InvalidPointer));
}

#[test]
fn allocation_collects_unreachable_blocks_before_reporting_capacity() {
    let mut heap = Heap::new(3);
    let rooted = heap.alloc(2, &[]).unwrap();
    let unreachable = heap.alloc(1, &[]).unwrap();

    let next = heap.alloc(1, &[Value::Pointer(rooted)]).unwrap();

    assert_eq!(heap.live_slots(), 3);
    assert!(heap.read(next).is_ok());
    assert_eq!(heap.read(unreachable), Err(HeapError::InvalidPointer));
}

#[test]
fn heap_rejects_invalid_frees_and_out_of_bounds_access() {
    let mut heap = Heap::new(4);
    let pointer = heap.alloc(2, &[]).unwrap();
    let interior = heap.pointer_add(pointer, 1).unwrap();

    assert_eq!(heap.free(interior), Err(HeapError::InteriorPointerFree));
    assert_eq!(
        heap.pointer_add(pointer, 2),
        Err(HeapError::OffsetOutOfBounds)
    );
    assert_eq!(heap.free(pointer), Ok(2));
    assert_eq!(heap.free(pointer), Err(HeapError::InvalidPointer));
}
