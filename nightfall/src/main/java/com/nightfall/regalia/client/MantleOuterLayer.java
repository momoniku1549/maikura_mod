package com.nightfall.regalia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.item.MantleArmorItem;
import com.nightfall.regalia.mantle.MantleEquipment;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Separate outer armor layer, after the ordinary armor layers; retains the v0.12 meshes. */
@Mod.EventBusSubscriber(modid=NightfallRegalia.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class MantleOuterLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    private final MantleArmorRenderer outer=new MantleArmorRenderer();
    public MantleOuterLayer(PlayerRenderer parent){super(parent);}
    @SubscribeEvent public static void add(EntityRenderersEvent.AddLayers event){
        for(String skin:event.getSkins()){
            PlayerRenderer renderer=event.getSkin(skin);
            if(renderer!=null){
                renderer.addLayer(new MantleOuterLayer(renderer));
                renderer.addLayer(new WaistCatalystLayer(renderer));
            }
        }
    }
    @Override public void render(PoseStack stack,MultiBufferSource buffers,int light,AbstractClientPlayer player,
              float limbSwing,float limbSwingAmount,float partialTick,float age,float netHeadYaw,float headPitch){
        ItemStack item=MantleEquipment.get(player);
        if(!(item.getItem() instanceof MantleArmorItem mantle)||player.isSpectator()||MantleEquipment.hidden(player)||player.isInvisible())return;
        // Legacy chest rendering is kept for old saved items, but never draw twice.
        if(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MantleArmorItem)return;
        if(player.isInvisible())return;
        stack.pushPose();
        try{
            // A small X/Z clearance when the normal armor layer is occupied.
            // Does not alter the selected unarmored silhouette or leg lengths.
            if(!player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()||!player.getItemBySlot(EquipmentSlot.HEAD).isEmpty())
                stack.scale(1.075f,1f,1.10f);
            outer.prepForRender(player,item,EquipmentSlot.CHEST,getParentModel());
            RenderType type=outer.getRenderType(mantle,outer.getGeoModel().getTextureResource(mantle),buffers,partialTick);
            VertexConsumer consumer=ItemRenderer.getArmorFoilBuffer(buffers,type,false,item.hasFoil());
            outer.defaultRender(stack,mantle,buffers,type,consumer,0,partialTick,light);
        }finally{stack.popPose();}
    }
}
