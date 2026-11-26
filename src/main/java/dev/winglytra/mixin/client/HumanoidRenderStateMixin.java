package dev.winglytra.mixin.client;

import dev.winglytra.WingPose;
import dev.winglytra.WingRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(HumanoidRenderState.class)
public abstract class HumanoidRenderStateMixin implements WingRenderState {
    @Unique private boolean winglytra$showWings;
    @Unique private final WingPose winglytra$pose = new WingPose();

    @Override public boolean winglytra$showWings() { return winglytra$showWings; }
    @Override public void winglytra$setShowWings(boolean value) { winglytra$showWings = value; }
    @Override public WingPose winglytra$pose() { return winglytra$pose; }
}
