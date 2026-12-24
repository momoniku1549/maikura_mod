package com.nightfall.weapons.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Rigid animation transforms shared by the renderer and headless pose test. */
public final class CatalystPose {
    private CatalystPose() {}
    public static void root(PoseStack pose,float phase) {
        pose.translate(.5,.5,.5);
        pose.scale(.20F,.20F,.20F);
        pose.translate(0,.085F*Math.sin(phase),0);
        pose.mulPose(Axis.XP.rotation(.035F*(float)Math.sin(phase)));
        pose.mulPose(Axis.ZP.rotation(-.045F*(float)Math.sin(phase+.6F)));
        pose.mulPose(Axis.YP.rotation(.10F*(float)Math.sin(phase)));
    }
    private static final float[] SHARD_PHASE={.17F,1.35F,3.63F,5.11F,2.18F,4.40F};
    /** Individual small drift with irregular phase, height and depth. No circular orbit. */
    public static void shard(PoseStack pose,int index,float phase) {
        float p=SHARD_PHASE[index];
        int rate=(index==2||index==5)?2:1;
        double x=(.012F+.002F*index)*(Math.sin(phase+p)-Math.sin(p));
        double y=(.031F+.003F*(index%3))*(Math.sin(rate*phase+p)-Math.sin(p));
        double z=-(.010F+.001F*index)*(Math.cos(phase+p*.7F)-Math.cos(p*.7F));
        pose.translate(x,y,z);
    }
}
