package net.novauniverse.yggdrasil.module.modules.scoreboard;

import net.novauniverse.yggdrasil.module.YggdrasilModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Creates and manages plugin-owned, packet-based sidebar scoreboards. */
public final class ScoreboardManagerModule extends YggdrasilModule implements Listener {
    private final Set<YggdrasilScoreboard> scoreboards = new LinkedHashSet<>();
    private final Map<UUID, YggdrasilScoreboard> sessions = new HashMap<>();
    private long nextId;

    /** Creates the scoreboard-management module. */
    public ScoreboardManagerModule() {
        super("scoreboard");
    }

    /** Removes every managed scoreboard when the module is disabled. */
    @Override
    public void onDisable() {
        for (YggdrasilScoreboard scoreboard : new ArrayList<>(scoreboards)) {
            scoreboard.destroy();
        }
        scoreboards.clear();
        sessions.clear();
    }

    /**
     * Creates a scoreboard with no rows, owned by a plugin.
     *
     * @param owner owning plugin
     * @return new scoreboard
     */
    public YggdrasilScoreboard createScoreboard(Plugin owner) {
        ensureMainThread();
        Objects.requireNonNull(owner, "owner");
        if (!isEnabled()) {
            throw new IllegalStateException("The scoreboard module is not enabled.");
        }
        YggdrasilScoreboard scoreboard = new YggdrasilScoreboard(this, owner, "ygg" + Long.toString(nextId++, 36));
        scoreboards.add(scoreboard);
        return scoreboard;
    }

    void assign(Player player, YggdrasilScoreboard scoreboard) {
        UUID id = player.getUniqueId();
        YggdrasilScoreboard previous = sessions.get(id);
        if (previous != null && previous != scoreboard) {
            previous.detach(id, player, false);
        }
        sessions.put(id, scoreboard);
        scoreboard.attach(player);
    }

    void unassign(Player player, YggdrasilScoreboard scoreboard) {
        UUID id = player.getUniqueId();
        if (sessions.get(id) == scoreboard) {
            sessions.remove(id);
        }
        scoreboard.detach(id, player, false);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        sessions.remove(id);
        for (YggdrasilScoreboard scoreboard : scoreboards) {
            scoreboard.detach(id, null, true);
        }
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        Plugin disabled = event.getPlugin();
        for (YggdrasilScoreboard scoreboard : new ArrayList<>(scoreboards)) {
            if (scoreboard.getOwner().equals(disabled)) {
                scoreboards.remove(scoreboard);
                sessions.values().removeIf(assigned -> assigned == scoreboard);
                scoreboard.destroy();
            }
        }
    }

    private void ensureMainThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Scoreboard operations must run on the server's main thread.");
        }
    }
}

