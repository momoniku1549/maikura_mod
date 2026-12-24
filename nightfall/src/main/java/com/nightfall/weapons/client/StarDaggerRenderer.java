package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightfall.weapons.NightfallWeaponsTest;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;

/** Approved model, rendered from two cached opaque quad batches. The central
 * dark jewel belongs to the normally lit batch, not the emissive accent. */
final class StarDaggerRenderer {
    private static final ResourceLocation TEX=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/item/star_dagger.png");
    private static class Model{
        static final CatalystMesh MESH=CatalystMesh.load("/assets/nightfall_weapons_test/meshes/star_dagger_resonance.nfm",8);
    }
    static void draw(PoseStack pose,MultiBufferSource buffers,int light,int overlay,int resonance){
        var v=buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        Model.MESH.emit(0,pose.last(),v,light,overlay);
        Model.MESH.emit(1,pose.last(),v,LightTexture.FULL_BRIGHT,overlay);
        for(int i=0;i<6;i++){
            boolean lit=i<resonance;float tint=lit?1F:.72F;
            Model.MESH.emit(i+2,pose.last(),v,lit?LightTexture.FULL_BRIGHT:light,overlay,tint,tint,tint);
        }
    }
}
