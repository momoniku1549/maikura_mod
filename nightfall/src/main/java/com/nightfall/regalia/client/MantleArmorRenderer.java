package com.nightfall.regalia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.RegaliaConfig;
import com.nightfall.regalia.item.MantleArmorItem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.util.RenderUtils;

/** The clasp uses GeckoLib; the mantle and hood are continuous textile surfaces. */
public final class MantleArmorRenderer extends GeoArmorRenderer<MantleArmorItem> {
    private static final ResourceLocation CLOTH = new ResourceLocation(
            NightfallRegalia.MOD_ID,"textures/armor/mantle_weave.png");
    private static final ResourceLocation HOOD_TEXTURE = new ResourceLocation(
            NightfallRegalia.MOD_ID,"textures/armor/hood_weave.png");
    private final Map<LivingEntity, ContinuousMantleMotion> motions = new WeakHashMap<>();

    public MantleArmorRenderer() { super(new MantleArmorModel()); }

    @Override
    protected void applyBoneVisibilityBySlot(EquipmentSlot slot) {
        super.applyBoneVisibilityBySlot(slot);
        if(slot==EquipmentSlot.CHEST)setBoneVisible(head,true);
    }

    @Override
    public void actuallyRender(PoseStack stack, MantleArmorItem animatable, BakedGeoModel bakedModel,
                               RenderType renderType, MultiBufferSource buffers, VertexConsumer buffer,
                               boolean reRender, float partialTick, int light, int overlay,
                               float red,float green,float blue,float alpha) {
        // Render the mirrored brass clasp first. Switching the buffer
        // only after all Gecko cubes have finished avoids stale vertex consumers.
        super.actuallyRender(stack,animatable,bakedModel,renderType,buffers,buffer,reRender,
                partialTick,light,overlay,red,green,blue,alpha);
        if(reRender||buffers==null||currentSlot!=EquipmentSlot.CHEST||body==null
                ||body.isHidden()||!(currentEntity instanceof LivingEntity wearer)||baseModel==null)return;
        renderHood(stack,buffers,light,overlay,red,green,blue,alpha);
        ContinuousMantleMesh mesh=MantleMeshResources.get();
        if(mesh==null)return;
        ContinuousMantleMotion motion=motions.computeIfAbsent(wearer,unused -> new ContinuousMantleMotion());
        mesh.update(motion.update(input(wearer,partialTick)));
        stack.pushPose();
        try{
            // The same transforms as GeoArmorRenderer.actuallyRender + body
            // subtree, including the independent body pose and crouch offsets.
            stack.translate(0,1.5f,0);
            stack.scale(-1,-1,1);
            prepareBonePath(stack,body);
            VertexConsumer cloth=ItemRenderer.getArmorFoilBuffer(buffers,
                    RenderType.entityCutoutNoCull(CLOTH),false,currentStack.hasFoil());
            PoseStack.Pose p=stack.last();
            for(int i=0;i<mesh.emittedVertexCount();i++){
                int v=mesh.index(i);
                cloth.vertex(p.pose(),mesh.position(v,0),mesh.position(v,1),mesh.position(v,2))
                    .color(red,green,blue,alpha).uv(mesh.uv(v,0),mesh.uv(v,1))
                    .overlayCoords(overlay).uv2(light)
                    .normal(p.normal(),mesh.normal(v,0),mesh.normal(v,1),mesh.normal(v,2)).endVertex();
            }
        } finally {stack.popPose();}
    }
    private void renderHood(PoseStack stack,MultiBufferSource buffers,int light,int overlay,
                            float red,float green,float blue,float alpha){
        HoodMesh hood=MantleMeshResources.getHood();
        if(hood==null||head==null||head.isHidden())return;
        stack.pushPose();
        try{
            stack.translate(0,1.5f,0);
            stack.scale(-1,-1,1);
            // Use the real head and body transforms. The upper hood tracks the head,
            // the lower collar tracks the shoulders and its middle blends both spaces.
            stack.pushPose();
            Matrix4f headPose;
            try{
                prepareBonePath(stack,head);
                headPose=new Matrix4f(stack.last().pose());
            }finally{stack.popPose();}
            prepareBonePath(stack,body);
            hood.update(new Matrix4f(stack.last().pose()).invert().mul(headPose));
            VertexConsumer fabric=ItemRenderer.getArmorFoilBuffer(buffers,
                    RenderType.entityCutoutNoCull(HOOD_TEXTURE),false,currentStack.hasFoil());
            PoseStack.Pose p=stack.last();
            for(int i=0;i<hood.emittedVertexCount();i++){
                int v=hood.index(i);
                fabric.vertex(p.pose(),hood.position(v,0),hood.position(v,1),hood.position(v,2))
                    .color(red,green,blue,alpha).uv(hood.uv(v,0),hood.uv(v,1))
                    .overlayCoords(overlay).uv2(light)
                    .normal(p.normal(),hood.normal(v,0),hood.normal(v,1),hood.normal(v,2)).endVertex();
            }
        }finally{stack.popPose();}
    }
    private static void prepareBonePath(PoseStack stack,GeoBone b){
        if(b.getParent()!=null)prepareBonePath(stack,b.getParent());
        RenderUtils.prepMatrixForBone(stack,b);
    }
    private ContinuousMantleMotion.Input input(LivingEntity wearer,float partialTick) {
        Vec3 delta=wearer.getDeltaMovement();
        double dx=wearer.getX()-wearer.xo,dz=wearer.getZ()-wearer.zo,dy=wearer.getY()-wearer.yo;
        double len=Math.hypot(dx,dz);
        if(!Double.isFinite(len)||len>1.5||len<.0001){dx=delta.x;dz=delta.z;}
        if(!Double.isFinite(dy)||Math.abs(dy)>1.5||Math.abs(dy)<.0001)dy=delta.y;
        double yaw=Math.toRadians(Mth.rotLerp(partialTick,wearer.yBodyRotO,wearer.yBodyRot));
        return new ContinuousMantleMotion.Input(wearer.tickCount+(double)partialTick,
                -dx*Math.sin(yaw)+dz*Math.cos(yaw),dx*Math.cos(yaw)+dz*Math.sin(yaw),dy,
                Math.toDegrees(baseModel.rightLeg.xRot),Math.toDegrees(baseModel.leftLeg.xRot),
                wearer.isSprinting(),wearer.isCrouching(),wearer.onGround(),wearer.isSwimming(),
                wearer.isFallFlying(),wearer.isSleeping(),wearer.getId()*.381,
                RegaliaConfig.CLOTH_STRENGTH.get(),RegaliaConfig.CLOTH_MOTION.get());
    }
}
