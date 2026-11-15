package net.novauniverse.yggdrasil.gameengine.modules.gameengine.trigger;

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

    /** Adds a callback to invoke each time this trigger fires. */
    public final void addCallback(Runnable callback) {
        callbacks.add(Objects.requireNonNull(callback, "callback"));
    }

    /**
     * Fires this trigger if it is running.
     *
     * @return whether the trigger fired
     */
    public boolean trigger() {
        if (!isRunning()) {
            return false;
        }
        fireCallbacks();
        return true;
    }

    /** Starts this trigger if it was stopped. */
    public boolean start() {
        if (running) {
            return false;
        }
        running = true;
        return true;
    }

    /** Stops this trigger if it was running. */
    public boolean stop() {
        if (!running) {
            return false;
        }
        running = false;
        return true;
    }

    /** Returns whether this trigger is enabled to fire. */
    public boolean isRunning() {
        return running;
    }

    /** Returns the number of times this trigger has fired. */
    public long getTriggerCount() {
        return triggerCount.get();
    }

    /** Invokes registered callbacks and increments the trigger count. */
    protected final void fireCallbacks() {
        triggerCount.incrementAndGet();
        for (Runnable callback : callbacks) {
            callback.run();
        }
    }
}

