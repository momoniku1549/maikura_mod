package com.nightfall.regalia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Model-pixel coordinates, negative X = wearer's right, negative Z = front. */
public final class CatalystWaistPose {
    private CatalystWaistPose(){}
    // The mantle's diagonal opening is on this hip. Keep the lamp under
    // the belt, rather than on the covered shoulder. Original mesh is Y-up.
    public static final float X=-3.1f,Y=14.0f,Z=-4.25f,SCALE=.09f;
    public static void anchor(PoseStack pose){
        pose.translate(X/16f,Y/16f,Z/16f);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(SCALE,SCALE,SCALE);
    }
}
