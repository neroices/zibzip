use std::sync::atomic::{AtomicBool, Ordering};

/// Borrowed view of a JNI-owned cancellation flag. The pointer is only read while
/// the owning call is running, which the JNI registry guarantees.
#[derive(Clone, Copy)]
pub struct CancelToken(*const AtomicBool);

unsafe impl Send for CancelToken {}
unsafe impl Sync for CancelToken {}

impl CancelToken {
    pub const fn new(ptr: *const AtomicBool) -> Self {
        Self(ptr)
    }

    pub const fn null() -> Self {
        Self(std::ptr::null())
    }

    pub fn is_cancelled(self) -> bool {
        !self.0.is_null() && unsafe { (*self.0).load(Ordering::Relaxed) }
    }
}
