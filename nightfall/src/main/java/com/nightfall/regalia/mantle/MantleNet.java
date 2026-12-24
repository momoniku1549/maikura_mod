package com.nightfall.regalia.mantle;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.client.MantleClientSync;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** Server-authoritative equipment. Only creative players can send creative slot edits. */
public final class MantleNet {
    private static final String VERSION="4";
    public static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(NightfallRegalia.MOD_ID,"outer_armor"),()->VERSION,VERSION::equals,VERSION::equals);
    public record Sync(int entityId,ItemStack stack,boolean hidden){}
    public record CreativeEdit(ItemStack stack){}
    public record Visibility(boolean hidden){}
    public static void register(){
        CHANNEL.registerMessage(0,Sync.class,(p,b)->{b.writeVarInt(p.entityId());b.writeItem(p.stack());b.writeBoolean(p.hidden());},
            b->new Sync(b.readVarInt(),b.readItem(),b.readBoolean()),MantleNet::handleSync,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1,CreativeEdit.class,(p,b)->b.writeItem(p.stack()),
            b->new CreativeEdit(b.readItem()),MantleNet::handleCreative,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2,Visibility.class,(p,b)->b.writeBoolean(p.hidden()),
            b->new Visibility(b.readBoolean()),(packet,ctx)->{
                ServerPlayer p=ctx.get().getSender();
                ctx.get().enqueueWork(()->{if(p!=null&&!p.isSpectator()&&MantleEquipment.hidden(p)!=packet.hidden()){
                    MantleEquipment.hidden(p,packet.hidden());broadcast(p);
                }});
                ctx.get().setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    private static void handleSync(Sync packet,Supplier<NetworkEvent.Context> ctx){
        ctx.get().enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->MantleClientSync.accept(packet)));
        ctx.get().setPacketHandled(true);
    }
    private static void handleCreative(CreativeEdit packet,Supplier<NetworkEvent.Context> ctx){
        ServerPlayer p=ctx.get().getSender();
        ctx.get().enqueueWork(()->{
            if(p==null||!p.isCreative()||p.isSpectator())return;
            ItemStack wanted=packet.stack();
            if(!wanted.isEmpty()&&(!MantleEquipment.accepts(wanted)||wanted.getCount()!=1))return;
            MantleEquipment.set(p,wanted);
            p.inventoryMenu.broadcastChanges();
            broadcast(p);
        });
        ctx.get().setPacketHandled(true);
    }
    public static void broadcast(ServerPlayer p){
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new Sync(p.getId(),MantleEquipment.get(p).copy(),MantleEquipment.hidden(p)));
    }
    public static void send(ServerPlayer receiver,ServerPlayer target){
        CHANNEL.send(PacketDistributor.PLAYER.with(()->receiver),new Sync(target.getId(),MantleEquipment.get(target).copy(),MantleEquipment.hidden(target)));
    }
}
