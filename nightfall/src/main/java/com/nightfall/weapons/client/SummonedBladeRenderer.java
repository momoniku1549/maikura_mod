package com.nightfall.weapons.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nightfall.weapons.NightfallWeaponsTest;
import com.nightfall.weapons.combat.SummonedBladeEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Independent real model, cached mesh and one opaque atlas; only the violet
 * crystal facets use fullbright. No additive/transparent shader dependency. */
public final class SummonedBladeRenderer extends EntityRenderer<SummonedBladeEntity> {
    static final ResourceLocation TEX=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/entity/sixfold_blade.png");
    private static class Model {static final CatalystMesh MESH=CatalystMesh.load("/assets/nightfall_weapons_test/meshes/sixfold_blade.nfm",2);}
    public SummonedBladeRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    static void draw(PoseStack pose,MultiBufferSource buffers,int light){
        var v=buffers.getBuffer(RenderType.entityCutoutNoCull(TEX));
        Model.MESH.emit(0,pose.last(),v,light,OverlayTexture.NO_OVERLAY);
        Model.MESH.emit(1,pose.last(),v,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
    }
    @Override public void render(SummonedBladeEntity sword,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var owner=sword.level().getEntity(sword.ownerId());
        if(owner!=null&&owner.isInvisible()&&owner!=net.minecraft.client.Minecraft.getInstance().player)return;
        float y=Mth.rotLerp(partial,sword.yRotO,sword.getYRot()),p=Mth.lerp(partial,sword.xRotO,sword.getXRot());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-y));
        pose.mulPose(Axis.XP.rotationDegrees(90+p));
        pose.mulPose(Axis.YP.rotationDegrees((sword.slot()%2==0?1:-1)*65));
        // Metal stays visibly shaded in daylight and underground; crystal emissive.
        draw(pose,buffers,LightTexture.pack(Math.max(5,LightTexture.block(light)),LightTexture.sky(light)));
        pose.popPose();
    }
    @Override public ResourceLocation getTextureLocation(SummonedBladeEntity sword){return TEX;}
}
