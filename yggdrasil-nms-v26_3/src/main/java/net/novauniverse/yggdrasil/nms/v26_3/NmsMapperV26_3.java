package net.novauniverse.yggdrasil.nms.v26_3;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.papermc.paper.adventure.PaperAdventure;
import net.kyori.adventure.text.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.novauniverse.yggdrasil.nms.NmsMapper;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.craftbukkit.CraftLootTable;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.loot.LootTable;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
/** Command and sidebar mapper implementation for the supported v26.3 server API. */
public final class NmsMapperV26_3 extends NmsMapper {
	/** Creates the mapper for the supported v26.3 server API. */
	public NmsMapperV26_3() {
	}
	/** {@inheritDoc} */
	@Override
	public boolean registerCommand(String fallbackPrefix, Object command) {
		return Bukkit.getServer().getCommandMap().register(fallbackPrefix, (Command) command);
	}
	/** {@inheritDoc} */
	@Override
	public void unregisterCommand(Object commandObject) {
		Command command = (Command) commandObject;
		CommandMap commandMap = Bukkit.getServer().getCommandMap();
		Map<String, Command> knownCommands = commandMap.getKnownCommands();
		List<String> labels = knownCommands.entrySet().stream()
				.filter(entry -> entry.getValue() == command)
				.map(Map.Entry::getKey)
				.toList();
		for (String label : labels) {
			knownCommands.remove(label, command);
		}
		command.unregister(commandMap);
	}
	/** {@inheritDoc} */
	@Override
	public void createSidebar(Player player, String objectiveName, Component title, boolean numbersVisible) {
		Objective objective = objective(objectiveName, title, numbersVisible);
		send(player, new ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_ADD));
		send(player, new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, objective));
	}
	/** {@inheritDoc} */
	@Override
	public void updateSidebar(Player player, String objectiveName, Component title, boolean numbersVisible) {
		send(player, new ClientboundSetObjectivePacket(objective(objectiveName, title, numbersVisible),
ClientboundSetObjectivePacket.METHOD_CHANGE));
	}
	/** {@inheritDoc} */
	@Override
	public void removeSidebar(Player player, String objectiveName) {
		send(player, new ClientboundSetObjectivePacket(objective(objectiveName, Component.empty(), true),
				ClientboundSetObjectivePacket.METHOD_REMOVE));
	}
	/** {@inheritDoc} */
	@Override
	public void setSidebarRow(Player player, String objectiveName, String entry, Component content,
  int score, boolean numbersVisible) {
		send(player, new ClientboundSetScorePacket(entry, objectiveName, score,
Optional.of(PaperAdventure.asVanilla(content)),
numbersVisible ? Optional.empty() : Optional.of(BlankFormat.INSTANCE)));
	}
	/** {@inheritDoc} */
	@Override
	public void removeSidebarRow(Player player, String objectiveName, String entry) {
		send(player, new ClientboundResetScorePacket(entry, objectiveName));
	}
	/** {@inheritDoc} */
	@Override
	public LootTable loadLootTable(NamespacedKey key, String json) throws IOException {
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(json, "json");

		JsonElement root;
		try {
			root = JsonParser.parseString(json);
		} catch (JsonParseException exception) {
			throw new IOException("Invalid loot table JSON for '" + key + "'.", exception);
		}
		if (root == null || !root.isJsonObject()) {
			throw new IOException("Loot table JSON for '" + key + "' must contain an object.");
		}

		var registryAccess = ((CraftServer) Bukkit.getServer()).getServer().registryAccess();
		try {
			net.minecraft.world.level.storage.loot.LootTable nativeTable =
					net.minecraft.world.level.storage.loot.LootTable.DIRECT_CODEC
							.parse(RegistryOps.create(JsonOps.INSTANCE, registryAccess), root)
							.getOrThrow(message -> new IOException("Invalid loot table '" + key + "': " + message));
			return new CraftLootTable(key, nativeTable);
		} catch (RuntimeException exception) {
			throw new IOException("Could not load loot table '" + key + "'.", exception);
		}
	}
	// The objective belongs to a private dummy scoreboard, never the server's or the player's own.
	private static Objective objective(String name, Component title, boolean numbersVisible) {
		return new Objective(new Scoreboard(), name, ObjectiveCriteria.DUMMY,
				PaperAdventure.asVanilla(title), ObjectiveCriteria.RenderType.INTEGER, false,
				numbersVisible ? null : BlankFormat.INSTANCE);
	}
	private static void send(Player player, Packet<?> packet) {
		((CraftPlayer) player).getHandle().connection.send(packet);
	}
}
