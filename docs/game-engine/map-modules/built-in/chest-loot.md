# Chest loot

The `yggdrasil.chest_loot` map module resolves the configured loot-table names through `LootTableManager`. A missing table is logged as an error and retained as `null`.

## Configuration

Every property is optional. If `max_refill_time` is present, `min_refill_time` is required. Refill times are positive whole seconds; the maximum must be greater than or equal to the minimum. The selected delay is converted to milliseconds for the timer.

| Property | Type | Description |
| --- | --- | --- |
| `chest` | string | Loot-table name for regular chests. |
| `copper_chest` | string | Loot-table name for copper chests. |
| `ender_chest` | string | Loot-table name for ender chests. |
| `min_refill_time` | positive integer (seconds) | Minimum delay before a refill. Enables timed refills. |
| `max_refill_time` | positive integer (seconds) | Optional maximum delay; each delay is chosen randomly from the inclusive minimum-to-maximum range. |

For fixed-delay refills, specify only `min_refill_time`. After each timed refill, the next delay is selected using the game's random generator. If neither refill time is specified, the module registers a regular manually triggerable game trigger instead.

```json
{
  "chest": "my_loot_table",
  "copper_chest": "my_loot_table",
  "ender_chest": "my_loot_table",
  "min_refill_time": 60,
  "max_refill_time": 80
}
```

The module registers its refill trigger with the game. It can be inspected and controlled using the [game trigger API and commands](../../games-and-components.md#triggers).


