//! Policy primitives for local-memory governance.

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum StorageClass {
    Ephemeral,
    UserApproved,
    System,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct RetentionPolicy {
    pub class: StorageClass,
    pub allow_remote_sync: bool,
}

impl RetentionPolicy {
    pub fn local_only(class: StorageClass) -> Self {
        Self {
            class,
            allow_remote_sync: false,
        }
    }
}
