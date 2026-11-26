package dev.winglytra.mixin;

import dev.winglytra.WingAnimator;
import dev.winglytra.WingHolder;
import dev.winglytra.WingLytra;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin implements WingHolder {
    @Unique private WingAnimator winglytra$anim;
    @Unique private static boolean winglytra$claimChecked;

    @Override
    public WingAnimator winglytra$animator() {
        if (winglytra$anim == null) winglytra$anim = new WingAnimator();
        return winglytra$anim;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void winglytra$tickWings(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (!self.level().isClientSide()) return;
        if (!winglytra$claimChecked) {
            winglytra$claimChecked = true;
            WingLytra.clientClaimOwner.run();
        }
        if (WingLytra.hasWings(self)) winglytra$animator().tick(self);
    }
}
