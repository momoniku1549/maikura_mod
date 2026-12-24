package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;

/** First-person shared camera-space anchor, mirrored for either primary arm. */
public final class CatalystHandPose {
    private CatalystHandPose() {}
    public static void anchor(PoseStack pose, boolean left, float equip, float swing) {
        float side=left?-1F:1F;
        // The arm and catalyst move together on equip/use. Small swing only.
        float motion=Mth.sin(Mth.sqrt(Mth.clamp(swing,0F,1F))*(float)Math.PI);
        pose.translate(side*(.53F-.06F*motion),-.46F-.60F*equip+.015F*motion,-.72F);
    }
    public static void arm(PoseStack pose, boolean left) {
        float side=left?-1F:1F;
        // Local wrist-end center, below and slightly behind the crystal.
        pose.translate(side*.035F,.035F,-.055F);
        pose.mulPose(Axis.ZP.rotationDegrees(side*12F));
        pose.mulPose(Axis.XP.rotationDegrees(-28F));
        pose.scale(.82F,.82F,.82F);
        // PlayerModel arm extends from shoulder to wrist; the hand face is y=12/16.
        pose.translate(side*6F/16F,-12F/16F,0F);
    }
}
