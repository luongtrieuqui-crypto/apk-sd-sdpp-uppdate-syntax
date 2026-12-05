use std::collections::{HashMap, HashSet};

#[derive(Clone, Copy, Debug, Eq, Hash, PartialEq)]
pub struct HeapPointer {
    block_id: u64,
    offset: usize,
}

impl HeapPointer {
    pub fn offset(self) -> usize {
        self.offset
    }
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub enum Value {
    Integer(i64),
    Pointer(HeapPointer),
    Aggregate(Vec<Value>),
}

#[derive(Clone, Copy, Debug, Default, Eq, PartialEq)]
pub struct CollectionStats {
    pub blocks_before: usize,
    pub blocks_after: usize,
    pub slots_reclaimed: usize,
}

#[derive(Clone, Debug, Eq, PartialEq)]
pub enum HeapError {
    ZeroSizedAllocation,
    CapacityExceeded { requested: usize, limit: usize },
    InvalidPointer,
    OffsetOutOfBounds,
    InteriorPointerFree,
    BlockIdExhausted,
}

#[derive(Debug)]
pub struct Heap {
    limit: usize,
    live_slots: usize,
    next_block_id: u64,
    blocks: HashMap<u64, Vec<Value>>,
}

impl Heap {
    pub fn new(limit: usize) -> Self {
        Self {
            limit,
            live_slots: 0,
            next_block_id: 1,
            blocks: HashMap::new(),
        }
    }

    pub fn live_slots(&self) -> usize {
        self.live_slots
    }

    pub fn alloc(&mut self, slots: usize, roots: &[Value]) -> Result<HeapPointer, HeapError> {
        if slots == 0 {
            return Err(HeapError::ZeroSizedAllocation);
        }
        if slots > self.limit {
            return Err(HeapError::CapacityExceeded {
                requested: slots,
                limit: self.limit,
            });
        }
        if self.live_slots > self.limit - slots {
            self.collect(roots);
        }
        if self.live_slots > self.limit - slots {
            return Err(HeapError::CapacityExceeded {
                requested: slots,
                limit: self.limit,
            });
        }

        let block_id = self.next_block_id;
        self.next_block_id = block_id.checked_add(1).ok_or(HeapError::BlockIdExhausted)?;
        self.blocks.insert(block_id, vec![Value::Integer(0); slots]);
        self.live_slots += slots;
        Ok(HeapPointer {
            block_id,
            offset: 0,
        })
    }

    pub fn read(&self, pointer: HeapPointer) -> Result<&Value, HeapError> {
        self.blocks
            .get(&pointer.block_id)
            .ok_or(HeapError::InvalidPointer)?
            .get(pointer.offset)
            .ok_or(HeapError::OffsetOutOfBounds)
    }

    pub fn write(&mut self, pointer: HeapPointer, value: Value) -> Result<(), HeapError> {
        let slot = self
            .blocks
            .get_mut(&pointer.block_id)
            .ok_or(HeapError::InvalidPointer)?
            .get_mut(pointer.offset)
            .ok_or(HeapError::OffsetOutOfBounds)?;
        *slot = value;
        Ok(())
    }

    pub fn pointer_add(
        &self,
        pointer: HeapPointer,
        offset: usize,
    ) -> Result<HeapPointer, HeapError> {
        let block = self
            .blocks
            .get(&pointer.block_id)
            .ok_or(HeapError::InvalidPointer)?;
        let next_offset = pointer
            .offset
            .checked_add(offset)
            .filter(|next| *next < block.len())
            .ok_or(HeapError::OffsetOutOfBounds)?;
        Ok(HeapPointer {
            block_id: pointer.block_id,
            offset: next_offset,
        })
    }

    pub fn free(&mut self, pointer: HeapPointer) -> Result<usize, HeapError> {
        if pointer.offset != 0 {
            return Err(HeapError::InteriorPointerFree);
        }
        let block = self
            .blocks
            .remove(&pointer.block_id)
            .ok_or(HeapError::InvalidPointer)?;
        self.live_slots -= block.len();
        Ok(block.len())
    }

    pub fn collect(&mut self, roots: &[Value]) -> CollectionStats {
        let blocks_before = self.blocks.len();
        let mut marked = HashSet::new();
        let mut pending = Vec::new();
        pending.extend(roots.iter().cloned());

        while let Some(value) = pending.pop() {
            match value {
                Value::Integer(_) => {}
                Value::Aggregate(values) => pending.extend(values),
                Value::Pointer(pointer) => {
                    if marked.insert(pointer.block_id) {
                        if let Some(slots) = self.blocks.get(&pointer.block_id) {
                            pending.extend(slots.iter().cloned());
                        }
                    }
                }
            }
        }

        let before_slots = self.live_slots;
        self.blocks.retain(|id, _| marked.contains(id));
        self.live_slots = self.blocks.values().map(Vec::len).sum();
        CollectionStats {
            blocks_before,
            blocks_after: self.blocks.len(),
            slots_reclaimed: before_slots - self.live_slots,
        }
    }
}
