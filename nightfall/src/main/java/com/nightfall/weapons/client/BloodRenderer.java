package com.nightfall.weapons.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nightfall.weapons.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
public final class BloodRenderer extends BlockEntityWithoutLevelRenderer {
 private static final ResourceLocation WHITE=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/item/blood_surface.png");
 private final BloodMesh mesh=new BloodMesh();
 private BloodRenderer(Minecraft mc){super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());}
 private static class Holder{static final BloodRenderer VALUE=new BloodRenderer(Minecraft.getInstance());}
 public static BloodRenderer instance(){return Holder.VALUE;}
 @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
  Minecraft mc=Minecraft.getInstance();
  float f=mc.level==null?(BloodBlade.open(stack)?1:0):BloodBlade.progress(stack,mc.level.getGameTime(),mc.getFrameTime());
  pose.pushPose();
  try{
   BloodMesh.position(pose,context,f,4*f*(1-f));
   mesh.draw(pose.last(),net.minecraft.client.renderer.entity.ItemRenderer.getFoilBufferDirect(buffers,RenderType.entityCutoutNoCull(WHITE),false,stack.hasFoil()),light,overlay,f,context);
  }finally{pose.popPose();}
 }
}
