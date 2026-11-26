package dev.winglytra.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.winglytra.WingRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When the owner's feathered wings are showing, skip the vanilla elytra entirely, so neither the cape-textured
 * elytra (e.g. the Aurora cape) nor any resource-pack elytra draws on top of or under them.
 * Every other player's elytra renders normally.
 */
@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void winglytra$replaceElytra(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidRenderState state,
                                         float yRot, float xRot, CallbackInfo ci) {
        if (((WingRenderState) state).winglytra$showWings()) ci.cancel();
    }
}
