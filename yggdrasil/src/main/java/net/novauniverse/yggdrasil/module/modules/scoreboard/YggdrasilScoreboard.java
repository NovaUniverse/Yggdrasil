package net.novauniverse.yggdrasil.module.modules.scoreboard;

import net.kyori.adventure.text.Component;
import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.nms.NmsMapper;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * A plugin-owned, packet-based sidebar. It never touches a player's native scoreboard or teams.
 * Rows are zero-based, with row 0 displayed at the top. All methods must run on the server thread.
 */
public final class YggdrasilScoreboard {
    /** Maximum number of rows supported by the sidebar. */
    public static final int MAX_ROWS = 15;

    private final ScoreboardManagerModule module;
    private final Plugin owner;
    private final String objectiveName;
    private final Map<UUID, Player> members = new LinkedHashMap<>();
    private final Map<UUID, Map<Integer, Component>> overrides = new HashMap<>();
    private final Map<UUID, Rendered> rendered = new HashMap<>();
    private final Map<Integer, Component> globalRows = new HashMap<>();
    private final Map<Integer, Integer> explicitScores = new HashMap<>();
    private Component title = Component.empty();
    private int rowCount;
    private boolean numbersVisible = true;
    private boolean hidden;
    private boolean removed;

    YggdrasilScoreboard(ScoreboardManagerModule module, Plugin owner, String objectiveName) {
        this.module = module;
        this.owner = owner;
        this.objectiveName = objectiveName;
    }

    /**
     * Returns the plugin that owns this scoreboard.
     *
     * @return owning plugin
     */
    public Plugin getOwner() {
        return owner;
    }

    /**
     * Returns whether this scoreboard has been removed and can no longer be used.
     *
     * @return {@code true} if removed
     */
    public boolean isRemoved() {
        return removed;
    }

    /**
     * Assigns a player to this scoreboard, detaching them from any other Yggdrasil scoreboard
     * while preserving that scoreboard's data.
     *
     * @param player player to attach
     */
    public void addPlayer(Player player) {
        ensureUsable();
        Objects.requireNonNull(player, "player");
        module.assign(player, this);
    }

    /**
     * Detaches a player from this scoreboard, preserving their overrides.
     *
     * @param player player to detach
     */
    public void removePlayer(Player player) {
        ensureUsable();
        Objects.requireNonNull(player, "player");
        module.unassign(player, this);
    }

    /**
     * Clears a player's overrides while keeping them assigned.
     *
     * @param player player whose overrides are cleared
     */
    public void clear(Player player) {
        ensureUsable();
        Objects.requireNonNull(player, "player");
        overrides.remove(player.getUniqueId());
        refresh(player.getUniqueId());
    }

    /**
     * Clears a player's overrides and detaches them.
     *
     * @param player player to clear and detach
     */
    public void clearAndRemove(Player player) {
        ensureUsable();
        Objects.requireNonNull(player, "player");
        overrides.remove(player.getUniqueId());
        module.unassign(player, this);
    }

    /**
     * Sets the global title.
     *
     * @param title new title
     */
    public void setTitle(Component title) {
        ensureUsable();
        this.title = Objects.requireNonNull(title, "title");
        refreshAll();
    }

    /**
     * Returns the global title.
     *
     * @return title
     */
    public Component getTitle() {
        ensureUsable();
        return title;
    }

    /**
     * Sets how many rows are displayed. Content and scores of removed rows are discarded.
     *
     * @param rowCount value from 0 to {@link #MAX_ROWS}
     */
    public void setRowCount(int rowCount) {
        ensureUsable();
        if (rowCount < 0 || rowCount > MAX_ROWS) {
            throw new IllegalArgumentException("Row count must be between 0 and " + MAX_ROWS + ".");
        }
        this.rowCount = rowCount;
        globalRows.keySet().removeIf(row -> row >= rowCount);
        explicitScores.keySet().removeIf(row -> row >= rowCount);
        overrides.values().forEach(map -> map.keySet().removeIf(row -> row >= rowCount));
        refreshAll();
    }

    /**
     * Returns the number of displayed rows.
     *
     * @return row count
     */
    public int getRowCount() {
        ensureUsable();
        return rowCount;
    }

    /**
     * Sets global row content.
     *
     * @param row zero-based row below the row count
     * @param content content, or {@code null} to clear the row
     */
    public void setRowEntry(int row, Component content) {
        ensureUsable();
        checkRow(row);
        if (content == null) {
            globalRows.remove(row);
        } else {
            globalRows.put(row, content);
        }
        refreshAll();
    }

    /**
     * Returns global row content.
     *
     * @param row zero-based row below the row count
     * @return content, or {@code null} if unset
     */
    public Component getRowEntry(int row) {
        ensureUsable();
        checkRow(row);
        return globalRows.get(row);
    }

    /**
     * Sets player-specific row content, which takes priority only for that player.
     *
     * @param player player to override for
     * @param row zero-based row below the row count
     * @param content content, or {@code null} to remove the override
     */
    public void setRowEntry(Player player, int row, Component content) {
        ensureUsable();
        Objects.requireNonNull(player, "player");
        checkRow(row);
        UUID id = player.getUniqueId();
        if (content == null) {
            Map<Integer, Component> map = overrides.get(id);
            if (map != null) {
                map.remove(row);
                if (map.isEmpty()) {
                    overrides.remove(id);
                }
            }
        } else {
            overrides.computeIfAbsent(id, ignored -> new HashMap<>()).put(row, content);
        }
        refresh(id);
    }

