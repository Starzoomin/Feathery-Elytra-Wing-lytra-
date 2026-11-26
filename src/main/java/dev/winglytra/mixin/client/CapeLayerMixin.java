package dev.winglytra.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.winglytra.WingConfig;
import dev.winglytra.WingRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CapeLayer.class)
public abstract class CapeLayerMixin {
    /** A real elytra hides the cape; our wings do the same so the cape does not clip through them. */
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void winglytra$hideCape(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                                    float yRot, float xRot, CallbackInfo ci) {
        if (((WingRenderState) state).winglytra$showWings() && WingConfig.get().hideCapeWithWings) ci.cancel();
    }
}
