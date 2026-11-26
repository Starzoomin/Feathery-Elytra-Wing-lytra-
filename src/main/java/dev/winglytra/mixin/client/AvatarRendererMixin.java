package dev.winglytra.mixin.client;

import dev.winglytra.WingConfig;
import dev.winglytra.WingHolder;
import dev.winglytra.WingLytra;
import dev.winglytra.WingRenderState;
import dev.winglytra.client.SkinSwap;
import dev.winglytra.client.WingLayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin extends LivingEntityRenderer<Avatar, AvatarRenderState, PlayerModel> {

    private AvatarRendererMixin(EntityRendererProvider.Context ctx, PlayerModel model, float shadow) {
        super(ctx, model, shadow);
    }

    /** Give every player renderer our wing layer (it only draws for the owner). */
    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void winglytra$addLayer(EntityRendererProvider.Context ctx, boolean slim, CallbackInfo ci) {
        this.addLayer(new WingLayer((RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this));
    }

    /** Decide whether the owner's wings show this frame, and hand the layer this frame's pose. */
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void winglytra$extract(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        WingRenderState wings = (WingRenderState) state;
        if (!(avatar instanceof Player player) || !WingLytra.hasWings(player)) {
            wings.winglytra$setShowWings(false);
            return;
        }
        ItemStack chest = state.chestEquipment;
        boolean wearingElytra = chest != null && chest.has(DataComponents.GLIDER);
        // The wings ARE the owner's elytra look: they appear only while an elytra (any glider) is worn,
        // and WingsLayerMixin stops the vanilla/cape elytra from drawing underneath them.
        // With a chestplate or nothing in the chest slot, there are no wings.
        WingConfig cfg = WingConfig.get();
        boolean show = wearingElytra || cfg.glideWithoutElytra;
        wings.winglytra$setShowWings(show);

        ((WingHolder) player).winglytra$animator().fill(wings.winglytra$pose(), partialTick);

        // "Skin with wings": wear a different skin while the wings are out.
        if (show && cfg.wingSkin != null && !cfg.wingSkin.isBlank()) {
            Identifier tex = SkinSwap.texture(cfg.wingSkin);
            PlayerSkin skin = state.skin;
            if (tex != null && skin != null) {
                PlayerModelType model = switch (cfg.wingSkinArms == null ? "" : cfg.wingSkinArms.toLowerCase(java.util.Locale.ROOT)) {
                    case "slim" -> PlayerModelType.SLIM;
                    case "wide" -> PlayerModelType.WIDE;
                    default -> skin.model();
                };
                // The dispatcher picks the wide/slim renderer from this state, so the arm style switches too.
                state.skin = new PlayerSkin(new ClientAsset.ResourceTexture(tex, tex), skin.cape(), skin.elytra(), model, skin.secure());
            }
        }
    }
}
