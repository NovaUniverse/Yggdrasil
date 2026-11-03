# Scoreboard manager

`ScoreboardManagerModule` is a built-in module in `net.novauniverse.yggdrasil.module.modules.scoreboard`. Yggdrasil registers and enables it during core startup. It creates plugin-owned `YggdrasilScoreboard` sidebars that are rendered with packets. It never calls `Player#setScoreboard(...)` and never touches the player's native scoreboard or teams, so it coexists with TAB and collision/team plugins.

```java
ScoreboardManagerModule scoreboards = Yggdrasil.getInstance().getModuleManager()
        .getModule(ScoreboardManagerModule.class);
YggdrasilScoreboard board = scoreboards.createScoreboard(this);

board.setTitle(Component.text("My game"));
board.setRowCount(3);
board.setRowEntry(0, Component.text("Global line"));
board.setRowEntry(player, 1, Component.text("Only for you"));
board.addPlayer(player);
```

All calls must run on the server thread.

## Rows and scores

- Rows are zero-based, row 0 is the top, and the maximum is 15 rows. A new scoreboard has 0 rows.
- Row indexes must be below `getRowCount()`. Shrinking the row count discards the content, overrides and scores of the removed rows.
- A row with no content is shown as empty.
- By default scores descend from the top (`rowCount - 1 - row`). `setRowScore` sets an explicit value.
- `setNumbersVisible(false)` hides the numbers on the client. Score values are kept and remain readable with `getRowScore`.

## Global content and per-player overrides

`setRowEntry(row, component)` sets the global content. `setRowEntry(player, row, component)` overrides it for that player only. `getRowEntry(player, row)` returns the effective content: the override if there is one, otherwise the global entry. Passing `null` as the content removes the entry or override.

## Players and sessions

A player has at most one active Yggdrasil scoreboard.

| Method | Effect |
| --- | --- |
| `addPlayer(player)` | Attaches the player and detaches them from their previous board. The previous board's data, including the player's overrides, is kept. |
| `removePlayer(player)` | Detaches the player; overrides are kept. |
| `clear(player)` | Clears the player's overrides and keeps them attached. |
| `clearAndRemove(player)` | Clears the overrides and detaches the player. |
| `hide()` / `show()` | Stops or resumes rendering for all attached players. |

When a player quits, their session and overrides are cleared on every board.

## Cleanup

- When an owner plugin is disabled, its scoreboards are removed.
- When the module is disabled, all managed scoreboards are removed.
- A removed scoreboard throws `IllegalStateException` on further use.

## Rendering

Each scoreboard uses a unique objective name (`ygg<id>`) and entry names (`<objective>_<row>`). Packets create the objective, display it in the sidebar slot, update the title and rows, and remove it on detach. Row text is sent as the custom display component, so entry names are never visible. The packet code lives in the version-specific NMS module (`NmsMapperV26_3`) behind the `NmsMapper` contract.

