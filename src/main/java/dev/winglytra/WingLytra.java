package dev.winglytra;

import net.fabricmc.api.ModInitializer;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.BooleanSupplier;

/** Common entrypoint: runs on the client and on the (integrated or dedicated) server. */
public final class WingLytra implements ModInitializer {
    public static final String MOD_ID = "winglytra";
    public static final Logger LOG = LoggerFactory.getLogger("Wing-Lytra");

    /**
     * Whether the client may start gliding on its own side. Set by the client entrypoint so that we never
     * try to glide on a server that doesn't run Wing-Lytra (that would rubber-band and could trip anti-cheat).
     */
    public static volatile BooleanSupplier clientFlightAllowed = () -> false;
    /** Client-only hook: lock the wings to the logged-in account on first run. */
    public static volatile Runnable clientClaimOwner = () -> {};

    @Override
    public void onInitialize() {
        WingConfig.get();
        LOG.info("Wing-Lytra loaded. Owners: {}", WingConfig.get().owners);
    }

    /** True if this player is one of the configured owners and wings are switched on. */
    public static boolean hasWings(Player player) {
        WingConfig cfg = WingConfig.get();
        return cfg.enabled && cfg.isOwner(player.getUUID());
    }
}
