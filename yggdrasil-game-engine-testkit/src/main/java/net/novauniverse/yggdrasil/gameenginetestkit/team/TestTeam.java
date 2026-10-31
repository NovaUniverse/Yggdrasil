package net.novauniverse.yggdrasil.gameenginetestkit.team;

import net.kyori.adventure.text.format.TextColor;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import org.bukkit.DyeColor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A numbered, color-coded team used by the GameEngineTestKit. */
public class TestTeam extends AbstractTeam {
    private final int number;
    private final DyeColor dyeColor;
    private final TextColor textColor;
    private final List<UUID> members;

    /**
     * Creates a test team with the supplied number and display colors.
     *
     * @param number one-based team number
     * @param dyeColor Bukkit dye color associated with the team
     * @param textColor Adventure text color used to display the team
     */
    public TestTeam(int number, DyeColor dyeColor, TextColor textColor) {
        super(UUID.randomUUID());
        this.number = number;
        this.dyeColor = dyeColor;
        this.textColor = textColor;
        this.members = new ArrayList<>();
    }

    /** {@inheritDoc} */
    @Override
    public DyeColor getDyeColor() {
        return dyeColor;
    }

    /** {@inheritDoc} */
    @Override
    public TextColor getTextColor() {
        return textColor;
    }

    /** {@inheritDoc} */
    @Override
    public String getDisplayName() {
        return "Team " + number;
    }

    /** {@inheritDoc} */
    @Override
    public List<UUID> getMembers() {
        return members;
    }

    /**
     * Returns this team's one-based number.
     *
     * @return team number
     */
    public int getNumber() {
        return number;
    }
}
