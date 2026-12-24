package com.nightfall.weapons.client;

import com.nightfall.weapons.NightfallWeaponsTest;
import com.nightfall.weapons.combat.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import static com.nightfall.weapons.combat.WeaponState.*;

@Mod.EventBusSubscriber(modid=NightfallWeaponsTest.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class WeaponClient {
    public static Component bloodKey(){return VOID.getTranslatedKeyMessage();}
    private static final ClientInteractionState ACTIVITY=new ClientInteractionState();
    private static net.minecraft.client.multiplayer.ClientLevel trackedLevel;
    private static net.minecraft.client.player.LocalPlayer trackedPlayer;
    private static boolean syncContext(Minecraft mc){
        if(trackedLevel!=mc.level||trackedPlayer!=mc.player){
            ACTIVITY.reset();trackedLevel=mc.level;trackedPlayer=mc.player;
        }
        return mc.level!=null&&mc.player!=null&&mc.player.isAlive()&&!mc.player.isSpectator();
    }
    private static boolean catalyst(Minecraft mc){return mc.player.getOffhandItem().is(NightfallWeaponsTest.CATALYST.get());}
    private static boolean rapier(Minecraft mc){return mc.player.getMainHandItem().is(NightfallWeaponsTest.RAPIER.get());}

    // Only intercept the catalyst's OFF_HAND attempt, after vanilla has tried
    // the main hand. Main-hand food, block placement and other mods are unchanged.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void interaction(InputEvent.InteractionKeyMappingTriggered e){
        var mc=Minecraft.getInstance();
        if(!syncContext(mc)||mc.screen!=null)return;
        long tick=mc.level.getGameTime();
        int phase=catalyst(mc)?finisher(mc.player.getOffhandItem(),tick):FIN_NONE;
        if(e.isAttack()&&(rapier(mc)||catalyst(mc))){
            ACTIVITY.touch(tick);
            // Star phase permits all ordinary main-hand attacks; gathering,
            // windup and recovery do not permit normal damage.
            if(phase!=FIN_NONE&&phase!=FIN_READY){e.setSwingHand(false);e.setCanceled(true);return;}
        }
        if(e.isUseItem()&&phase!=FIN_NONE){
            // Handle the mapped use key before block, entity, or item use.
            boolean fresh=ACTIVITY.catalystAttempt(tick);
            if(fresh&&phase==FIN_READY&&rapier(mc))WeaponNetwork.send(2);
            e.setSwingHand(false);e.setCanceled(true);return;
        }
        if(e.isUseItem()&&e.getHand()==InteractionHand.OFF_HAND&&catalyst(mc)){
            if(!ACTIVITY.catalystAttempt(tick)){
                // Cancelling with the swing flag disabled prevents both the
                // repeat use packet and the item/hand animation.
                e.setSwingHand(false);e.setCanceled(true);
            }
        }
    }
    // Observe actual mapped-key releases, including remapped keyboard use.
    @SubscribeEvent public static void mouseRelease(InputEvent.MouseButton.Post e){
        var mc=Minecraft.getInstance();
        if(e.getAction()==GLFW.GLFW_RELEASE){
            if(mc.options.keyUse.matchesMouse(e.getButton()))ACTIVITY.releaseUse();
            if(mc.options.keyAttack.matchesMouse(e.getButton()))ACTIVITY.releaseAttack();
        }
    }
    @SubscribeEvent public static void keyboardRelease(InputEvent.Key e){
        var mc=Minecraft.getInstance();
        if(e.getAction()==GLFW.GLFW_RELEASE){
            if(mc.options.keyUse.matches(e.getKey(),e.getScanCode()))ACTIVITY.releaseUse();
            if(mc.options.keyAttack.matches(e.getKey(),e.getScanCode()))ACTIVITY.releaseAttack();
        }
    }
    static final KeyMapping ULT=new KeyMapping("key.nightfall.ultimate",KeyConflictContext.IN_GAME,InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_R,"key.categories.nightfall");
    static final KeyMapping VOID=new KeyMapping("key.nightfall.void",KeyConflictContext.IN_GAME,InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_V,"key.categories.nightfall");
    @Mod.EventBusSubscriber(modid=NightfallWeaponsTest.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration{
        @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(NightfallWeaponsTest.BLADE_ENTITY.get(),SummonedBladeRenderer::new);}
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(ULT);e.register(VOID);}
        @SubscribeEvent public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e){
            e.enqueueWork(()->{net.minecraft.client.renderer.item.ItemProperties.register(NightfallWeaponsTest.RAPIER.get(),new net.minecraft.resources.ResourceLocation(NightfallWeaponsTest.MOD_ID,"ready"),
                (stack,level,entity,seed)->{var world=level==null?Minecraft.getInstance().level:level;return world!=null&&combo(stack,world.getGameTime())==5?1F:0F;});
                net.minecraft.client.renderer.item.ItemProperties.register(NightfallWeaponsTest.CATALYST.get(),
                    new net.minecraft.resources.ResourceLocation(NightfallWeaponsTest.MOD_ID,"star"),
                    (stack,level,entity,seed)->{var world=level==null?Minecraft.getInstance().level:level;return world!=null&&starVisible(stack,world.getGameTime())?1F:0F;});
            });
        }
    }
    @SubscribeEvent public static void clientTick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        boolean valid=syncContext(mc);
        if(!mc.options.keyUse.isDown())ACTIVITY.releaseUse();
        if(!mc.options.keyAttack.isDown())ACTIVITY.releaseAttack();
        if(valid){
            long now=mc.level.getGameTime();boolean cat=catalyst(mc),rap=rapier(mc);
            ACTIVITY.equipment(now,cat,rap,mc.player.getInventory().selected,cat&&ultimate(mc.player.getOffhandItem(),now));
        }
        while(ULT.consumeClick())if(valid&&mc.screen==null&&catalyst(mc)){ACTIVITY.touch(mc.level.getGameTime());WeaponNetwork.send(0);}
        while(VOID.consumeClick())if(valid&&mc.screen==null){
            if(mc.player.getMainHandItem().is(NightfallWeaponsTest.BLOOD.get())||com.nightfall.weapons.BloodLink.linked(mc.player.getMainHandItem()))WeaponNetwork.send(3);
            else if(rapier(mc)){ACTIVITY.touch(mc.level.getGameTime());WeaponNetwork.send(1);}
        }
    }
    @SubscribeEvent public static void hud(RenderGuiOverlayEvent.Post e){
        if(!e.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id()))return;
        var mc=Minecraft.getInstance();var p=mc.player;if(!syncContext(mc)||mc.options.hideGui)return;
        var s=p.getOffhandItem();var sword=p.getMainHandItem();boolean cat=s.is(NightfallWeaponsTest.CATALYST.get()),rap=sword.is(NightfallWeaponsTest.RAPIER.get());
        if(!cat&&!rap)return;
        var g=e.getGuiGraphics();long t=mc.level.getGameTime();
        float alpha=ACTIVITY.alpha(t,e.getPartialTick(),cat&&ultimate(s,t));
        // Font treats values with alpha 0..3 as opaque; skip them altogether.
        if(alpha<=4F/255F)return;
        int x=Math.max(4,g.guiWidth()/2-90),y=g.guiHeight()-82;
        // Compact, above hotbar but outside the main armor/health line.
        if(cat){
            boolean over=ultimate(s,t),damaged=broken(s,t);
            int c=over?6:charge(s);
            int stage=finisher(s,t);
            if(stage>=FIN_READY)c=resonance(s,t);
            String label=stage==FIN_GATHER?Component.translatable("hud.nightfall.gather").getString():
                stage==FIN_READY?Component.translatable("hud.nightfall.star",(time(s,FIN_END)-t+19)/20).getString():
                stage==FIN_SLASH||stage==FIN_SLASH_RECOVERY?Component.translatable("msg.nightfall.slash").getString():
                stage==FIN_THRUST||stage==FIN_THRUST_RECOVERY?Component.translatable("msg.nightfall.thrust").getString():
                over?Component.translatable("hud.nightfall.ultimate",(time(s,ULT_END)-t+19)/20).getString():
                damaged?Component.translatable("hud.nightfall.broken",(time(s,BROKEN_END)-t+19)/20).getString():
                Component.translatable("hud.nightfall.mana",c).getString();
            g.drawString(mc.font,label,x,y-10,ClientInteractionState.fade(damaged?0xff9B929E:0xffE0B4FF,alpha),true);
            for(int i=0;i<6;i++){int a=x+i*12;int color=damaged?0xff514854:i<c?(stage>=FIN_READY?0xffe8d6ff:0xffb16df6):0xff40354c;
                g.fill(a,y+2,a+9,y+9,ClientInteractionState.fade(0xcc1c1427,alpha));g.fill(a+2,y,a+7,y+11,ClientInteractionState.fade(color,alpha));g.fill(a,y+3,a+9,y+8,ClientInteractionState.fade(color,alpha));
                if(!damaged&&i<c)g.fill(a+2,y+1,a+4,y+5,ClientInteractionState.fade(0xffe4b9ff,alpha));}
        }
        if(cat&&finisher(s,t)==FIN_READY){
            String hint=Component.translatable("hud.nightfall.star_keys",resonance(s,t),mc.options.keyUse.getTranslatedKeyMessage(),VOID.getTranslatedKeyMessage()).getString();
            g.drawCenteredString(mc.font,hint,g.guiWidth()/2,y-25,ClientInteractionState.fade(0xffF3E3FF,alpha));
        }
        if(rap){
            int c=combo(sword,t),a=cat?x+104:x;
            g.drawString(mc.font,Component.translatable("hud.nightfall.combo",c,WeaponState.level(sword)).getString(),a,y-10,ClientInteractionState.fade(0xffE9D9FF,alpha),true);
            for(int i=0;i<5;i++){int k=a+i*11;g.fill(k,y,k+8,y+10,ClientInteractionState.fade(0xcc21172c,alpha));g.fill(k+2,y+1,k+6,y+9,ClientInteractionState.fade(i<c?0xffc28af8:0xff52465c,alpha));g.fill(k,y+7,k+8,y+9,ClientInteractionState.fade(i<c?0xffcfb57e:0xff52465c,alpha));}
        }
    }
}
