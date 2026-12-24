package com.nightfall.regalia.commander;

import com.nightfall.regalia.client.CommanderClient;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CommanderNet {
    private static final String VERSION="2";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation("nightfall","commander"),
        ()->VERSION,VERSION::equals,VERSION::equals);
    public static final int QUERY=0,PROMOTE=1,SELECT=2,ACTIVATE=3;
    public record Request(int action,int value){}
    public record Sync(CompoundTag data){}
    private static final Map<ServerPlayer,Long> QUERY_TIME=new WeakHashMap<>(),ACTION_TIME=new WeakHashMap<>();
    public static void register(){
        CHANNEL.registerMessage(0,Request.class,(p,b)->{b.writeByte(p.action());b.writeByte(p.value());},
              b->new Request(b.readUnsignedByte(),b.readUnsignedByte()),CommanderNet::handle,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Sync.class,(p,b)->b.writeNbt(p.data()),b->new Sync(b.readNbt()),CommanderNet::receive,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void request(int action,int value){CHANNEL.sendToServer(new Request(action,value));}
    private static void handle(Request req,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();ServerPlayer p=ctx.getSender();
        ctx.enqueueWork(()->{
            if(p==null||p.isSpectator()||!p.isAlive()||req.action()<QUERY||req.action()>ACTIVATE)return;
            long now=CommanderProgress.now(p);
            var limit=req.action()==QUERY?QUERY_TIME:ACTION_TIME;
            if(now-limit.getOrDefault(p,-1000L)<(req.action()==QUERY?5:1))return;
            limit.put(p,now);
            switch(req.action()){
                case PROMOTE->{if(!CommanderProgress.promote(p))p.displayClientMessage(Component.translatable("commander.promotion_failed"),true);}
                case SELECT->CommanderProgress.select(p,req.value());
                case ACTIVATE->{if(!CommanderCombat.activate(p))p.displayClientMessage(Component.translatable("commander.activation_failed"),true);}
                default->{}
            }
            sync(p);
        });
        ctx.setPacketHandled(true);
    }
    private static void receive(Sync sync,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->CommanderClient.accept(sync.data())));
        ctx.setPacketHandled(true);
    }
    /** No client-controlled counters, requirement values, materials or rank. */
    public static CompoundTag snapshot(ServerPlayer p){
        int r=CommanderProgress.rank(p);var req=CommanderRules.requirement(r+1);var tag=new CompoundTag();
        tag.putInt("Rank",r);tag.putInt("Pieces",CommanderProgress.pieces(p));tag.putInt("Kills",CommanderProgress.kills(p));
        tag.putInt("Bosses",CommanderProgress.bosses(p));tag.putInt("Kinds",CommanderProgress.types(p).size());
        tag.putInt("NeedKills",req.kills());tag.putInt("NeedBosses",req.bosses());tag.putInt("NeedKinds",req.kinds());
        tag.putInt("Selected",CommanderProgress.selected(p));tag.putInt("Active",CommanderProgress.active(p));
        tag.putInt("ActiveTicks",CommanderProgress.activeTicks(p));tag.putInt("Cooldown",CommanderProgress.cooldown(p));
        tag.putInt("Revive",CommanderProgress.reviveCooldown(p));tag.putInt("Stacks",CommanderProgress.stacks(p));
        tag.putBoolean("Ready",r<5&&CommanderProgress.full(p)&&CommanderProgress.enough(p,req));
        var list=new ListTag();
        for(var mat:req.materials()){
            var m=new CompoundTag();var item=CommanderRules.item(mat.id());m.putString("Id",mat.id());m.putInt("Need",mat.count());
            m.putInt("Have",CommanderProgress.count(p,item));list.add(m);
        }
        tag.put("Materials",list);
        return tag;
    }
    public static void sync(ServerPlayer p){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Sync(snapshot(p)));}
    private CommanderNet(){}
}
