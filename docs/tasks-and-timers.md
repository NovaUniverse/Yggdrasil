# Tasks and timers

Yggdrasil's core plugin provides `net.novauniverse.yggdrasil.task.Task`, a repeatable wrapper around the Bukkit/Paper schedulers. A task is associated with its owning plugin and is cancelled by the scheduler when that plugin disables.

## Creating and starting a task

Create a task with its owner, callback, and interval. The three-argument constructor defaults to ticks and synchronous execution:

```java
import net.novauniverse.yggdrasil.task.Task;

Task task = new Task(plugin, () -> {
    // Runs every 20 server ticks (nominally once per second).
}, 20L);

task.start();
```

Construction does not start the task. The first run occurs after the configured interval, and every subsequent run is separated by the same interval. The interval must be greater than zero.

## Timing and execution modes

`TimeMode` controls how the interval is measured, and `ExecutionMode` controls the callback thread. Both default to `Ticks` and `Sync`:

```java
import net.novauniverse.yggdrasil.task.ExecutionMode;
import net.novauniverse.yggdrasil.task.TimeMode;

Task realTimeAsyncTask = new Task(
        plugin,
        () -> doBackgroundWork(),
        1000L,
        TimeMode.Milliseconds,
        ExecutionMode.Async
);
realTimeAsyncTask.start();
```

Available time modes are `TimeMode.Ticks` and `TimeMode.Milliseconds`. Millisecond intervals use Paper's asynchronous scheduler clock; synchronous callbacks are then dispatched onto the server thread. Available execution modes are `ExecutionMode.Sync` and `ExecutionMode.Async`. Bukkit/Paper server state must only be accessed from synchronous callbacks; asynchronous callbacks are appropriate for independent background work.

Convenience constructors also accept just a `TimeMode` (with synchronous execution) or just an `ExecutionMode` (with tick timing).

## Lifecycle controls

- `start()` returns `true` when it starts a task, or `false` if it is already running or its owner is disabled.
- `stop()` returns `true` when it stops a running task, or `false` when it is not running.
- `isRunning()` reports whether the scheduled repetition is active.
- `restart()` stops and starts the task. Its initial delay is reset to the configured interval.

Create tasks during the owning plugin's enabled lifecycle, normally in `onEnable()`. The scheduler automatically cancels tasks when the owner disables; a disabled task cannot be restarted. Call `stop()` when the task is no longer needed before plugin shutdown.

## One-shot delayed callbacks

Use `DelayedRunner` to schedule a callback once after a delay. By default, the delay is measured in ticks, the callback runs synchronously on the server thread, and Yggdrasil owns the scheduled task:

```java
import net.novauniverse.yggdrasil.task.DelayedRunner;

DelayedRunner.run(() -> {
    // Runs once after 20 server ticks.
}, 20L);
```

Pass the owning plugin first when the task should belong to another plugin. Its scheduled callback is canceled if that plugin disables:

```java
DelayedRunner.run(plugin, () -> performPluginWork(), 20L);
```

`TimeMode` selects ticks or milliseconds, and `ExecutionMode` selects synchronous or asynchronous execution. Either option may be provided independently; omitting one keeps its default (`Ticks` or `Sync`):

```java
import net.novauniverse.yggdrasil.task.ExecutionMode;
import net.novauniverse.yggdrasil.task.TimeMode;

DelayedRunner.run(() -> doBackgroundWork(), 500L, TimeMode.Milliseconds, ExecutionMode.Async);
DelayedRunner.run(plugin, () -> updateWorld(), 20L, TimeMode.Ticks, ExecutionMode.Sync);
```

The API supports `run(callback, delay)`, `run(plugin, callback, delay)`, and overloads that add a `TimeMode`, an `ExecutionMode`, or both. Each form is also available with an explicit plugin owner. Millisecond delays use Paper's asynchronous scheduler; synchronous callbacks are dispatched to the server thread. Asynchronous callbacks must not access Bukkit/Paper server state. The delay must be non-negative, and the owner must be enabled when scheduling. Use synchronous mode for world or entity operations.

## Countdown timers

Use `Timer` for a plugin-owned countdown. All timer durations and hook thresholds use the selected `TimeMode`: ticks or milliseconds. `ExecutionMode` selects where hooks and the completion callback run. Defaults are `Ticks` and `Sync`:

```java
import net.novauniverse.yggdrasil.task.ExecutionMode;
import net.novauniverse.yggdrasil.task.TimeMode;
import net.novauniverse.yggdrasil.task.Timer;

Timer gameTimer = new Timer(plugin, 10_000L, TimeMode.Milliseconds, ExecutionMode.Sync);
gameTimer.start();
long remainingMillis = gameTimer.getTimeLeft();
```

Convenience constructors also accept just a `TimeMode` or an `ExecutionMode`. The callback-taking constructors accept a nullable completion callback, which runs once at zero in the configured execution mode:

```java
Timer countdown = new Timer(plugin, 10_000L, TimeMode.Milliseconds, ExecutionMode.Sync,
        () -> announceCountdownFinished());
countdown.setCallback(null); // Removes the completion callback; it can be set again later.
```

### One-time threshold hooks

`addHook(timeLeft, callback)` fires once when the remaining time reaches/crosses that threshold. Use it for specific announcements or actions at selected times:

```java
Timer countdown = new Timer(plugin, 10_000L, TimeMode.Milliseconds);
countdown.addHook(5_000L, () -> plugin.getLogger().info("Five seconds left!"));
countdown.addHook(1_000L, () -> plugin.getLogger().info("One second left!"));
countdown.start();
```

### Repeating interval hooks

`addRepeatingHook(interval, callback)` fires each time the configured interval elapses, until the countdown completes. For a 10-second timer with a 1-second interval, the hook runs at 9, 8, 7, ... and 0 seconds remaining (10 calls):

```java
Timer countdown = new Timer(plugin, 10_000L, TimeMode.Milliseconds, ExecutionMode.Sync);
countdown.addRepeatingHook(1_000L, () -> {
    long secondsLeft = countdown.getTimeLeft() / 1_000L;
    plugin.getLogger().info(secondsLeft + " seconds remaining");
});
countdown.start();
```

Hooks of both kinds use the timer's `TimeMode` and `ExecutionMode`. `clearHooks()` removes all one-time and repeating hooks without changing the completion callback. A hook fires once per countdown cycle; `stop()` followed by `start()` resumes the same cycle, while `reset()` and `setTime(time)` begin a fresh cycle and re-arm registered hooks.

## Timer controls and scheduling

- `getTime()` returns the initial duration; `getTimeLeft()` returns the remaining duration in the configured unit.
- `setTime(time)` changes the initial duration and resets the countdown, preserving whether it was running.
- `reset()` restores the initial duration and preserves running/stopped state.
- `start()` returns false if already running, disabled, or configured with zero duration. `stop()` returns true only when it stops an active countdown.
- `setCallback(Runnable)` replaces the completion callback; pass `null` to remove it.

Timer hooks are kept in a priority queue, so tick mode checks the next threshold rather than scanning every hook on every tick. Millisecond mode schedules its next wake for the next hook or completion; it does not poll every millisecond. In `Sync` mode, callbacks run on the server thread; in `Async` mode, they run asynchronously. Do not access Bukkit/Paper server state from asynchronous callbacks.

