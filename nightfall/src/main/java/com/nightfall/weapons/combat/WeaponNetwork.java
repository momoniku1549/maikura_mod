package com.nightfall.weapons.combat;
import com.nightfall.weapons.NightfallWeaponsTest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.Optional;

public final class WeaponNetwork {
    private static final String VERSION="3";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(NightfallWeaponsTest.MOD_ID,"skills"),()->VERSION,VERSION::equals,VERSION::equals);
    public record Skill(int action){}
    public record CrystalEffect(int kind,int owner,ResourceLocation dimension,Vec3 origin,Vec3 direction,float range,int resonance,long seed){
        private static void vec(FriendlyByteBuf b,Vec3 p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}
        private static Vec3 vec(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
        static void encode(CrystalEffect m,FriendlyByteBuf b){b.writeByte(m.kind);b.writeVarInt(m.owner);b.writeResourceLocation(m.dimension);vec(b,m.origin);vec(b,m.direction);b.writeFloat(m.range);b.writeByte(m.resonance);b.writeLong(m.seed);}
        static CrystalEffect decode(FriendlyByteBuf b){return new CrystalEffect(b.readUnsignedByte(),b.readVarInt(),b.readResourceLocation(),vec(b),vec(b),b.readFloat(),b.readUnsignedByte(),b.readLong());}
        public boolean valid(){return kind>=0&&kind<=CrystalSignals.BLOOD&&resonance>=0&&resonance<=6&&Float.isFinite(range)&&range>=0&&range<=48
            &&Double.isFinite(origin.x+origin.y+origin.z+direction.x+direction.y+direction.z)&&direction.lengthSqr()<=1.01;}
    }
    public static void init(){
        CHANNEL.registerMessage(0,Skill.class,(m,b)->b.writeByte(m.action()),b->new Skill(b.readUnsignedByte()),(m,c)->{
            var ctx=c.get();ctx.enqueueWork(()->{var p=ctx.getSender();if(p!=null&&p.isAlive()&&!p.isSpectator()){if(m.action()==3)com.nightfall.weapons.BloodBlade.toggle(p);else if(m.action()==0)CombatLogic.activateUltimate(p);else if(m.action()==1)CombatLogic.voidStrike(p);else if(m.action()==2)CombatLogic.startFinisher(p,false);}});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,CrystalEffect.class,CrystalEffect::encode,CrystalEffect::decode,(m,c)->{
            var ctx=c.get();ctx.enqueueWork(()->{if(m.valid())DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->com.nightfall.weapons.client.CrystalEffects.receive(m));});
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public static void send(int action){CHANNEL.sendToServer(new Skill(action));}
    public static void visual(ServerPlayer p,CrystalEffect m){
        var q=m.origin();CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(q.x,q.y,q.z,80,p.level().dimension())),m);
    }
}
