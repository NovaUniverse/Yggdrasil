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

/** Base representation of a team and the operations available to its members. */
public abstract class AbstractTeam {
    private UUID uuid;

    /**
     * Creates a team with its stable identifier.
     *
     * @param uuid stable team identifier
     */
    public AbstractTeam(UUID uuid) {
        this.uuid = Objects.requireNonNull(uuid, "uuid cannot be null");
    }

    /**
     * Returns the UUIDs of the members of this team.
     *
     * @return the team's member UUIDs
     */
    public abstract List<UUID> getMembers();

    /**
     * Returns the Adventure text color associated with this team.
     *
     * @return the team's text color
     */
    public abstract TextColor getTextColor();

    /**
     * Returns the Bukkit dye color associated with this team.
     *
     * @return the team's dye color
     */
    public abstract DyeColor getDyeColor();

    /**
     * Returns the display name of this team.
     *
     * @return the team's display name
     */
    public abstract String getDisplayName();

    /**
     * Returns the players on this team who are currently online.
     *
     * @return an immutable list of online team members
     */
    public List<Player> getOnlinePlayers() {
        return Bukkit.getServer().getOnlinePlayers().stream().filter(this::isMember).collect(Collectors.toUnmodifiableList());
    }

    /**
     * Returns whether the supplied player belongs to this team.
     *
     * @param player player to check
     * @return {@code true} if the player is a member
     */
    public boolean isMember(OfflinePlayer player) {
        return getMembers().contains(player.getUniqueId());
    }

    /**
     * Returns whether the supplied UUID belongs to this team.
     *
     * @param uuid player UUID to check
     * @return {@code true} if the UUID is a member
     */
    public boolean isMember(UUID uuid) {
        return getMembers().contains(uuid);
    }

    /**
     * Returns whether this team currently has any online members.
     *
     * @return {@code true} if at least one member is online
     */
    public boolean hasOnlineMembers() {
        return !getOnlinePlayers().isEmpty();
    }

    /**
     * Returns a randomly selected online member, or {@code null} if none are online.
     *
     * @return a randomly selected online member, or {@code null} if none are online
     */
    @Nullable
    public Player getRandomOnlineMember() {
        List<Player> onlinePlayers = getOnlinePlayers();
        if (onlinePlayers.isEmpty()) {
            return null;
        }
        return onlinePlayers.get((int) (Math.random() * onlinePlayers.size()));
    }

    /**
     * Returns this team's stable identifier.
     *
     * @return the team UUID
     */
    public UUID getUuid() {
        return uuid;
    }

    /**
     * Returns the number of members in this team.
     *
     * @return the current member count
     */
    public int size() {
        return getMembers().size();
    }

    /**
     * Compares teams by UUID; a UUID object with the same value is also considered equal.
     *
     * @param obj object to compare
     * @return {@code true} when the identifiers match
     */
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

    /**
     * Sends a message to every online member.
     *
     * @param message message to send
     */
    public void broadcastMessage(TextComponent message) {
        getOnlinePlayers().forEach(player -> player.sendMessage(message));
    }

    /**
     * Plays a sound for every online member using default volume and pitch.
     *
     * @param sound sound to play
     */
    public void playSound(Sound sound) {
        playSound(sound, 1.0f, 1.0f);
    }

    /**
     * Plays a sound for every online member using the specified volume and default pitch.
     *
     * @param sound sound to play
     * @param volume sound volume
     */
    public void playSound(Sound sound, float volume) {
        playSound(sound, volume, 1.0f);
    }

    /**
     * Plays a sound for every online member using the specified volume and pitch.
     *
     * @param sound sound to play
     * @param volume sound volume
     * @param pitch sound pitch
     */
    public void playSound(Sound sound, float volume, float pitch) {
        getOnlinePlayers().forEach(player -> player.playSound(player.getLocation(), sound, volume, pitch));
    }

    /**
     * Sends an action-bar message to every online member.
     *
     * @param message action-bar message to send
     */
    public void sendActionBarMessage(TextComponent message) {
        getOnlinePlayers().forEach(player -> player.sendActionBar(message));
    }

    /**
     * Displays a timed title and subtitle to every online member. Durations are measured in ticks.
     *
     * @param title title component
     * @param subtitle subtitle component
     * @param fadeIn fade-in duration in ticks
     * @param stay visible duration in ticks
     * @param fadeOut fade-out duration in ticks
     */
    public void sentTitleMessage(TextComponent title, TextComponent subtitle, int fadeIn, int stay, int fadeOut) {
        Title message = Title.title(title, subtitle, Title.Times.times(
                Duration.ofMillis(fadeIn * 50L),
                Duration.ofMillis(stay * 50L),
                Duration.ofMillis(fadeOut * 50L)
        ));
        getOnlinePlayers().forEach(player -> player.showTitle(message));
    }
}