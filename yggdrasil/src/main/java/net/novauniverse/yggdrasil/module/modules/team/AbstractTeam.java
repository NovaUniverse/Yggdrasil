package net.novauniverse.yggdrasil.module.modules.team;

import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.time.Duration;
import java.util.stream.Collectors;

public abstract class AbstractTeam {
    private UUID uuid;

    public AbstractTeam(UUID uuid) {
        this.uuid = Objects.requireNonNull(uuid, "uuid cannot be null");
    }

    public abstract List<UUID> getMembers();

    public abstract TextColor getTextColor();

    public abstract DyeColor getDyeColor();

    public abstract String getDisplayName();

    public List<Player> getOnlinePlayers() {
        return Bukkit.getServer().getOnlinePlayers().stream().filter(this::isMember).collect(Collectors.toUnmodifiableList());
    }

    public boolean isMember(OfflinePlayer player) {
        return getMembers().contains(player.getUniqueId());
    }

    public boolean isMember(UUID uuid) {
        return getMembers().contains(uuid);
    }

    public boolean hasOnlineMembers() {
        return !getOnlinePlayers().isEmpty();
    }

    @Nullable
    public Player getRandomOnlineMember() {
        List<Player> onlinePlayers = getOnlinePlayers();
        if (onlinePlayers.isEmpty()) {
            return null;
        }
        return onlinePlayers.get((int) (Math.random() * onlinePlayers.size()));
    }

    public UUID getUuid() {
        return uuid;
    }

    public int size() {
        return getMembers().size();
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof AbstractTeam) {
            return this.getUuid().equals(((AbstractTeam) obj).getUuid());
        }

        if(obj instanceof UUID) {
            return this.getUuid().equals(obj);
        }

        return false;
    }

    public void broadcastMessage(TextComponent message) {
        getOnlinePlayers().forEach(player -> player.sendMessage(message));
    }

    public void playSound(Sound sound) {
        playSound(sound, 1.0f, 1.0f);
    }

    public void playSound(Sound sound, float volume) {
        playSound(sound, volume, 1.0f);
    }

    public void playSound(Sound sound, float volume, float pitch) {
        getOnlinePlayers().forEach(player -> player.playSound(player.getLocation(), sound, volume, pitch));
    }

    public void sendActionBarMessage(TextComponent message) {
        getOnlinePlayers().forEach(player -> player.sendActionBar(message));
    }

    public void sentTitleMessage(TextComponent title, TextComponent subtitle, int fadeIn, int stay, int fadeOut) {
        Title message = Title.title(title, subtitle, Title.Times.times(
                Duration.ofMillis(fadeIn * 50L),
                Duration.ofMillis(stay * 50L),
                Duration.ofMillis(fadeOut * 50L)
        ));
        getOnlinePlayers().forEach(player -> player.showTitle(message));
    }
}