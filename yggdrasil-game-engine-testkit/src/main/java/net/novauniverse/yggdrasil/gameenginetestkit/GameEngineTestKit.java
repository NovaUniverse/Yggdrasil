package net.novauniverse.yggdrasil.gameenginetestkit;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.command.CommandRegistration;
import net.novauniverse.yggdrasil.gameenginetestkit.team.TeamCommand;
import net.novauniverse.yggdrasil.gameenginetestkit.team.TestTeamProvider;
import net.novauniverse.yggdrasil.logging.YggdrasilLogger;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/** Plugin entry point for the GameEngineTestKit testbed. */
public final class GameEngineTestKit extends JavaPlugin {
    private static GameEngineTestKit instance;
    private YggdrasilLogger logger;
    private TeamManager teamManager;
    private TestTeamProvider testTeamProvider;
    private CommandRegistration teamCommandRegistration;

    public static GameEngineTestKit getInstance() {
        return instance;
    }

    public YggdrasilLogger getYLogger() {
        return logger;
    }

    /** Loads the default configuration when the test kit is enabled. */
    @Override
    public void onEnable() {
        GameEngineTestKit.instance = this;
        this.logger = Yggdrasil.getInstance().createLogger("GameEngineTestKit");
        saveDefaultConfig();
        getLogger().info("GameEngineTestKit enabled.");

        teamCommandRegistration = Yggdrasil.getInstance().registerCommands(this, new TeamCommand());
        if (getConfig().getBoolean("use-teams", false)) {
            int teamCount = getConfig().getInt("team-count", 12);
            if (teamCount < 1) {
                getLogger().severe("The configured team-count must be at least 1.");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
            try {
                teamManager = Yggdrasil.getInstance().getModuleManager().require(TeamManager.class);
                testTeamProvider = new TestTeamProvider(teamCount);
                teamManager.setTeamProvider(testTeamProvider);
            } catch (RuntimeException exception) {
                getLogger().log(Level.SEVERE, "Could not enable and configure the team manager.", exception);
                getServer().getPluginManager().disablePlugin(this);
            }
        }
    }

    /** Performs plugin shutdown when the test kit is disabled. */
    @Override
    public void onDisable() {
        if (teamManager != null && teamManager.getTeamProvider() == testTeamProvider) {
            teamManager.setTeamProvider(null);
        }
        teamManager = null;
        testTeamProvider = null;
        if (teamCommandRegistration != null) {
            teamCommandRegistration.close();
            teamCommandRegistration = null;
        }
        if (instance == this) {
            instance = null;
        }
        getLogger().info("GameEngineTestKit disabled.");
    }
}

