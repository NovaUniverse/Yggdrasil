package net.novauniverse.yggdrasil.gameenginetestkit;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.GameMapData;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.mappicker.MapPicker;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Test-kit map picker that uses a selected map or falls back to a random repository map. */
public class TestMapPicker implements MapPicker {
    private GameMapData selected = null;

    /** Creates a picker that falls back to a random repository map. */
    public TestMapPicker() {
    }

    /** {@inheritDoc} */
    @Override
    public @Nullable GameMapData pickMap() {
        if(selected != null) {
            GameEngineTestKit.getInstance().getYLogger().info("Using selected map: " + selected.name());
            return selected;
        }

        GameManager gameManager = Yggdrasil.getInstance().getModuleManager().getModule(GameManager.class);
        assert gameManager != null : "GameManager is not available";
        List<GameMapData> availableMaps = gameManager.getMapRepository().getMaps();

        if(availableMaps.isEmpty()) {
            GameEngineTestKit.getInstance().getYLogger().error("No maps are available in the MapRepository.");
            return null;
        }

        GameEngineTestKit.getInstance().getYLogger().info("No map selected, picking a random map from the available maps.");
        return availableMaps.get((int) (Math.random() * availableMaps.size()));
    }

    /**
     * Returns the explicitly selected map, or {@code null} if none was selected.
     *
     * @return selected map, or {@code null}
     */
    public GameMapData getSelected() {
        return selected;
    }

    /**
     * Sets the map returned before the picker falls back to the repository.
     *
     * @param selected map to select, or {@code null} to use the repository fallback
     */
    public void setSelected(GameMapData selected) {
        this.selected = selected;
    }
}
