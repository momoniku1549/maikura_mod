package com.nightfall.regalia.commander;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;
import java.util.*;

public final class CommanderSpirit extends PathfinderMob implements IEntityAdditionalSpawnData {
    public static final int SWORD=0,ARCHER=1,GUARD=2;
    private UUID commander;
    private int role,serial,attackWait;
    private long expires;
    private static final EntityDataAccessor<Boolean> AIMING=SynchedEntityData.defineId(CommanderSpirit.class,EntityDataSerializers.BOOLEAN);
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(AIMING,false);}
    public boolean aiming(){return entityData.get(AIMING);}
    private static final DustParticleOptions WISP=new DustParticleOptions(new Vector3f(.48f,.25f,.82f),.65f);
    public int role(){return role;}
    public Optional<UUID> commanderId(){return Optional.ofNullable(commander);}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public void writeSpawnData(FriendlyByteBuf buf){
        buf.writeVarInt(role);buf.writeBoolean(commander!=null);if(commander!=null)buf.writeUUID(commander);
    }
    @Override public void readSpawnData(FriendlyByteBuf buf){
        role=Math.max(0,Math.min(2,buf.readVarInt()));commander=buf.readBoolean()?buf.readUUID():null;
    }
    @Override public Component getName(){
        return hasCustomName()?super.getName():Component.translatable("entity.nightfall.commander_spirit."+switch(role){case ARCHER->"archer";case GUARD->"guard";default->"sword";});
    }
    private static ItemStack displayWeapon(Item item){
        ItemStack stack=new ItemStack(item);
        // Held equipment is a visual prop. It must not add vanilla sword damage
        // on top of the owner's attack attribute.
        stack.getOrCreateTag().put("AttributeModifiers",new ListTag());return stack;
    }
    private void base(Attribute a,double v){
        var attr=getAttribute(a);if(attr!=null&&Math.abs(attr.getBaseValue()-v)>1e-5)attr.setBaseValue(v);
    }
    public void updateCommanderStats(ServerPlayer p,boolean initial){
        var stats=CommanderSpiritStats.from(p,role);
        float oldMax=getMaxHealth(),fraction=oldMax>0?getHealth()/oldMax:1;
        base(Attributes.MAX_HEALTH,stats.health());base(Attributes.ATTACK_DAMAGE,stats.attack());
        base(Attributes.ARMOR,stats.armor());base(Attributes.ARMOR_TOUGHNESS,stats.toughness());
        base(Attributes.MOVEMENT_SPEED,stats.speed());base(Attributes.ATTACK_SPEED,stats.attackSpeed());
        base(Attributes.KNOCKBACK_RESISTANCE,stats.knockback());
        // Updating max HP preserves the existing health fraction, never fully heals a wounded soldier.
        if(initial)setHealth(getMaxHealth());
        else if(Math.abs(getMaxHealth()-oldMax)>1e-5)setHealth(Math.min(getMaxHealth(),getMaxHealth()*Math.max(0,fraction)));
    }
    private int attackInterval(){
        int min=role==ARCHER?16:role==GUARD?10:7;
        return Math.max(min,Math.min(50,(int)Math.round(20/Math.max(.4,getAttributeValue(Attributes.ATTACK_SPEED)))));
    }
    public CommanderSpirit(EntityType<? extends CommanderSpirit> type,Level level){
        super(type,level);xpReward=0;
    }
    @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));}
    public void appoint(ServerPlayer p,int role,int serial,long expires){
        this.commander=p.getUUID();this.role=role;this.serial=serial;this.expires=expires;
        setCanPickUpLoot(false);setPersistenceRequired();setLeftHanded(false);
        setItemSlot(EquipmentSlot.MAINHAND,displayWeapon(role==ARCHER?Items.BOW:role==GUARD?Items.IRON_SWORD:Items.NETHERITE_SWORD));
        if(role==GUARD)setItemSlot(EquipmentSlot.OFFHAND,displayWeapon(Items.SHIELD));
        updateCommanderStats(p,true);
        for(var slot:EquipmentSlot.values())setDropChance(slot,0);
    }
    public void shadowBurst(){
        if(level() instanceof ServerLevel s){
            s.sendParticles(ParticleTypes.SMOKE,getX(),getY()+.2,getZ(),8,.25,.15,.25,.018);
            s.sendParticles(WISP,getX(),getY()+.4,getZ(),8,.3,.4,.3,0);
        }
    }
    public ServerPlayer commander(){
        if(commander==null||!(level() instanceof ServerLevel s))return null;
        return s.getServer().getPlayerList().getPlayer(commander);
    }
    public boolean serves(ServerPlayer p){return commander!=null&&commander.equals(p.getUUID());}
    @Override public boolean isAlliedTo(Entity e){return e==commander()||e instanceof CommanderSpirit s&&Objects.equals(commander,s.commander)||super.isAlliedTo(e);}
    @Override protected boolean shouldDespawnInPeaceful(){return false;}
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override protected void dropEquipment(){}
    @Override protected void dropCustomDeathLoot(DamageSource s,int looting,boolean hit){}
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);if(commander!=null)tag.putUUID("Commander",commander);
        tag.putInt("Role",role);tag.putInt("Serial",serial);tag.putLong("Expires",expires);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);commander=tag.hasUUID("Commander")?tag.getUUID("Commander"):null;
        role=Math.max(0,Math.min(2,tag.getInt("Role")));serial=tag.getInt("Serial");expires=tag.getLong("Expires");
        for(var slot:List.of(EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND)){
            ItemStack stack=getItemBySlot(slot);if(!stack.isEmpty())stack.getOrCreateTag().put("AttributeModifiers",new ListTag());
        }
    }
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel s))return;
        var p=commander();
        if(p==null||p.level()!=s||CommanderProgress.active(p)!=CommanderRules.Skill.LEGION.ordinal()
                ||CommanderProgress.now(p)>=expires||CommanderProgress.data(p).getInt("Serial")!=serial||distanceToSqr(p)>80*80){
            shadowBurst();discard();return;
        }
        if(tickCount%20==0){
            updateCommanderStats(p,false);
            s.sendParticles(WISP,getX(),getY()+.8,getZ(),2,.18,.3,.18,0);
            s.sendParticles(ParticleTypes.SMOKE,getX(),getY()+.08,getZ(),1,.18,.03,.18,.005);
        }
    }
    private boolean targetable(LivingEntity e,ServerPlayer p){
        return e!=null&&e.isAlive()&&CommanderRules.hostile(e)&&!e.isAlliedTo(p)&&!p.isAlliedTo(e)
            &&distanceToSqr(e)<=24*24&&p.distanceToSqr(e)<=24*24&&canAttack(e);
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        var p=commander();if(p==null||p.level()!=level()||!p.isAlive()||CommanderProgress.active(p)!=CommanderRules.Skill.LEGION.ordinal()
                ||CommanderProgress.now(p)>=expires||CommanderProgress.data(p).getInt("Serial")!=serial)return;
        if(attackWait>0)attackWait--;
        if(tickCount%10==0){
            LivingEntity best=p.getLastHurtByMob();
            if(!targetable(best,p))best=p.getLastHurtMob();
            if(!targetable(best,p)){
                best=null;double d=24*24;
                for(var e:level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(20),e->targetable(e,p))){
                    double q=distanceToSqr(e);if(q<d){d=q;best=e;}
                }
            }
            if(!targetable(getTarget(),p)||best!=null)setTarget(best);
            var target=getTarget();
            if(targetable(target,p)){
                getLookControl().setLookAt(target,30,30);
                if(role==ARCHER&&distanceToSqr(target)<12*12&&hasLineOfSight(target))getNavigation().stop();
                else getNavigation().moveTo(target,1.2);
            }else{
                setTarget(null);
                if(distanceToSqr(p)>3.8*3.8)getNavigation().moveTo(p,1.1);else getNavigation().stop();
            }
        }
        LivingEntity target=getTarget();
        boolean valid=targetable(target,p)&&hasLineOfSight(target);
        entityData.set(AIMING,role==ARCHER&&valid&&distanceToSqr(target)<=14*14);
        if(!valid||attackWait>0)return;
        if(role==ARCHER&&distanceToSqr(target)<=14*14){
            Arrow a=new Arrow(level(),this);double dx=target.getX()-getX(),dz=target.getZ()-getZ();
            double dy=target.getY(.5)-a.getY()+Math.hypot(dx,dz)*.15;
            a.setBaseDamage(getAttributeValue(Attributes.ATTACK_DAMAGE)/1.6);a.pickup=AbstractArrow.Pickup.DISALLOWED;a.shoot(dx,dy,dz,1.6f,2);
            level().addFreshEntity(a);swing(net.minecraft.world.InteractionHand.MAIN_HAND);playSound(SoundEvents.SKELETON_SHOOT,.65f,1.05f);
            if(level() instanceof ServerLevel s)s.sendParticles(WISP,a.getX(),a.getY(),a.getZ(),4,.12,.12,.12,0);
            attackWait=attackInterval();
        }else if(role!=ARCHER&&distanceToSqr(target)<=3.1*3.1){
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if(target.hurt(damageSources().mobAttack(this),(float)getAttributeValue(Attributes.ATTACK_DAMAGE))&&level() instanceof ServerLevel s)
                s.sendParticles(WISP,target.getX(),target.getY(.55),target.getZ(),4,.18,.22,.18,0);
            attackWait=attackInterval();
        }
    }
}
