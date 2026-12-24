package com.nightfall.regalia.client;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.mantle.MantleEquipment;
import com.nightfall.regalia.mantle.MantleSlot;
import com.nightfall.regalia.mantle.SlotPosition;
import static com.nightfall.regalia.mantle.MantleSlotLayout.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=NightfallRegalia.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class MantleSlotGui {
    private static Slot creativeSlot(CreativeModeInventoryScreen screen){
        if(!screen.isInventoryOpen())return null;
        var player=Minecraft.getInstance().player;if(player==null)return null;
        // Identify the wrapper by the actual backing inventory, not a fixed index.
        var inventory=MantleEquipment.inventory(player);
        for(Slot slot:screen.getMenu().slots)
            if(slot.container==inventory&&slot.getSlotIndex()==0)return slot;
        return null;
    }
    private static void position(net.minecraft.client.gui.screens.Screen screen){
        if(screen instanceof CreativeModeInventoryScreen creative){
            Slot slot=creativeSlot(creative);
            if(slot!=null)SlotPosition.move(slot,CREATIVE_X,CREATIVE_Y);
        }
    }
    private static Slot outerSlot(AbstractContainerScreen<?> screen){
        if(screen instanceof CreativeModeInventoryScreen creative)return creativeSlot(creative);
        if(screen instanceof InventoryScreen)for(Slot s:screen.getMenu().slots)if(s instanceof MantleSlot)return s;
        return null;
    }
    private static boolean eyeHit(AbstractContainerScreen<?> screen,Slot slot,double x,double y){
        int bx=screen.getGuiLeft()+slot.x-12,by=screen.getGuiTop()+slot.y+3;
        return x>=bx&&x<bx+10&&y>=by&&y<by+10;
    }
    @SubscribeEvent public static void click(ScreenEvent.MouseButtonPressed.Pre e){
        if(e.getButton()!=0||!(e.getScreen() instanceof AbstractContainerScreen<?> screen))return;
        Slot slot=outerSlot(screen);var p=Minecraft.getInstance().player;
        if(slot==null||p==null||!eyeHit(screen,slot,e.getMouseX(),e.getMouseY())||!screen.getMenu().getCarried().isEmpty())return;
        com.nightfall.regalia.mantle.MantleNet.CHANNEL.sendToServer(new com.nightfall.regalia.mantle.MantleNet.Visibility(!MantleEquipment.hidden(p)));
        e.setCanceled(true);
    }
    @SubscribeEvent public static void initialized(ScreenEvent.Init.Post e){position(e.getScreen());}
    @SubscribeEvent public static void beforeRender(ScreenEvent.Render.Pre e){position(e.getScreen());}
    // Draw just the one-pixel recessed frame; leave item, hover, clicks,
    // dragging and game-provided slot icons to the real menu slot.
    @SubscribeEvent public static void frame(ScreenEvent.Render.Post e){
        if(!(e.getScreen() instanceof AbstractContainerScreen<?> screen))return;
        var player=Minecraft.getInstance().player;if(player==null)return;
        Slot slot=null;
        if(screen instanceof InventoryScreen){
            for(Slot s:screen.getMenu().slots)if(s instanceof MantleSlot){slot=s;break;}
        }else if(screen instanceof CreativeModeInventoryScreen creative&&creative.isInventoryOpen()){
            slot=creativeSlot(creative);
            if(slot!=null&&(slot.x!=CREATIVE_X||slot.y!=CREATIVE_Y))return;
        }
        if(slot==null)return;
        int x=screen.getGuiLeft()+slot.x,y=screen.getGuiTop()+slot.y;
        GuiGraphics g=e.getGuiGraphics();
        int ex=x-12,ey=y+3;
        boolean hidden=MantleEquipment.hidden(player);
        g.fill(ex,ey,ex+10,ey+10,0xff25252d);
        g.fill(ex+1,ey+1,ex+9,ey+9,0xff53545c);
        // Small pixel-art eye; crossed out when hidden.
        int ink=hidden?0xffb5a2b5:0xffebe5f5;
        g.fill(ex+3,ey+3,ex+7,ey+4,ink);g.fill(ex+2,ey+4,ex+8,ey+6,ink);
        g.fill(ex+3,ey+6,ex+7,ey+7,ink);g.fill(ex+4,ey+4,ex+6,ey+6,0xff303040);
        if(hidden)for(int i=1;i<9;i++)g.fill(ex+i,ey+i,ex+i+1,ey+i+1,0xffc4819d);
        if(eyeHit(screen,slot,e.getMouseX(),e.getMouseY()))
            g.renderTooltip(Minecraft.getInstance().font,Component.translatable(hidden?"slot.nightfall.show":"slot.nightfall.hide"),e.getMouseX(),e.getMouseY());
        g.fill(x-1,y-1,x+17,y,0xff373737);g.fill(x-1,y,x,y+17,0xff373737);
        g.fill(x,y+16,x+17,y+17,0xffffffff);g.fill(x+16,y,x+17,y+16,0xffffffff);
        if(!slot.hasItem()&&screen.getMenu().getCarried().isEmpty()&&e.getMouseX()>=x&&e.getMouseX()<x+16&&e.getMouseY()>=y&&e.getMouseY()<y+16)
            g.renderTooltip(Minecraft.getInstance().font,Component.translatable("slot.nightfall.outer_armor"),e.getMouseX(),e.getMouseY());
    }
}
