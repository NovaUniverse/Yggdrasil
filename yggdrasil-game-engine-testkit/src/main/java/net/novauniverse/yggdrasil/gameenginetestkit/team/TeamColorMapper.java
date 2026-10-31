package net.novauniverse.yggdrasil.gameenginetestkit.team;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.DyeColor;

import java.util.List;
import java.util.Objects;

/** Maps team indexes to the dye and text colors from the legacy Minecraft color palette. */
public final class TeamColorMapper {
    private static final List<TeamColor> COLORS = List.of(
            new TeamColor(DyeColor.BLUE, NamedTextColor.DARK_BLUE),       // §1
            new TeamColor(DyeColor.GREEN, NamedTextColor.DARK_GREEN),     // §2
            new TeamColor(DyeColor.CYAN, NamedTextColor.DARK_AQUA),       // §3
            new TeamColor(DyeColor.RED, NamedTextColor.DARK_RED),         // §4
            new TeamColor(DyeColor.PURPLE, NamedTextColor.DARK_PURPLE),   // §5
            new TeamColor(DyeColor.ORANGE, NamedTextColor.GOLD),          // §6
            new TeamColor(DyeColor.LIGHT_GRAY, NamedTextColor.GRAY),      // §7
            new TeamColor(DyeColor.GRAY, NamedTextColor.DARK_GRAY),       // §8
            new TeamColor(DyeColor.BLUE, NamedTextColor.BLUE),            // §9
            new TeamColor(DyeColor.LIME, NamedTextColor.GREEN),           // §a
            new TeamColor(DyeColor.LIGHT_BLUE, NamedTextColor.AQUA),      // §b
            new TeamColor(DyeColor.RED, NamedTextColor.RED),              // §c
            new TeamColor(DyeColor.MAGENTA, NamedTextColor.LIGHT_PURPLE), // §d
            new TeamColor(DyeColor.YELLOW, NamedTextColor.YELLOW),        // §e
            new TeamColor(DyeColor.WHITE, NamedTextColor.WHITE)           // §f
    );

    private TeamColorMapper() {
    }

    /**
     * Returns the color pair for a zero-based team index, cycling from §1 through §f.
     *
     * @param teamIndex zero-based team index
     * @return the corresponding dye and text colors
     * @throws IllegalArgumentException if the team index is negative
     */
    public static TeamColor forTeamIndex(int teamIndex) {
        if (teamIndex < 0) {
            throw new IllegalArgumentException("teamIndex must not be negative");
        }
        return COLORS.get(teamIndex % COLORS.size());
    }

    /** A paired Bukkit dye color and Adventure text color.
     *
     * @param dyeColor Bukkit dye color associated with the team
     * @param textColor Adventure text color associated with the team
     */
    public record TeamColor(DyeColor dyeColor, TextColor textColor) {
        /** Validates that both colors are present. */
        public TeamColor {
            Objects.requireNonNull(dyeColor, "dyeColor cannot be null");
            Objects.requireNonNull(textColor, "textColor cannot be null");
        }
    }
}
