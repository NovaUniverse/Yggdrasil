package net.novauniverse.yggdrasil.gameenginetestkit.team;

import net.kyori.adventure.text.format.TextColor;
import net.novauniverse.yggdrasil.module.modules.team.AbstractTeam;
import org.bukkit.DyeColor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TestTeam extends AbstractTeam {
    private final int number;
    private final DyeColor dyeColor;
    private final TextColor textColor;
    private final List<UUID> members;

    public TestTeam(int number, DyeColor dyeColor, TextColor textColor) {
        super(UUID.randomUUID());
        this.number = number;
        this.dyeColor = dyeColor;
        this.textColor = textColor;
        this.members = new ArrayList<>();
    }

    @Override
    public DyeColor getDyeColor() {
        return dyeColor;
    }

    @Override
    public TextColor getTextColor() {
        return textColor;
    }

    @Override
    public String getDisplayName() {
        return "Team " + number;
    }

    @Override
    public List<UUID> getMembers() {
        return members;
    }

    public int getNumber() {
        return number;
    }
}
