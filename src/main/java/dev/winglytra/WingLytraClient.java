package dev.winglytra;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;

import java.util.UUID;

public final class WingLytraClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Only glide where our code also runs on the server: singleplayer, or the LAN world you host.
        WingLytra.clientFlightAllowed = () -> Minecraft.getInstance().hasSingleplayerServer();
        WingLytra.clientClaimOwner = WingLytraClient::claimOwnerIfUnset;
        // "Match Frost Themes" wing colours follow whichever Frost Themes theme is on.
        WingColors.themeSource = dev.winglytra.client.FrostThemeLink::theme;
    }

    /** First launch: lock the wings to the account that is playing. */
    public static void claimOwnerIfUnset() {
        WingConfig cfg = WingConfig.get();
        if (!cfg.owners.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getUser() == null) return;
        UUID id = mc.getUser().getProfileId();
        if (id == null) return;
        cfg.owners.add(id.toString());
        cfg.save();
        WingLytra.LOG.info("Wing-Lytra is now locked to {} ({})", mc.getUser().getName(), id);
    }
}
