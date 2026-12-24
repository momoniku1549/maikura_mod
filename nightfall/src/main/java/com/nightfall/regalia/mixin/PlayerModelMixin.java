package com.nightfall.regalia.mixin;

import com.nightfall.regalia.client.MantleArmControl;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Forge 1.20.1 uses Mojang names in development and the SRG name in production.
 * Both exact descriptors are present intentionally; one matches each environment.
 * This is client-only and optional; the ordinary empty-arm visibility guard is
 * also registered through Forge events.
 */
@Mixin(value = PlayerModel.class, remap = false)
public abstract class PlayerModelMixin {
    @Inject(
        method = {
            "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"
        },
        at = @At("TAIL"), remap = false, require = 0
    )
    private void nightfall$lockOrdinaryArms(LivingEntity entity, float limbSwing,
                float limbSwingAmount, float ageInTicks, float netHeadYaw,
                float headPitch, CallbackInfo ci) {
        // MantleArmControl checks the third-person render-event scope.
        if (entity instanceof Player player)
            MantleArmControl.tuckPose((PlayerModel<?>)(Object)this, player);
    }
}
