package net.novauniverse.yggdrasil.task;

/** Selects the thread on which a task's callback is executed. */
public enum ExecutionMode {
    /** Executes the callback on the server thread. */
    Sync,
    /** Executes the callback asynchronously. */
    Async
}
