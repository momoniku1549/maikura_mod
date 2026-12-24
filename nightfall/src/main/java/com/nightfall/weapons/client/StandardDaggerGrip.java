package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import static com.nightfall.weapons.combat.WeaponState.*;

/** Idle/equip/ordinary attacks are vanilla. Only the delayed second hit
 * and finisher release use independent swing timing, via Forge's item hook.
 * Apply the same transform sequence as the ordinary held-item swing. */
public final class StandardDaggerGrip {
    private StandardDaggerGrip(){}
    public static boolean followup(PoseStack pose, LocalPlayer player, HumanoidArm arm,
            ItemStack stack,float partial,float equip,float vanillaSwing){
        if(arm==player.getMainArm())return false;
        long now=player.level().getGameTime();
        if(!starVisible(stack,now))return false;
        int phase=finisher(stack,now);
        float swing=phase==FIN_READY&&time(stack,FOLLOWUP_TICK)<=now?daggerSwing(stack,now,partial):1F;
        if(phase==FIN_SLASH_RECOVERY||phase==FIN_THRUST_RECOVERY)
            swing=Mth.clamp(phaseProgress(stack,now,partial)*phaseDuration(phase)/6F,0F,1F);
        // When the ordinary offhand swing is already running use the
        // original vanilla path, avoiding two simultaneous swing offsets.
        if(swing>=1F||vanillaSwing>0F)return false;
        applySwing(pose,arm,equip,swing);
        return true;
    }
    static void applySwing(PoseStack pose,HumanoidArm arm,float equip,float swing){
        float side=arm==HumanoidArm.RIGHT?1F:-1F;
        float root=Mth.sqrt(swing),a=Mth.sin(root*Mth.PI);
        pose.translate(side*(-.4F*a),.2F*Mth.sin(root*Mth.TWO_PI),-.2F*Mth.sin(swing*Mth.PI));
        pose.translate(side*.56F,-.52F-.6F*equip,-.72F);
        pose.mulPose(Axis.YP.rotationDegrees(side*(45F-20F*Mth.sin(swing*swing*Mth.PI))));
        pose.mulPose(Axis.ZP.rotationDegrees(side*a*-20F));
        pose.mulPose(Axis.XP.rotationDegrees(a*-80F));
        pose.mulPose(Axis.YP.rotationDegrees(side*-45F));
    }
}
