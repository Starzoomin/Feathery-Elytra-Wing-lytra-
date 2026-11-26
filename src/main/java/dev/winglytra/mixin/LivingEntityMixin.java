package dev.winglytra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.winglytra.WingConfig;
import dev.winglytra.WingLytra;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    /**
     * Normally the wings need a real elytra, exactly like vanilla. Only if the advanced config option
     * glideWithoutElytra is on can the owner glide with no elytra equipped.
     */
    @Inject(method = "canGlide", at = @At("RETURN"), cancellable = true)
    private void winglytra$canGlide(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        if (!WingConfig.get().glideWithoutElytra) return;
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player player) || !WingLytra.hasWings(player)) return;
        if (self.level().isClientSide() && !WingLytra.clientFlightAllowed.getAsBoolean()) return;
        if (self.onGround() || self.isPassenger() || self.hasEffect(MobEffects.LEVITATION)) return;
        cir.setReturnValue(true);
    }

    // Vanilla damages a random equipped glider every second while flying. With our wings there may be none,
    // and picking from an empty list would crash, so: no glider equipped -> nothing to damage.

    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/Util;getRandom(Ljava/util/List;Lnet/minecraft/util/RandomSource;)Ljava/lang/Object;"))
    private Object winglytra$noGliderToPick(List<?> list, RandomSource random, Operation<Object> original) {
        return list.isEmpty() ? null : original.call(list, random);
    }

    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack winglytra$noGliderStack(LivingEntity self, EquipmentSlot slot, Operation<ItemStack> original) {
        return slot == null ? ItemStack.EMPTY : original.call(self, slot);
    }

    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"))
    private void winglytra$noGliderDamage(ItemStack stack, int amount, LivingEntity entity, EquipmentSlot slot, Operation<Void> original) {
        if (slot != null && !stack.isEmpty()) original.call(stack, amount, entity, slot);
    }
}
