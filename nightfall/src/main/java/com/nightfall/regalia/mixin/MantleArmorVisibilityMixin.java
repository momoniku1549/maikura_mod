package com.nightfall.regalia.mixin;

import com.nightfall.regalia.client.MantleArmControl;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=HumanoidArmorLayer.class, remap=false)
public abstract class MantleArmorVisibilityMixin {
    @Inject(method={
        "setPartVisibility(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/EquipmentSlot;)V",
        "m_117125_(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/EquipmentSlot;)V"
    }, at=@At("TAIL"), remap=false, require=1)
    private void nightfall$hideStowedSleeve(HumanoidModel<?> armor, EquipmentSlot slot, CallbackInfo ci) {
        if(slot!=EquipmentSlot.CHEST) return;
        if(!(((HumanoidArmorLayer<?,?,?>)(Object)this).getParentModel() instanceof PlayerModel<?> parent)) return;
        HumanoidArm arm=MantleArmControl.stowedArm(parent);
        if(arm==HumanoidArm.LEFT) armor.leftArm.visible=false;
        else if(arm==HumanoidArm.RIGHT) armor.rightArm.visible=false;
    }
}
