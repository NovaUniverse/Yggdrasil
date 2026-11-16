package net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger;

import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** A named, manually invokable game action. */
public class Trigger {
    private final String id;
    private final List<Runnable> callbacks = new CopyOnWriteArrayList<>();
    private final AtomicLong triggerCount = new AtomicLong();
    private volatile boolean running = true;
    private volatile boolean destroyed;
    private @Nullable Game game;

    /**
     * Creates an active trigger.
     *
     * @param id unique identifier used to look up this trigger
     * @param callback callback invoked when this trigger fires
     */
    public Trigger(String id, Runnable callback) {
        String normalizedId = Objects.requireNonNull(id, "id").trim();
        if (normalizedId.isEmpty()) {
            throw new IllegalArgumentException("Trigger id cannot be blank.");
        }
        this.id = normalizedId;
        addCallback(callback);
    }

    /** Returns this trigger's identifier. */
    public final String getId() {
        return id;
    }

    /** Associates this trigger with the game that registered it. */
    public final synchronized void registerWithGame(Game game) {
        Objects.requireNonNull(game, "game");
        if (destroyed) {
            throw new IllegalStateException("A destroyed trigger cannot be registered with a game.");
        }
        if (this.game != null && this.game != game) {
            throw new IllegalStateException("A trigger cannot be registered with multiple games.");
        }
        this.game = game;
    }

    /** Clears this trigger's game association after it has been removed. */
    public final synchronized void unregisterFromGame(Game game) {
        if (this.game == game) {
            this.game = null;
        }
    }

    /** Adds a callback to invoke each time this trigger fires. */
    public final synchronized void addCallback(Runnable callback) {
        if (isDestroyed()) {
            return;
        }
        callbacks.add(Objects.requireNonNull(callback, "callback"));
    }

    /**
     * Fires this trigger if it is running.
     *
     * @return whether the trigger fired
     */
    public synchronized boolean trigger() {
        if (isDestroyed() || !isRunning()) {
            return false;
        }
        fireCallbacks();
        return true;
    }

    /** Starts this trigger if it was stopped. */
    public synchronized boolean start() {
        if (isDestroyed() || running) {
            return false;
        }
        running = true;
        return true;
    }

    /** Stops this trigger if it was running. */
    public synchronized boolean stop() {
        if (isDestroyed() || !running) {
            return false;
        }
        running = false;
        return true;
    }

    /** Returns whether this trigger is enabled to fire. */
    public boolean isRunning() {
        return !isDestroyed() && running;
    }

    /**
     * Permanently stops this trigger and releases its registered callbacks.
     * A destroyed trigger cannot be started or fired again.
     */
    public synchronized void destroy() {
        if (isDestroyed()) {
            return;
        }
        Game owningGame = game;
        destroyed = true;
        try {
            onDestroy();
        } finally {
            try {
                callbacks.clear();
            } finally {
                try {
                    if (owningGame != null) {
                        owningGame.removeTrigger(this);
                    }
                } finally {
                    game = null;
                }
            }
        }
    }

    /** Returns whether this trigger has been permanently destroyed. */
    public final boolean isDestroyed() {
        return destroyed;
    }

    /** Returns the number of times this trigger has fired. */
    public long getTriggerCount() {
        return triggerCount.get();
    }

    /** Invokes registered callbacks and increments the trigger count. */
    protected final synchronized void fireCallbacks() {
        if (isDestroyed()) {
            return;
        }
        triggerCount.incrementAndGet();
        for (Runnable callback : callbacks) {
            if (isDestroyed()) {
                return;
            }
            callback.run();
        }
    }

    /** Performs trigger-specific cleanup during destruction. */
    protected void onDestroy() {
        running = false;
    }
}
