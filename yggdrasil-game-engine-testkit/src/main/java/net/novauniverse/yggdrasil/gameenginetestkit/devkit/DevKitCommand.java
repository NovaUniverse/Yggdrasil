package net.novauniverse.yggdrasil.gameenginetestkit.devkit;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonWriter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.novauniverse.yggdrasil.command.Command;
import net.novauniverse.yggdrasil.command.Subcommand;
import net.novauniverse.yggdrasil.command.TabComplete;
import net.novauniverse.yggdrasil.gameenginetestkit.GameEngineTestKit;
import net.novauniverse.yggdrasil.utils.LocationData;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionDefault;

import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.io.StringWriter;
import java.util.List;
import java.util.Locale;

/** Development utilities for the GameEngineTestKit plugin. */
@Command(
        value = "devkit",
        description = "GameEngineTestKit development utilities",
        permission = "yggdrasil.sdk.devkit",
        permissionDescription = "Allows use of GameEngineTestKit development commands",
        permissionDefault = PermissionDefault.OP
)
public final class DevKitCommand {
    private static final Component PLAYER_ONLY = Component.text("This command can only be used by a player.", NamedTextColor.RED);
    private static final Component USAGE = Component.text("Usage: /devkit copylocation [centered|block]", NamedTextColor.YELLOW);
    private static final Component WAITING_PLAYER_REQUIRED = Component.text(
            "Specify an online player when using this command from console.", NamedTextColor.RED);

    /** Copies the sender's current location as an indented LocationData JSON object. */
    @Subcommand(value = "copylocation", description = "Copy your current location as JSON")
    public void copyLocation(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PLAYER_ONLY);
            return;
        }
        if (args.length > 1) {
            sender.sendMessage(USAGE);
            return;
        }

        String mode = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        LocationData locationData = LocationData.fromLocation(player.getLocation());
        boolean includeRotation = true;
        switch (mode) {
            case "" -> {
            }
            case "centered" -> locationData = locationData.centered();
            case "block" -> {
                locationData = locationData.toBlockPosition();
                includeRotation = false;
            }
            default -> {
                sender.sendMessage(USAGE);
                return;
            }
        }

        try {
            String json = toIndentedJson(locationData.toJsonObject(includeRotation));
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(json), null);
            sender.sendMessage(Component.text("Location JSON copied to the server clipboard.", NamedTextColor.GREEN));
        } catch (HeadlessException | IllegalStateException | SecurityException | IOException exception) {
            sender.sendMessage(Component.text("Could not access the server system clipboard: "
                    + exception.getMessage(), NamedTextColor.RED));
        }
    }

    /** Suggests available copylocation transformations. */
    @TabComplete(value = "copylocation", argument = 0)
    public List<String> completeCopyLocation(CommandSender sender, String[] args) {
        return List.of("centered", "block");
    }

    /** Adds the named player, or the sender, to the test kit's waiting-player list. */
    @Subcommand(value = "game join", description = "Add a player to the game waiting list")
    public void addWaitingPlayer(CommandSender sender, String[] args) {
        if (args.length > 1) {
            sender.sendMessage(Component.text("Usage: /devkit game join [player]", NamedTextColor.YELLOW));
            return;
        }
        Player target = resolvePlayer(sender, args);
        if (target == null) {
            return;
        }
        GameEngineTestKit testKit = getTestKit(sender);
        if (testKit == null) {
            return;
        }

        List<Player> waitingPlayers = testKit.populate();
        if (containsPlayer(waitingPlayers, target)) {
            sender.sendMessage(Component.text(target == sender ? "You are already in the waiting list."
                    : target.getName() + " is already in the waiting list.", NamedTextColor.RED));
            return;
        }
        waitingPlayers.add(target);
        sender.sendMessage(Component.text(target == sender ? "You were added to the waiting list."
                : "Added " + target.getName() + " to the waiting list.", NamedTextColor.GREEN));
    }

    /** Removes the named player, or the sender, from the test kit's waiting-player list. */
    @Subcommand(value = "game leave", description = "Remove a player from the game waiting list")
    public void removeWaitingPlayer(CommandSender sender, String[] args) {
        if (args.length > 1) {
            sender.sendMessage(Component.text("Usage: /devkit game leave [player]", NamedTextColor.YELLOW));
            return;
        }
        Player target = resolvePlayer(sender, args);
        if (target == null) {
            return;
        }
        GameEngineTestKit testKit = getTestKit(sender);
        if (testKit == null) {
            return;
        }

        List<Player> waitingPlayers = testKit.populate();
        int targetIndex = indexOfPlayer(waitingPlayers, target);
        if (targetIndex < 0) {
            sender.sendMessage(Component.text(target == sender ? "You are not in the waiting list."
                    : target.getName() + " is not in the waiting list.", NamedTextColor.RED));
            return;
        }
        waitingPlayers.remove(targetIndex);
        sender.sendMessage(Component.text(target == sender ? "You were removed from the waiting list."
                : "Removed " + target.getName() + " from the waiting list.", NamedTextColor.GREEN));
    }

    @TabComplete(value = "game join", argument = 0)
    @TabComplete(value = "game leave", argument = 0)
    public List<String> completeWaitingPlayer(CommandSender sender, String[] args) {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
    }

    private static Player resolvePlayer(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                return player;
            }
            sender.sendMessage(WAITING_PLAYER_REQUIRED);
            return null;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(Component.text("That player is not online.", NamedTextColor.RED));
        }
        return target;
    }

    private static GameEngineTestKit getTestKit(CommandSender sender) {
        GameEngineTestKit testKit = GameEngineTestKit.getInstance();
        if (testKit == null || !testKit.isEnabled()) {
            sender.sendMessage(Component.text("GameEngineTestKit is not available.", NamedTextColor.RED));
            return null;
        }
        return testKit;
    }

    private static boolean containsPlayer(List<Player> players, Player target) {
        return indexOfPlayer(players, target) >= 0;
    }

    private static int indexOfPlayer(List<Player> players, Player target) {
        for (int index = 0; index < players.size(); index++) {
            Player waitingPlayer = players.get(index);
            if (waitingPlayer != null && waitingPlayer.getUniqueId().equals(target.getUniqueId())) {
                return index;
            }
        }
        return -1;
    }

    private static String toIndentedJson(JsonObject jsonObject) throws IOException {
        Gson gson = new Gson();
        TypeAdapter<JsonElement> adapter = gson.getAdapter(JsonElement.class);
        StringWriter output = new StringWriter();
        try (JsonWriter writer = new JsonWriter(output)) {
            writer.setIndent("    ");
            adapter.write(writer, jsonObject);
        }
        return output.toString();
    }
}


