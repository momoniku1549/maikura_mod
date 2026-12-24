package com.nightfall.weapons.combat;

import com.nightfall.weapons.NightfallWeaponsTest;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;

/** An ephemeral, non-collidable magic sword. Server moves the actual model and
 * applies damage only after its flight reaches a valid target. No AI, pathfinding,
 * inventories, gravity, item drops or saved chunk data. */
public final class SummonedBladeEntity extends Entity {
    public static final int FLIGHT_TICKS=9, RETURN_TICKS=10, FINISH_TICKS=14;
    private static final EntityDataAccessor<Integer> SLOT=SynchedEntityData.defineId(SummonedBladeEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(SummonedBladeEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OWNER_ID=SynchedEntityData.defineId(SummonedBladeEntity.class,EntityDataSerializers.INT);
    public static final int IDLE=0,FLYING=1,RETURNING=2,FINISHING=3,GATHERING=4;
    private ServerPlayer owner;
    private UUID device;
    private LivingEntity target;
    private Volley volley;
    private Vec3 start=Vec3.ZERO, destination=Vec3.ZERO;
    private long began;
    private boolean blocked, reported;
    private int lerpSteps;
    private double lx,ly,lz;
    private float lyaw,lpitch;
    public SummonedBladeEntity(EntityType<? extends SummonedBladeEntity> type,Level world){
        super(type,world);noPhysics=true;setNoGravity(true);
    }
    @Override protected void defineSynchedData(){entityData.define(SLOT,0);entityData.define(PHASE,IDLE);entityData.define(OWNER_ID,-1);}
    @Override protected void readAdditionalSaveData(CompoundTag nbt){}
    @Override protected void addAdditionalSaveData(CompoundTag nbt){}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public boolean shouldBeSaved(){return false;}
    @Override public boolean isPickable(){return false;}
    @Override public boolean isAttackable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canCollideWith(Entity other){return false;}
    @Override public boolean hurt(DamageSource src,float amount){return false;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(1.1);}
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<96*96;}
    public int slot(){return entityData.get(SLOT);}
    public int phase(){return entityData.get(PHASE);}
    public int ownerId(){return entityData.get(OWNER_ID);}
    public boolean isOwnedBy(ServerPlayer p,UUID id){return owner==p&&Objects.equals(device,id);}
    private void phase(int phase){entityData.set(PHASE,phase);}
    public static SummonedBladeEntity spawn(ServerPlayer p,UUID device,int i,long tick){
        var blade=new SummonedBladeEntity(NightfallWeaponsTest.BLADE_ENTITY.get(),p.serverLevel());
        blade.owner=p;blade.device=device;blade.entityData.set(SLOT,i);blade.entityData.set(OWNER_ID,p.getId());
        blade.setPos(blade.anchor(tick));blade.face(BladeLayout.direction(i,p.getYRot()));
        blade.yRotO=blade.getYRot();blade.xRotO=blade.getXRot();
        return p.serverLevel().addFreshEntity(blade)?blade:null;
    }
    private Vec3 anchor(long t){return owner.position().add(BladeLayout.offset(slot(),owner.getYRot(),t));}
    private void face(Vec3 d){
        if(d.lengthSqr()<1e-8)return;
        setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        setXRot((float)Math.toDegrees(Math.atan2(-d.y,Math.sqrt(d.x*d.x+d.z*d.z))));
    }
    private boolean ownerValid(){return owner!=null&&owner.isAlive()&&!owner.isRemoved()&&owner.level()==level();}
    private boolean sessionValid(long t){
        if(!ownerValid())return false;
        var held=owner.getOffhandItem();
        return CombatLogic.catalyst(held)&&Objects.equals(WeaponState.id(held),device)&&WeaponState.ultimate(held,t);
    }
    public void gather(long tick){
        if(isRemoved()||!ownerValid())return;
        if(volley!=null&&!reported)volley.cancel();
        report(false);volley=null;target=null;start=position();began=tick;phase(GATHERING);
    }
    public boolean launch(LivingEntity target,Vec3 fallback,Volley volley,long t,boolean finisher){
        if(isRemoved()||!ownerValid())return false;
        if(this.volley!=null&&!reported)this.volley.cancel();
        report(false); // Replacing an unfinished regular volley cannot award its pending hit.
        this.target=target;this.volley=volley;this.start=position();this.destination=target==null?fallback:target.getBoundingBox().getCenter();
        began=t;blocked=false;reported=false;phase(finisher?FINISHING:FLYING);face(destination.subtract(start));
        return true;
    }
    private void report(boolean success){
        if(volley!=null&&!reported){reported=true;volley.complete(success?target:null);}
    }
    @Override public void remove(RemovalReason reason){
        if(!level().isClientSide)report(false);
        super.remove(reason);
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps,boolean teleport){
        if(teleport){setPos(x,y,z);setRot(yaw,pitch);lerpSteps=0;return;}
        lx=x;ly=y;lz=z;lyaw=yaw;lpitch=pitch;lerpSteps=2;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            if(lerpSteps>0){double f=1D/lerpSteps;setPos(Mth.lerp(f,getX(),lx),Mth.lerp(f,getY(),ly),Mth.lerp(f,getZ(),lz));
                setYRot(Mth.rotLerp((float)f,getYRot(),lyaw));setXRot(Mth.lerp((float)f,getXRot(),lpitch));lerpSteps--;}
            return;
        }
        if(!ownerValid()){discard();return;}
        long t=CombatLogic.now(owner);
        int phase=phase();
        if(phase!=FINISHING&&!sessionValid(t)){discard();return;}
        if(phase==GATHERING){
            if(WeaponState.finisher(owner.getOffhandItem(),t)!=WeaponState.FIN_GATHER){discard();return;}
            double a=Mth.clamp((t-began)/(double)WeaponState.GATHER_TICKS,0,1);
            Vec3 home=FinisherVisuals.handAnchor(owner);
            Vec3 next=start.lerp(home,a*a*(3-2*a));
            Vec3 motion=home.subtract(position());face(motion);setPos(next);
            if(t%3==slot()%3)FinisherVisuals.gatherTrail((ServerLevel)level(),next);
            if(a>=1)discard();
            return;
        }
        if(phase==IDLE){setPos(anchor(t));face(BladeLayout.direction(slot(),owner.getYRot()));return;}
        if(phase==RETURNING){
            double a=Mth.clamp((t-began)/(double)RETURN_TICKS,0,1);
            Vec3 home=anchor(t),next=start.lerp(home,a*a*(3-2*a));
            Vec3 back=home.subtract(position());setPos(next);
            Vec3 idle=BladeLayout.direction(slot(),owner.getYRot());
            face(back.lengthSqr()>.0001?back.normalize().lerp(idle,a):idle);
            if(a>=1){phase(IDLE);face(idle);}
            return;
        }
        int duration=phase==FINISHING?FINISH_TICKS:FLIGHT_TICKS;
        double a=Mth.clamp((t-began)/(double)duration,0,1);
        if(!blocked){
            if(target!=null&&target.isAlive()&&target.level()==level())destination=target.getBoundingBox().getCenter();
            Vec3 next=start.lerp(destination,a*a*(3-2*a));
            Vec3 travel=next.subtract(position());
            if(travel.lengthSqr()>1e-7){
                var clip=level().clip(new ClipContext(position(),next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
                if(clip.getType()!=HitResult.Type.MISS){next=clip.getLocation().subtract(travel.normalize().scale(.03));blocked=true;}
                face(travel);setPos(next);
            }
        }
        if(a>=1){
            boolean near=target!=null&&target.isAlive()&&target.level()==level()&&target.getBoundingBox().inflate(.2).contains(position());
            report(!blocked&&near);
            target=null;volley=null;
            if(phase==FINISHING){discard();return;}
            start=position();began=t;phase(RETURNING);
        }
    }
    /** Aggregate truly arrived blades per enemy, preserving the 0.12 damage
     * calculation and avoiding six invulnerability-frame or armor calculations. */
    static final class Volley{
        private final ServerPlayer owner;
        private final ServerLevel world;
        private final boolean finisher;
        private final LinkedHashMap<LivingEntity,Integer> hits=new LinkedHashMap<>();
        private int remaining;
        private boolean cancelled;
        Volley(ServerPlayer owner,int count,boolean finisher){this.owner=owner;world=owner.serverLevel();remaining=count;this.finisher=finisher;}
        void cancel(){cancelled=true;}
        void complete(LivingEntity hit){
            if(remaining<=0)return;
            if(hit!=null)hits.merge(hit,1,Integer::sum);
            if(--remaining!=0||cancelled||!owner.isAlive()||owner.isRemoved()||owner.level()!=world)return;
            if(!finisher&&(!WeaponState.ultimate(owner.getOffhandItem(),CombatLogic.now(owner))||
                WeaponState.finisher(owner.getOffhandItem(),CombatLogic.now(owner))!=WeaponState.FIN_NONE))return;
            double range=finisher?32:16;
            for(var entry:hits.entrySet()){
                LivingEntity enemy=entry.getKey();
                if(enemy.isAlive()&&owner.distanceToSqr(enemy)<=range*range&&owner.hasLineOfSight(enemy)){
                    if(CombatLogic.magicHit(owner,enemy,(finisher?30F:12F)*entry.getValue(),finisher?.5:0)){
                        Vec3 q=enemy.getBoundingBox().getCenter();
                        world.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,q.x,q.y,q.z,finisher?12:5,.2,.2,.2,.08);
                    }
                }
            }
        }
    }
}
