package net.novauniverse.yggdrasil.command;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.logging.LogLevel;
import net.novauniverse.yggdrasil.logging.LoggerManager;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionDefault;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Command(value = "yggdrasil", description = "Yggdrasil framework commands")
public final class YggdrasilCommand {
    private static final String LEVEL_PERMISSION = "yggdrasil.commands.yggdrasil.logger.level";

    private final LoggerManager loggerManager;

    public YggdrasilCommand(LoggerManager loggerManager) {
        this.loggerManager = Objects.requireNonNull(loggerManager, "loggerManager");
    }

    @Subcommand(value = "logger set", permission = LEVEL_PERMISSION,
            permissionDescription = "Set the Yggdrasil log level", permissionDefault = PermissionDefault.OP)
    public void setLogLevel(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil logger set <LEVEL>", NamedTextColor.YELLOW));
            return;
        }

        LogLevel level;
        try {
            level = LogLevel.valueOf(args[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text("Unknown log level. Choose: "
                    + String.join(", ", Arrays.stream(LogLevel.values()).map(Enum::name).toList()),
                    NamedTextColor.RED));
            return;
        }

        if (sender instanceof Player player) {
            loggerManager.setPlayerLevel(player, level);
            sender.sendMessage(Component.text("Your Yggdrasil log level is now " + level.name() + ".",
                    NamedTextColor.GREEN));
        } else if (sender instanceof ConsoleCommandSender) {
            try {
                loggerManager.setConsoleLevel(level);
                sender.sendMessage(Component.text("Yggdrasil console log level is now " + level.name() + ".",
                        NamedTextColor.GREEN));
            } catch (IllegalStateException exception) {
                sender.sendMessage(Component.text("Could not save logger.yml: " + exception.getMessage(),
                        NamedTextColor.RED));
            }
        } else {
            sender.sendMessage(Component.text("This command can only be used by a player or the console.",
                    NamedTextColor.RED));
        }
    }

    @TabComplete(value = "logger set", argument = 0)
    public List<String> completeLogLevel(CommandSender sender, String[] args) {
        return Arrays.stream(LogLevel.values()).map(Enum::name).toList();
    }
}