    /**
     * Returns the effective content for a player: their override, else the global entry.
     *
     * @param player player to query
     * @param row zero-based row below the row count
     * @return effective content, or {@code null} if neither is set
     */
    public Component getRowEntry(Player player, int row) {
        ensureUsable();
        Objects.requireNonNull(player, "player");
        checkRow(row);
        return effective(player.getUniqueId(), row);
    }

    /**
     * Sets an explicit score for a row, replacing its descending default.
     *
     * @param row zero-based row below the row count
     * @param score score value
     */
    public void setRowScore(int row, int score) {
        ensureUsable();
        checkRow(row);
        explicitScores.put(row, score);
        refreshAll();
    }

    /**
     * Returns a row's score: the explicit value, else a default descending from the top row.
     *
     * @param row zero-based row below the row count
     * @return score
     */
    public int getRowScore(int row) {
        ensureUsable();
        checkRow(row);
        return score(row);
    }

    /**
     * Sets whether score numbers are displayed. Score values are retained either way.
     *
     * @param visible whether numbers are visible
     */
    public void setNumbersVisible(boolean visible) {
        ensureUsable();
        this.numbersVisible = visible;
        refreshAll();
    }

    /**
     * Returns whether score numbers are displayed.
     *
     * @return {@code true} if visible
     */
    public boolean areNumbersVisible() {
        ensureUsable();
        return numbersVisible;
    }

    /** Hides this scoreboard from all assigned players without unassigning them. */
    public void hide() {
        ensureUsable();
        hidden = true;
        refreshAll();
    }

    /** Shows this scoreboard to all assigned players. */
    public void show() {
        ensureUsable();
        hidden = false;
        refreshAll();
    }

    // ---- package-private lifecycle used by the module ----

    void attach(Player player) {
        members.put(player.getUniqueId(), player);
        refresh(player.getUniqueId());
    }

    /** Detaches a player, optionally discarding their overrides. */
    void detach(UUID id, Player player, boolean discardOverrides) {
        members.remove(id);
        if (discardOverrides) {
            overrides.remove(id);
        }
        Rendered state = rendered.remove(id);
        if (state != null && player != null && player.isOnline()) {
            nms().removeSidebar(player, objectiveName);
        }
    }

    boolean hasMember(UUID id) {
        return members.containsKey(id);
    }

    void destroy() {
        if (removed) {
            return;
        }
        for (UUID id : new ArrayList<>(members.keySet())) {
            detach(id, members.get(id), true);
        }
        overrides.clear();
        removed = true;
    }

    // ---- rendering ----

    private void refreshAll() {
        for (UUID id : new ArrayList<>(members.keySet())) {
            refresh(id);
        }
    }

    private void refresh(UUID id) {
        Player player = members.get(id);
        if (player == null) {
            return;
        }
        Rendered state = rendered.get(id);
        if (hidden || !player.isOnline()) {
            if (state != null) {
                rendered.remove(id);
                if (player.isOnline()) {
                    nms().removeSidebar(player, objectiveName);
                }
            }
            return;
        }

        NmsMapper nms = nms();
        if (state == null) {
            state = new Rendered(title, numbersVisible);
            rendered.put(id, state);
            nms.createSidebar(player, objectiveName, title, numbersVisible);
        } else if (state.numbersVisible != numbersVisible || !state.title.equals(title)) {
            nms.updateSidebar(player, objectiveName, title, numbersVisible);
            if (state.numbersVisible != numbersVisible) {
                state.rows.clear(); // number format is per score packet; resend every row
            }
            state.title = title;
            state.numbersVisible = numbersVisible;
        }

        List<Integer> stale = new ArrayList<>();
        for (Integer row : state.rows.keySet()) {
            if (row >= rowCount) {
                stale.add(row);
            }
        }
        for (Integer row : stale) {
            state.rows.remove(row);
            nms.removeSidebarRow(player, objectiveName, entryName(row));
        }
        for (int row = 0; row < rowCount; row++) {
            Component content = effective(id, row);
            if (content == null) {
                content = Component.empty();
            }
            RowState next = new RowState(content, score(row));
            if (!next.equals(state.rows.get(row))) {
                state.rows.put(row, next);
                nms.setSidebarRow(player, objectiveName, entryName(row), content, next.score, numbersVisible);
            }
        }
    }

    private Component effective(UUID id, int row) {
        Map<Integer, Component> map = overrides.get(id);
        if (map != null) {
            Component override = map.get(row);
            if (override != null) {
                return override;
            }
        }
        return globalRows.get(row);
    }

    private int score(int row) {
        Integer explicit = explicitScores.get(row);
        return explicit != null ? explicit : rowCount - 1 - row;
    }

    private String entryName(int row) {
        return objectiveName + "_" + row;
    }

    private void checkRow(int row) {
        if (row < 0 || row >= rowCount) {
            throw new IllegalArgumentException("Row " + row + " is outside the row count of " + rowCount + ".");
        }
    }

    private void ensureUsable() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Scoreboard operations must run on the server's main thread.");
        }
        if (removed) {
            throw new IllegalStateException("This scoreboard has been removed.");
        }
    }

    private static NmsMapper nms() {
        return Yggdrasil.getInstance().getNmsMapper();
    }

    private record RowState(Component content, int score) {
    }

    private static final class Rendered {
        private Component title;
        private boolean numbersVisible;
        private final Map<Integer, RowState> rows = new HashMap<>();

        private Rendered(Component title, boolean numbersVisible) {
            this.title = title;
            this.numbersVisible = numbersVisible;
        }
    }
}

