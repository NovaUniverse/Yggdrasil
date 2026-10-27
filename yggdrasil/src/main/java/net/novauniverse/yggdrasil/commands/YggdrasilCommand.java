package net.novauniverse.yggdrasil.commands;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.command.Command;
import net.novauniverse.yggdrasil.command.Subcommand;
import net.novauniverse.yggdrasil.command.TabComplete;
import net.novauniverse.yggdrasil.logging.LogLevel;
import net.novauniverse.yggdrasil.logging.LoggerManager;
import net.novauniverse.yggdrasil.module.ModuleManager;
import net.novauniverse.yggdrasil.module.YggdrasilModule;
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
    private final ModuleManager moduleManager;

    public YggdrasilCommand(LoggerManager loggerManager, ModuleManager moduleManager) {
        this.loggerManager = Objects.requireNonNull(loggerManager, "loggerManager");
        this.moduleManager = Objects.requireNonNull(moduleManager, "moduleManager");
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

    @Subcommand(value = "module list", description = "List registered Yggdrasil modules")
    public void listModules(CommandSender sender, String[] args) {
        if (args.length != 0) {
            sender.sendMessage(Component.text("Usage: /yggdrasil module list", NamedTextColor.YELLOW));
            return;
        }
        List<YggdrasilModule> modules = moduleManager.getModules();
        if (modules.isEmpty()) {
            sender.sendMessage(Component.text("No modules are registered.", NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text("Registered modules:", NamedTextColor.GOLD));
        for (YggdrasilModule module : modules) {
            boolean enabled = isEnabled(module);
            sender.sendMessage(Component.text(" - " + module.getKey() + " ", NamedTextColor.GRAY)
                    .append(Component.text(enabled ? "enabled" : "disabled",
                            enabled ? NamedTextColor.GREEN : NamedTextColor.RED)));
        }
    }

    @Subcommand(value = "module enable", description = "Enable a registered Yggdrasil module")
    public void enableModule(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil module enable <namespace>", NamedTextColor.YELLOW));
            return;
        }
        YggdrasilModule module = findModule(args[0]);
        if (module == null) {
            sender.sendMessage(Component.text("No registered module found with key " + args[0] + ".", NamedTextColor.RED));
            return;
        }
        if (isEnabled(module)) {
            sender.sendMessage(Component.text("Module " + module.getKey() + " is already enabled.", NamedTextColor.YELLOW));
            return;
        }
        try {
            moduleManager.enableModule(module.getKey().toString());
            sender.sendMessage(Component.text("Enabled module " + module.getKey() + ".", NamedTextColor.GREEN));
        } catch (RuntimeException exception) {
            sender.sendMessage(Component.text("Could not enable module " + module.getKey() + ": "
                    + exception.getMessage(), NamedTextColor.RED));
        }
    }

    @TabComplete(value = "module enable", argument = 0)
    public List<String> completeDisabledModules(CommandSender sender, String[] args) {
        return moduleManager.getModules().stream()
                .filter(module -> !isEnabled(module))
                .map(module -> module.getKey().toString())
                .toList();
    }

    @Subcommand(value = "module disable", description = "Disable a registered Yggdrasil module")
    public void disableModule(CommandSender sender, String[] args) {
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /yggdrasil module disable <namespace>", NamedTextColor.YELLOW));
            return;
        }
        YggdrasilModule module = findModule(args[0]);
        if (module == null) {
            sender.sendMessage(Component.text("No registered module found with key " + args[0] + ".", NamedTextColor.RED));
            return;
        }
        if (!isEnabled(module)) {
            sender.sendMessage(Component.text("Module " + module.getKey() + " is already disabled.", NamedTextColor.YELLOW));
            return;
        }
        try {
            moduleManager.disableModule(module.getKey().toString());
            sender.sendMessage(Component.text("Disabled module " + module.getKey() + ".", NamedTextColor.GREEN));
        } catch (RuntimeException exception) {
            sender.sendMessage(Component.text("Could not disable module " + module.getKey() + ": "
                    + exception.getMessage(), NamedTextColor.RED));
        }
    }

    @TabComplete(value = "module disable", argument = 0)
    public List<String> completeEnabledModules(CommandSender sender, String[] args) {
        return moduleManager.getModules().stream()
                .filter(this::isEnabled)
                .map(module -> module.getKey().toString())
                .toList();
    }

    private boolean isEnabled(YggdrasilModule module) {
        return moduleManager.isEnabled(module.getClass().asSubclass(YggdrasilModule.class));
    }

    private YggdrasilModule findModule(String key) {
        try {
            return moduleManager.getModule(key);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}



