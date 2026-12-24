package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.flammpfeil.slashblade.client.renderer.entity.SlashEffectRenderer;
import mods.flammpfeil.slashblade.entity.EntitySlashEffect;
import net.minecraft.client.renderer.MultiBufferSource;
import mods.flammpfeil.slashblade.client.renderer.util.BladeRenderState;
import net.minecraft.resources.ResourceLocation;

public final class NativeCrimson {
    private static final ResourceLocation ARC=new ResourceLocation("slashblade","model/util/slash.png");
    public static boolean draw(Object renderer,Object entity,float yaw,float partial,PoseStack poses,
                               MultiBufferSource buffers,int light){
        if(!(entity instanceof EntitySlashEffect slash)||!CrimsonArc.applies(slash))return false;
        // Render the native mesh once. Route every pass through alpha blending,
        // including the two additive highlights that can wash out to white.
        var tinted=CrimsonArc.wrap(layer->buffers.getBuffer(BladeRenderState.getSlashBladeBlend(ARC)));
        SlashEffectRenderer.SlashEffectRenderConsumer.DEFAULT.render(
            (SlashEffectRenderer<?>)renderer,slash,yaw,partial,poses,tinted,light);
        return true;
    }
}
