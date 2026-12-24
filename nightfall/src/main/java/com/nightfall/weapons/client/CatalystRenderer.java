package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightfall.weapons.NightfallWeaponsTest;
import com.nightfall.weapons.combat.WeaponState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Vanilla entity cutout renderer; animated rigid groups, no GLB parsing,
 * physics, custom shaders, or per-player persistent state. */
public final class CatalystRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation ATLAS=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/item/catalyst_atlas.png");
    private static final ResourceLocation BROKEN=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/item/catalyst_broken.png");
    private static final ResourceLocation RUNES=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/item/catalyst_runes.png");
    private static CatalystRenderer singleton;
    private final CatalystMesh mesh=CatalystMesh.get();
    private CatalystRenderer(Minecraft client) {
        super(client.getBlockEntityRenderDispatcher(),client.getEntityModels());
    }
    public static CatalystRenderer instance() {
        if(singleton==null) singleton=new CatalystRenderer(Minecraft.getInstance());
        return singleton;
    }
    public static boolean held(ItemDisplayContext context) {
        return context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND || context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND ||
            context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }
    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        Minecraft mc=Minecraft.getInstance();
        float phase=0;
        // Game time stays stable while paused; no render-dependent counters.
        if(held(context) && mc.level!=null)
            phase=(float)(((mc.level.getGameTime()%80)+mc.getFrameTime())*(Math.PI*2/80));
        long time=mc.level==null?0:mc.level.getGameTime();
        if(held(context)&&WeaponState.starVisible(stack,time)){
            pose.pushPose();
            try{pose.translate(.5,.5,.5);StarDaggerRenderer.draw(pose,buffers,light,overlay,WeaponState.resonance(stack,time));}
            finally{pose.popPose();}
            return;
        }
        pose.pushPose();
        try {
            CatalystPose.root(pose,phase);
            renderMounted(stack,pose,buffers,light,overlay,time,phase);
        } finally { pose.popPose(); }
    }

    /** The same charge/crystal rendering, with a caller-provided stationary pivot. */
    public void renderMounted(ItemStack stack, PoseStack pose, MultiBufferSource buffers,
            int light,int overlay,long time,float phase) {
        boolean ult=WeaponState.ultimate(stack,time),broken=WeaponState.broken(stack,time);
        int charge=ult?6:WeaponState.charge(stack);
        VertexConsumer v=buffers.getBuffer(RenderType.entityCutoutNoCull(broken?BROKEN:ATLAS));
        mesh.emit(CatalystMesh.HOUSING,pose.last(),v,light,overlay);
        mesh.emit(CatalystMesh.SEAL,pose.last(),v,broken?light:LightTexture.FULL_BRIGHT,overlay);

        // The crystal is fixed relative to the housing (no axial spin).
        int crystalLight=LightTexture.pack(Math.max(5+charge,LightTexture.block(light)),LightTexture.sky(light));
        float tint=broken?.75F:.46F+.09F*charge;
        mesh.emit(CatalystMesh.CORE,pose.last(),v,broken?light:crystalLight,overlay,tint,tint,tint);

        // Separate chip transforms, shared opaque atlas buffer: no new render pass.
        for(int i=0;i<CatalystMesh.SHARD_COUNT;i++) {
            pose.pushPose();
            if(!broken)CatalystPose.shard(pose,i,phase);
            boolean lit=!broken&&i<charge;
            float shardTint=lit?1F:broken?.65F:.32F;
            mesh.emit(CatalystMesh.SHARD_START+i,pose.last(),v,lit?LightTexture.FULL_BRIGHT:light,overlay,shardTint,shardTint,shardTint);
            pose.popPose();
        }

        // Only the tiny engraved subset has a second cutout pass.
        // The opaque crystal uses the base pass and a modest light floor.
        if(!broken&&(charge>0||WeaponState.upgrade(stack)>0)){
            VertexConsumer glow=buffers.getBuffer(RenderType.entityCutoutNoCull(RUNES));
            mesh.emit(CatalystMesh.RUNES,pose.last(),glow,LightTexture.FULL_BRIGHT,overlay);
        }
    }
}
