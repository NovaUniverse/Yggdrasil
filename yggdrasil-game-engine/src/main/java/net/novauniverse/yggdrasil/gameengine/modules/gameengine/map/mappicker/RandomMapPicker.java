package net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.mappicker;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.GameMapData;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.MapRepository;

import java.util.Objects;

/** Selects a map uniformly from the maps currently held by the registered GameManager repository. */
public class RandomMapPicker implements MapPicker {
    /** Creates a picker that selects randomly from the current repository maps. */
    public RandomMapPicker() {
    }

    /** {@inheritDoc} */
    @Override
    public GameMapData pickMap() {
        MapRepository repo = Objects.requireNonNull(Yggdrasil.getInstance().getModuleManager().getModule(GameManager.class), "GameManager not loaded").getMapRepository();
        if (repo.getMaps().isEmpty()) {
            return null;
        }
        return repo.getMaps().get((int) (Math.random() * repo.getMaps().size()));
    }
}
