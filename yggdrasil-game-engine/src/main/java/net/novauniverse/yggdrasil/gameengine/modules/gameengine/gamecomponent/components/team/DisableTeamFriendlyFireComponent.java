package net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.components.team;

import net.novauniverse.yggdrasil.Yggdrasil;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.Game;
import net.novauniverse.yggdrasil.gameengine.modules.gameengine.gamecomponent.GameComponent;
import net.novauniverse.yggdrasil.module.modules.team.TeamManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.UUID;

public class DisableTeamFriendlyFireComponent extends GameComponent implements Listener {
    public DisableTeamFriendlyFireComponent(Game game) {
        super(game);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDamagedByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player damagedPlayer)) {
            return;
        }

        // Explosion damage is intentionally unaffected, including teammate-fired explosive projectiles.
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) {
            return;
        }

        TeamManager teamManager = Yggdrasil.getInstance().getModuleManager().getModule(TeamManager.class);
        if (teamManager == null || !teamManager.isEnabled()) {
            return;
        }

        UUID attackerUuid = getResponsiblePlayerUuid(event.getDamager());
        if (attackerUuid != null && teamManager.isInSameTeam(damagedPlayer.getUniqueId(), attackerUuid)) {
            event.setCancelled(true);
        }
    }

    private UUID getResponsiblePlayerUuid(Entity damager) {
        if (damager instanceof Player player) {
            return player.getUniqueId();
        }

        if (damager instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player.getUniqueId();
            }
            if (shooter instanceof Tameable tameable && tameable.getOwner() != null) {
                return tameable.getOwner().getUniqueId();
            }
        }

        if (damager instanceof Tameable tameable && tameable.getOwner() != null) {
            return tameable.getOwner().getUniqueId();
        }

        return null;
    }
}
