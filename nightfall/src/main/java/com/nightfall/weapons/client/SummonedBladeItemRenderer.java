package com.nightfall.weapons.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.item.*;
/** Hidden inspection item, uses the same geometry and textures as the summoned entity. */
public final class SummonedBladeItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static SummonedBladeItemRenderer singleton;
    private SummonedBladeItemRenderer(Minecraft mc){super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());}
    public static SummonedBladeItemRenderer instance(){
        if(singleton==null)singleton=new SummonedBladeItemRenderer(Minecraft.getInstance());
        return singleton;
    }
    @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        pose.pushPose();pose.translate(.5,.5,.5);SummonedBladeRenderer.draw(pose,buffers,light);pose.popPose();
    }
}
