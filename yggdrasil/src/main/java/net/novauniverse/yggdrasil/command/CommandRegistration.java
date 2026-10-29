package net.novauniverse.yggdrasil.command;

import java.util.concurrent.atomic.AtomicBoolean;

/** A registered command set that can be explicitly unregistered. */
public final class CommandRegistration implements AutoCloseable {
    private final CommandManager manager;
    private final CommandManager.RegisteredCommands registeredCommands;
    private final AtomicBoolean closed = new AtomicBoolean();

    /** Creates a handle for a command registration owned by the command manager. */
    CommandRegistration(CommandManager manager, CommandManager.RegisteredCommands registeredCommands) {
        this.manager = manager;
        this.registeredCommands = registeredCommands;
    }

    /** Unregisters the command set once; repeated calls have no effect. */
    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            manager.unregister(registeredCommands);
        }
    }
}

