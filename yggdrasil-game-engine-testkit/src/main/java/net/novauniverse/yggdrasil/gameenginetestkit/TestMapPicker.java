package net.novauniverse.yggdrasil.gameenginetestkit;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.GameManager;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.GameMapData;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.map.mappicker.MapPicker;
import org.jspecify.annotations.Nullable;

import java.util.List;

public class TestMapPicker implements MapPicker  {
    private GameMapData selected = null;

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

    public GameMapData getSelected() {
        return selected;
    }

    public void setSelected(GameMapData selected) {
        this.selected = selected;
    }
}
