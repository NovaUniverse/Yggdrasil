package net.novauniverse.yggdrasil.nms.v26_3;

import net.novauniverse.yggdrasil.nms.NmsMapper;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;

import java.util.List;
import java.util.Map;

public final class NmsMapperV26_3 extends NmsMapper {
	@Override
    public boolean registerCommand(String fallbackPrefix, Object command) {
		return Bukkit.getServer().getCommandMap().register(fallbackPrefix, (Command) command);
	}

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
}

