package com.nightfall.regalia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightfall.weapons.CatalystItem;
import com.nightfall.weapons.NightfallWeaponsTest;
import com.nightfall.weapons.client.CatalystRenderer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Third-person belt lantern. Uses the actual offhand stack: no spawned entity. */
public final class WaistCatalystLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation ATLAS=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/item/catalyst_atlas.png");
    private static ModelPart makeClasp(){
        MeshDefinition mesh=new MeshDefinition();
        // Leather-dark mount from the belt, with a tiny brass drop link.
        mesh.getRoot().addOrReplaceChild("mount",CubeListBuilder.create().texOffs(10,10)
            .addBox(-3.48f,10.8f,-4.5f,.76f,.75f,1.8f)
            .texOffs(202,10).addBox(-3.32f,11.25f,-4.48f,.44f,.8f,.46f),PartPose.ZERO);
        return LayerDefinition.create(mesh,256,256).bakeRoot();
    }
    private final ModelPart clasp=makeClasp();
    public WaistCatalystLayer(PlayerRenderer parent){super(parent);}
    @Override public void render(PoseStack pose, MultiBufferSource buffers,int light,AbstractClientPlayer player,
            float limbSwing,float limbSwingAmount,float partialTick,float age,float netHeadYaw,float headPitch){
        if(!MantleArmControl.stowing(player)||player.isInvisible())return;
        var stack=player.getOffhandItem();
        if(!(stack.getItem() instanceof CatalystItem))return;
        long time=player.level().getGameTime();
        float phase=(float)(((time%80)+partialTick)*(Math.PI*2/80));
        pose.pushPose();
        try{
            getParentModel().body.translateAndRotate(pose);
            clasp.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(ATLAS)),light,OverlayTexture.NO_OVERLAY);
            CatalystWaistPose.anchor(pose);
            CatalystRenderer.instance().renderMounted(stack,pose,buffers,light,OverlayTexture.NO_OVERLAY,time,phase);
        }finally{pose.popPose();}
    }
}
