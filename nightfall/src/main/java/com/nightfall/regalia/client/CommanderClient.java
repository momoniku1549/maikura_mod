package com.nightfall.regalia.client;

import com.nightfall.regalia.commander.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

public final class CommanderClient {
    public static final KeyMapping MENU=new KeyMapping("key.nightfall.commander_menu",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_J,"key.categories.nightfall");
    public static final KeyMapping SKILL=new KeyMapping("key.nightfall.commander_skill",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_K,"key.categories.nightfall");
    public static CompoundTag snapshot=new CompoundTag();
    public static void accept(CompoundTag d){if(d!=null)snapshot=d;}
    @Mod.EventBusSubscriber(modid="nightfall",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(MENU);e.register(SKILL);}
        @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e){
            for(int i=0;i<3;i++){final int role=i;e.registerLayerDefinition(CommanderSpiritModel.LAYERS[i],()->CommanderSpiritModel.layer(role));}
        }
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){
            e.registerEntityRenderer(CommanderEntities.SPIRIT.get(),SpiritRenderer::new);
        }
    }
    @Mod.EventBusSubscriber(modid="nightfall",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
    public static final class GameEvents {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
            if(e.phase!=TickEvent.Phase.END)return;
            Minecraft mc=Minecraft.getInstance();
            if(mc.player==null){snapshot=new CompoundTag();return;}
            while(MENU.consumeClick())if(mc.screen==null)mc.setScreen(new CommanderScreen());
            while(SKILL.consumeClick())if(mc.screen==null)CommanderNet.request(CommanderNet.ACTIVATE,0);
        }
    }
    private static final class SpiritRenderer extends MobRenderer<CommanderSpirit,CommanderSpiritModel>{
        private static final String[] ROLES={"sword","archer","guard"};
        private static final ResourceLocation[] SKINS=new ResourceLocation[3], EYES=new ResourceLocation[3];
        static {
            for(int i=0;i<3;i++){
                SKINS[i]=new ResourceLocation("nightfall","textures/entity/commander_spirit_"+ROLES[i]+".png");
                EYES[i]=new ResourceLocation("nightfall","textures/entity/commander_spirit_"+ROLES[i]+"_eyes.png");
            }
        }
        private final CommanderSpiritModel[] models=new CommanderSpiritModel[3];
        SpiritRenderer(EntityRendererProvider.Context c){
            super(c,new CommanderSpiritModel(c.bakeLayer(CommanderSpiritModel.LAYERS[0])),.25f);
            models[0]=model;
            for(int i=1;i<3;i++)models[i]=new CommanderSpiritModel(c.bakeLayer(CommanderSpiritModel.LAYERS[i]));
            // Render only the small emissive pixels with the vanilla eyes material.
            // The body is opaque; no custom shader or translucent overlapping shells.
            addLayer(new RenderLayer<CommanderSpirit,CommanderSpiritModel>(this){
                @Override public void render(PoseStack stack,MultiBufferSource buf,int packedLight,CommanderSpirit e,float limb,float amount,float partial,float age,float yaw,float pitch){
                    if(e.isInvisible())return;
                    getParentModel().renderToBuffer(stack,buf.getBuffer(RenderType.eyes(EYES[e.role()])),
                        LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1,1,1,1);
                }
            });
        }
        @Override public void render(CommanderSpirit e,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int packedLight){
            model=models[e.role()];
            super.render(e,yaw,partial,stack,buffers,packedLight);
        }
        @Override protected void scale(CommanderSpirit e,PoseStack stack,float partial){
            // Rise from a compact shadow on the ground. Feet stay anchored; no hitbox change.
            float t=Mth.clamp((e.tickCount+partial)/10f,0f,1f);
            float eased=t*t*(3-2*t);
            float rise=.08f+.92f*eased;
            float width=e.role()==CommanderSpirit.GUARD?1.04f:1f;
            stack.scale(width,rise,width);
        }
        @Override public ResourceLocation getTextureLocation(CommanderSpirit e){return SKINS[e.role()];}
    }
}
