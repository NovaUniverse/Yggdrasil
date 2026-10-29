package net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.mappicker;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.GameMapData;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.MapRepository;

import java.util.Objects;

/**
 * Picks a random map using simple rng.
 */
public class RandomMapPicker implements MapPicker {
    /**
     * @inheritDoc
     */
    @Override
    public GameMapData pickMap() {
        MapRepository repo = Objects.requireNonNull(Yggdrasil.getInstance().getModuleManager().getModule(GameManager.class), "GameManager not loaded").getMapRepository();
        if (repo.getMaps().isEmpty()) {
            return null;
        }
        return repo.getMaps().get((int) (Math.random() * repo.getMaps().size()));
    }
}
