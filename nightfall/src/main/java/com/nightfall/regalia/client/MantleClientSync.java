package com.nightfall.regalia.client;
import com.nightfall.regalia.mantle.MantleEquipment;
import com.nightfall.regalia.mantle.MantleNet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
public final class MantleClientSync {
    private MantleClientSync(){}
    public static void accept(MantleNet.Sync packet){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=null&&mc.level.getEntity(packet.entityId()) instanceof Player p){MantleEquipment.set(p,packet.stack());MantleEquipment.hidden(p,packet.hidden());}
        else if(mc.player!=null&&mc.player.getId()==packet.entityId()){MantleEquipment.set(mc.player,packet.stack());MantleEquipment.hidden(mc.player,packet.hidden());}
    }
}
