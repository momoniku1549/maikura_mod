package com.nightfall.weapons.combat;

import com.nightfall.weapons.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
import org.joml.Vector3f;
import static com.nightfall.weapons.combat.WeaponState.*;

@Mod.EventBusSubscriber(modid=NightfallWeaponsTest.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CombatLogic {
    private CombatLogic(){}
    private static final String GIVEN="NightfallRapierGranted", OWNER="NightfallUltimateDevice", REACTION="NightfallReactionEnd";
    private static final ResourceKey<DamageType> SKILL=ResourceKey.create(Registries.DAMAGE_TYPE,new ResourceLocation(NightfallWeaponsTest.MOD_ID,"void_magic"));
    private static final ResourceKey<DamageType> DAGGER_STRIKE=ResourceKey.create(Registries.DAMAGE_TYPE,new ResourceLocation(NightfallWeaponsTest.MOD_ID,"dagger_strike"));
    private static final DustParticleOptions PURPLE=new DustParticleOptions(new Vector3f(.62F,.22F,.95F),.9F);
    private static final Map<ServerPlayer,Runtime> RUNTIME=new WeakHashMap<>();
    private static final Map<Projectile,SlowShot> SLOWED=new WeakHashMap<>();
    private record SlowShot(double speed,long until){}
    private static final class Runtime {
        UUID held; long nextNatural,chargeHit,comboHit,skillAt,keyAt,nextBlade;
        int lastFood=-1; float lastSat;
        SummonedBladeEntity[] blades;
        UUID finisherRapier; ServerLevel finisherWorld;
        LivingEntity primary; long primaryTick; boolean charged; float primaryRaw;
        Followup followup; int committedResonance;
        Vec3 waveOrigin=Vec3.ZERO,waveDirection=Vec3.ZERO;
    }
    private record Followup(LivingEntity target,long due,float power,UUID catalyst,UUID rapier){}
    private static Runtime rt(ServerPlayer p){return RUNTIME.computeIfAbsent(p,k->new Runtime());}
    public static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    public static boolean catalyst(ItemStack s){return s.is(NightfallWeaponsTest.CATALYST.get());}
    public static boolean rapier(ItemStack s){return s.is(NightfallWeaponsTest.RAPIER.get());}
    public static ItemStack device(ServerPlayer p){return p.getOffhandItem();}
    private static boolean active(ItemStack s,long t){return catalyst(s)&&!broken(s,t);}
    private static boolean normalAttack(DamageSource source){return source.getEntity() instanceof ServerPlayer && source.getDirectEntity()==source.getEntity()&&source.is(DamageTypes.PLAYER_ATTACK);}
    public static DamageSource specialSource(Player p){return new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SKILL),p);}
    public static DamageSource daggerSource(Player p){return new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAGGER_STRIKE),p);}
    private static void message(Player p,String key,Object... args){p.displayClientMessage(Component.translatable(key,args).withStyle(ChatFormatting.LIGHT_PURPLE),true);}
    private static void sound(ServerPlayer p,SoundEvent event,float pitch){p.serverLevel().playSound(null,p.blockPosition(),event,SoundSource.PLAYERS,.85F,pitch);}
    private static boolean enemy(ServerPlayer p,LivingEntity e){
        return e!=p&&e.isAlive()&&!e.isSpectator()&&!p.isAlliedTo(e)&&!(e instanceof TamableAnimal pet&&pet.isOwnedBy(p))
            &&(e instanceof Enemy||e instanceof Mob m&&m.getTarget()==p);
    }
    private static int killXP(LivingEntity target){return target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon||target instanceof net.minecraft.world.entity.boss.wither.WitherBoss?200:target.getMaxHealth()>=80?30:5;}
    private static boolean validHit(ServerPlayer p,LivingEntity e){return e!=p&&e.isAlive()&&!(e instanceof net.minecraft.world.entity.decoration.ArmorStand)&&!p.isAlliedTo(e);}
    private static List<LivingEntity> targets(ServerPlayer p,double range){
        var v=p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range),e->enemy(p,e)&&p.distanceToSqr(e)<=range*range&&p.hasLineOfSight(e));
        v.sort(Comparator.comparingDouble(p::distanceToSqr));return v;
    }
    public static boolean gain(ServerPlayer p,ItemStack s,long t){
        if(!active(s,t)||ultimate(s,t)||charge(s)>=6)return false;
        int n=charge(s)+1;put(s,CHARGE,n);
        sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.72F+.10F*n);
        if(n==6){sound(p,SoundEvents.AMETHYST_CLUSTER_BREAK,1.25F);message(p,"msg.nightfall.full");}
        return true;
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p instanceof net.minecraftforge.common.util.FakePlayer)return;
        grantStarter(p);
    }
    public static boolean grantStarter(ServerPlayer p){
        var persisted=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if(!persisted.getBoolean(GIVEN)){
            persisted.putBoolean(GIVEN,true);p.getPersistentData().put(Player.PERSISTED_NBT_TAG,persisted);
            var s=new ItemStack(NightfallWeaponsTest.RAPIER.get());
            if(!p.getInventory().add(s))p.drop(s,false);
            message(p,"msg.nightfall.gift");return true;
        }
        return false;
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){
        var old=e.getOriginal().getPersistentData();
        if(old.contains(Player.PERSISTED_NBT_TAG))e.getEntity().getPersistentData().put(Player.PERSISTED_NBT_TAG,old.getCompound(Player.PERSISTED_NBT_TAG).copy());
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){endIfOwned(p,now(p));RUNTIME.remove(p);}}
    @SubscribeEvent public static void dimensionChange(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p)endIfOwned(p,now(p));
    }
    @SubscribeEvent public static void playerDeath(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p)endIfOwned(p,now(p));
        if(normalAttack(e.getSource())&&e.getSource().getEntity() instanceof ServerPlayer p&&rapier(p.getMainHandItem())&&
            (e.getEntity() instanceof Enemy||e.getEntity() instanceof Mob m&&m.getTarget()==p)){
            xp(p.getMainHandItem(),killXP(e.getEntity()));
        }
    }
    private static boolean ownerMatches(ServerPlayer p,ItemStack s){
        var data=p.getPersistentData();return data.hasUUID(OWNER)&&Objects.equals(data.getUUID(OWNER),id(s));
    }
    private static void endIfOwned(ServerPlayer p,long t){
        var data=p.getPersistentData();if(!data.hasUUID(OWNER))return;
        UUID uid=data.getUUID(OWNER);
        Runtime r=rt(p);clearBlades(r);r.finisherRapier=null;r.finisherWorld=null;
        r.waveOrigin=Vec3.ZERO;r.waveDirection=Vec3.ZERO;r.followup=null;r.primary=null;r.charged=false;r.committedResonance=0;
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            var s=p.getInventory().getItem(i);
            if(catalyst(s)&&Objects.equals(id(s),uid)){clearFinisher(s);putTime(s,ULT_END,0);putTime(s,BROKEN_END,t+(repairTicks(s)));put(s,CHARGE,0);break;}
        }
        data.remove(OWNER);data.putLong(REACTION,t+100);p.removeEffect(WeaponEffects.TRANSCEND.get());
        sound(p,SoundEvents.AMETHYST_BLOCK_BREAK,.55F);message(p,"msg.nightfall.broken");rt(p).lastFood=-1;attributes(p,device(p),t);
    }
    public static boolean useCatalyst(ServerPlayer p,boolean temporal){
        long t=now(p);ItemStack s=device(p);
        if(catalyst(s)&&finisher(s,t)!=FIN_NONE){
            return startFinisher(p,false);
        }
        if(!active(s,t)||ultimate(s,t)){message(p,"msg.nightfall.unavailable");return false;}
        String cd=temporal?TIME_CD:IMBUE_CD,end=temporal?TIME_END:IMBUE_END;
        if(time(s,cd)>t){message(p,"msg.nightfall.cooldown");return false;}
        if(!spend(s,temporal?4:2)){message(p,"msg.nightfall.no_charge");return false;}
        putTime(s,cd,t+(temporal?500:400));putTime(s,end,t+(temporal?160:300));
        sound(p,temporal?SoundEvents.AMETHYST_CLUSTER_HIT:SoundEvents.AMETHYST_BLOCK_CHIME,temporal?.55F:1.5F);
        p.serverLevel().sendParticles(PURPLE,p.getX(),p.getY()+1,p.getZ(),24,.65,.65,.65,0);
        attributes(p,s,t);message(p,temporal?"msg.nightfall.temporal":"msg.nightfall.imbued");return true;
    }
    public static void activateUltimate(ServerPlayer p){
        long t=now(p);Runtime r=rt(p);if(t<r.keyAt)return;r.keyAt=t+10;
        ItemStack s=device(p);
        if(!catalyst(s)){message(p,"msg.nightfall.offhand");return;}
        if(ultimate(s,t)&&ownerMatches(p,s)){
            if(finisher(s,t)==FIN_NONE)beginConvergence(p,s,t);
            return;
        }
        if(broken(s,t)||ultimate(s,t)||!spend(s,6)){message(p,"msg.nightfall.no_ultimate");return;}
        clearFinisher(s);var uid=ensureId(s);p.getPersistentData().putUUID(OWNER,uid);putTime(s,ULT_END,t+600);putTime(s,BROKEN_END,t+600+(repairTicks(s)));
        putTime(s,IMBUE_END,0);putTime(s,TIME_END,0);r.nextBlade=t+15;ensureBlades(p,s,r,t);r.lastFood=p.getFoodData().getFoodLevel();r.lastSat=p.getFoodData().getSaturationLevel();
        addIcon(p,WeaponEffects.TRANSCEND.get(),600);sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.5F);sound(p,SoundEvents.BEACON_ACTIVATE,1.5F);
        attributes(p,s,t);message(p,"msg.nightfall.ultimate");p.serverLevel().sendParticles(PURPLE,p.getX(),p.getY()+1,p.getZ(),50,1,1,1,.01);
    }
    private static void addIcon(ServerPlayer p,net.minecraft.world.effect.MobEffect effect,int duration){
        var instance=new MobEffectInstance(effect,duration,0,false,false,true);instance.setCurativeItems(List.of());p.addEffect(instance);
    }
    private static void beam(ServerLevel level,Vec3 from,Vec3 to,int count){
        for(int i=0;i<=count;i++){Vec3 q=from.lerp(to,i/(double)count);level.sendParticles(PURPLE,q.x,q.y,q.z,1,.025,.025,.025,0);}
    }
    private static float pierce(LivingEntity target,float damage,double fraction,float magic){
        // Numerically invert vanilla armor reduction, so % armor ignored remains
        // meaningful even for high toughness; enchantments/resistance still apply.
        if(fraction<=0&&magic<=0)return damage;
        float armor=target.getArmorValue(),tough=(float)target.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        if(armor<=0)return damage+magic;
        float desired=CombatRules.getDamageAfterAbsorb(damage,armor*(float)(1-fraction),tough)+magic;
        float lo=0,hi=Math.max(1,damage+magic);
        while(CombatRules.getDamageAfterAbsorb(hi,armor,tough)<desired&&hi<100000)hi*=2;
        for(int i=0;i<18;i++){float mid=(lo+hi)*.5F;if(CombatRules.getDamageAfterAbsorb(mid,armor,tough)<desired)lo=mid;else hi=mid;}
        return hi;
    }
    static boolean magicHit(ServerPlayer p,LivingEntity target,float amount,double pen){
        if(!enemy(p,target))return false;
        return target.hurt(specialSource(p),pierce(target,amount,pen,0));
    }
    private static void clearBlades(Runtime r){
        if(r.blades!=null){for(var sword:r.blades)if(sword!=null&&!sword.isRemoved())sword.discard();r.blades=null;}
    }
    private static void ensureBlades(ServerPlayer p,ItemStack s,Runtime r,long t){
        UUID id=ensureId(s);
        if(r.blades==null)r.blades=new SummonedBladeEntity[6];
        for(int i=0;i<6;i++){
            var blade=r.blades[i];
            if(blade==null||blade.isRemoved()||blade.level()!=p.level()||!blade.isOwnedBy(p,id)){
                if(blade!=null&&!blade.isRemoved())blade.discard();
                r.blades[i]=SummonedBladeEntity.spawn(p,id,i,t);
            }
        }
    }
    private static void launchBlades(ServerPlayer p,ItemStack s,long t,boolean finisher){
        Runtime r=rt(p);ensureBlades(p,s,r,t);
        var list=targets(p,finisher?32:16);
        if(list.isEmpty()&&!finisher)return;
        int amount=0;for(var blade:r.blades)if(blade!=null&&!blade.isRemoved())amount++;
        if(amount==0)return;
        var volley=new SummonedBladeEntity.Volley(p,amount,finisher);
        for(int i=0;i<6;i++){
            var blade=r.blades[i];
            if(blade==null||blade.isRemoved())continue;
            LivingEntity target=list.isEmpty()?null:list.get(i%list.size());
            Vec3 fallback=blade.position().add(BladeLayout.direction(i,p.getYRot()).scale(8));
            if(!blade.launch(target,fallback,volley,t,finisher))volley.complete(null);
        }
        sound(p,finisher?SoundEvents.GENERIC_EXPLODE:SoundEvents.AMETHYST_CLUSTER_HIT,finisher?.8F:1.4F);
    }
    private static void stage(ServerPlayer p,ItemStack s,int phase,long t){
        long end=t+phaseDuration(phase);
        put(s,FIN_PHASE,phase);putTime(s,FIN_END,end);
        // A short grace window permits playerTick to transition after a tick delay.
        putTime(s,ULT_END,end+20);putTime(s,BROKEN_END,end+20+(repairTicks(s)));
        p.removeEffect(WeaponEffects.TRANSCEND.get());addIcon(p,WeaponEffects.TRANSCEND.get(),phaseDuration(phase)+1);
    }
    private static boolean paired(ServerPlayer p,Runtime r){
        ItemStack sword=p.getMainHandItem();
        return r.finisherWorld==p.serverLevel()&&r.finisherRapier!=null&&rapier(sword)&&!RapierItem.broken(sword)
            &&Objects.equals(r.finisherRapier,id(sword));
    }
    private static void beginConvergence(ServerPlayer p,ItemStack s,long t){
        ItemStack sword=p.getMainHandItem();
        if(!rapier(sword)||RapierItem.broken(sword)){message(p,"msg.nightfall.need_rapier");return;}
        Runtime r=rt(p);r.finisherRapier=ensureId(sword);r.finisherWorld=p.serverLevel();r.followup=null;r.primary=null;r.committedResonance=0;
        ensureBlades(p,s,r,t);stage(p,s,FIN_GATHER,t);
        for(var blade:r.blades)if(blade!=null&&!blade.isRemoved())blade.gather(t);
        sound(p,SoundEvents.BEACON_POWER_SELECT,.7F);sound(p,SoundEvents.AMETHYST_BLOCK_RESONATE,.75F);
        message(p,"msg.nightfall.converge");
    }
    /** One server-authoritative choice. NBT phase changes synchronously, so
     * repeated packets, simultaneous V/attack, and late packets cannot double cast. */
    public static boolean startFinisher(ServerPlayer p,boolean thrust){
        long t=now(p);ItemStack s=device(p);Runtime r=rt(p);
        if(!catalyst(s)||!ownerMatches(p,s)||finisher(s,t)!=FIN_READY||time(s,FIN_END)<=t||!paired(p,r))return false;
        r.committedResonance=resonance(s,t);
        r.followup=null;r.primary=null;putTime(s,RESONANCE_END,t+200);
        stage(p,s,thrust?FIN_THRUST:FIN_SLASH,t);
        CrystalSignals.cast(p,thrust?CrystalSignals.CHARGE_THRUST:CrystalSignals.CHARGE_SLASH,p.getEyePosition(),p.getViewVector(1),0,r.committedResonance);
        sound(p,thrust?SoundEvents.WARDEN_SONIC_CHARGE:SoundEvents.EVOKER_CAST_SPELL,thrust?1.2F:.85F);
        message(p,thrust?"msg.nightfall.thrust":"msg.nightfall.slash");
        return true;
    }
    private static void awardFinisher(ServerPlayer p,LivingEntity target,float power,double pen){
        if(magicHit(p,target,power,pen)){
            ItemStack sword=p.getMainHandItem();xp(sword,3);if(!target.isAlive())xp(sword,killXP(target));
            Vec3 q=target.getBoundingBox().getCenter();p.serverLevel().sendParticles(ParticleTypes.CRIT,q.x,q.y,q.z,8,.25,.35,.25,.1);
        }
    }
    private static void strikeFinisher(ServerPlayer p,ItemStack s,Runtime r,long t,boolean thrust){
        if(!paired(p,r)){endIfOwned(p,t);return;}
        // Commit recovery before applying damage (including other mods' events).
        stage(p,s,thrust?FIN_THRUST_RECOVERY:FIN_SLASH_RECOVERY,t);
        Vec3 eye=p.getEyePosition(),origin=eye.add(0,-.25,0);
        Vec3 forward=thrust?p.getViewVector(1).normalize():FinisherVisuals.horizontal(p);
        double range=thrust?48:16;
        if(thrust){
            Vec3 end=origin.add(forward.scale(range));
            var block=p.serverLevel().clip(new ClipContext(origin,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
            range=origin.distanceTo(end);
            final Vec3 stop=end;
            if(range>.05)for(var target:p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(origin,stop).inflate(1.5),e->enemy(p,e))){
                if(target.getBoundingBox().inflate(1.5).clip(origin,stop).isPresent()&&p.hasLineOfSight(target))awardFinisher(p,target,500F*(1+.1F*r.committedResonance),1);
            }
        }else{
            for(var target:targets(p,16)){
                Vec3 delta=target.getBoundingBox().getCenter().subtract(p.position().add(0,1,0));
                if(Math.abs(delta.y)<=3.5&&delta.x*forward.x+delta.z*forward.z>=-1e-6)awardFinisher(p,target,300F*(1+.1F*r.committedResonance),.5);
            }
        }
        r.waveOrigin=origin;r.waveDirection=forward;
        CrystalSignals.cast(p,thrust?CrystalSignals.THRUST:CrystalSignals.SLASH,origin,forward,range,r.committedResonance);
        FinisherVisuals.release(p,thrust,origin,forward,range);
        sound(p,thrust?SoundEvents.WARDEN_SONIC_BOOM:SoundEvents.PLAYER_ATTACK_SWEEP,thrust?1.25F:.6F);
        sound(p,SoundEvents.GENERIC_EXPLODE,thrust?1.15F:.85F);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
    }
    private static boolean tickFinisher(ServerPlayer p,ItemStack s,Runtime r,long t,int phase){
        if(!paired(p,r)){endIfOwned(p,t);return false;}
        long end=time(s,FIN_END);
        switch(phase){
            case FIN_GATHER -> {
                if(t>=end){clearBlades(r);stage(p,s,FIN_READY,t);FinisherVisuals.materialize(p);
                    sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,.65F);sound(p,SoundEvents.AMETHYST_CLUSTER_HIT,1.6F);message(p,"msg.nightfall.star_ready");}
            }
            case FIN_READY -> {
                if(t>=end){collapseVisual(p,s,t);endIfOwned(p,t);return false;}
                if(resonance(s,t)==0&&get(s,RESONANCE)!=0){put(s,RESONANCE,0);putTime(s,RESONANCE_END,0);}
                tickFollowup(p,s,r,t);
            }
            case FIN_SLASH, FIN_THRUST -> {
                if(t>=end)strikeFinisher(p,s,r,t,phase==FIN_THRUST);
                else if(t%3==0)FinisherVisuals.charge(p,phase,phaseProgress(s,t,0));
            }
            case FIN_SLASH_RECOVERY, FIN_THRUST_RECOVERY -> {
                if(t>=end){collapseVisual(p,s,t);endIfOwned(p,t);return false;}
                if(phase==FIN_SLASH_RECOVERY&&t%2==0){
                    double radius=2.5+13.5*phaseProgress(s,t,0);
                    FinisherVisuals.sweep(p.serverLevel(),r.waveOrigin,r.waveDirection,radius);
                }
            }
        }
        return true;
    }
    private static void collapseVisual(ServerPlayer p,ItemStack s,long t){
        CrystalSignals.cast(p,CrystalSignals.COLLAPSE,FinisherVisuals.handAnchor(p),p.getViewVector(1),0,resonance(s,t));
        FinisherVisuals.collapse(p);
    }
    private static boolean dualTarget(ServerPlayer p,LivingEntity e){
        return validHit(p,e)&&!(e instanceof Player)&&!(e instanceof TamableAnimal pet&&pet.isOwnedBy(p));
    }
    private static boolean dualPair(ServerPlayer p,ItemStack s,Runtime r,long t){
        return catalyst(s)&&dualActive(s,t)&&ownerMatches(p,s)&&paired(p,r);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void interceptAttack(AttackEntityEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        long t=now(p);ItemStack s=device(p);Runtime r=rt(p);
        r.primary=null;r.charged=false;r.primaryRaw=0;
        int phase=catalyst(s)?finisher(s,t):FIN_NONE;
        if(phase!=FIN_NONE&&phase!=FIN_READY){e.setCanceled(true);return;}
        if(phase==FIN_READY&&!dualPair(p,s,r,t)){e.setCanceled(true);return;}
        if(phase==FIN_READY&&e.getTarget() instanceof LivingEntity living&&dualTarget(p,living)){
            r.primary=living;r.primaryTick=t;
            // Vanilla still determines first-hit damage and resets attack cooldown.
            // A charged strike grants at most one extra hit; sweeping hits don't.
            r.charged=p.getAttackStrengthScale(.5F)>=.85F&&r.followup==null;
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void interceptMining(PlayerInteractEvent.LeftClickBlock e){
        if(e.getEntity() instanceof ServerPlayer p&&catalyst(device(p))){
            int phase=finisher(device(p),now(p));if(phase!=FIN_NONE&&phase!=FIN_READY)e.setCanceled(true);
        }
    }
    private static void tickFollowup(ServerPlayer p,ItemStack s,Runtime r,long t){
        Followup f=r.followup;if(f==null||t<f.due())return;
        r.followup=null;
        if(t>f.due()+4||!dualPair(p,s,r,t)||!Objects.equals(id(s),f.catalyst())||!Objects.equals(id(p.getMainHandItem()),f.rapier()))return;
        LivingEntity target=f.target();
        double reach=p.getAttributeValue(ForgeMod.ENTITY_REACH.get())+1.25;
        if(!dualTarget(p,target)||target.level()!=p.level()||p.distanceToSqr(target)>reach*reach||!p.hasLineOfSight(target))return;
        // void_magic has bypasses_cooldown, not bypasses_invulnerability. No
        // invulnerableTime resetting, no durability, no extra combo or mastery.
        putTime(s,FOLLOWUP_TICK,t);
        p.swing(net.minecraft.world.InteractionHand.OFF_HAND,true);
        Vec3 q=target.getBoundingBox().getCenter();
        CrystalSignals.cast(p,CrystalSignals.DAGGER,q,p.getViewVector(1),0,resonance(s,t));
        sound(p,SoundEvents.AMETHYST_CLUSTER_HIT,1.65F);
        float before=target.getHealth()+target.getAbsorptionAmount();
        if(target.hurt(specialSource(p),pierce(target,f.power(),.5,0))&&target.getHealth()+target.getAbsorptionAmount()<before){
            int old=resonance(s,t);int next=Math.min(old+1,6);
            put(s,RESONANCE,next);putTime(s,RESONANCE_END,t+160);
            if(old<6&&next==6){sound(p,SoundEvents.AMETHYST_BLOCK_RESONATE,1.4F);message(p,"msg.nightfall.resonance_full");}
        }
    }
    public static void voidStrike(ServerPlayer p){
        long t=now(p);Runtime r=rt(p);
        if(catalyst(device(p))&&finisher(device(p),t)!=FIN_NONE){startFinisher(p,true);return;}
        if(t<r.skillAt)return;r.skillAt=t+10;
        ItemStack sword=p.getMainHandItem();if(!rapier(sword)||RapierItem.broken(sword)||combo(sword,t)<5){message(p,"msg.nightfall.need_combo");return;}
        // Compute before spending; never trust a client target or damage value.
        float power=(float)(p.getAttributeValue(Attributes.ATTACK_DAMAGE)*(1+comboBonus(sword,t))*skillMultiplier(sword));
        double pen=skillPierce(sword);Vec3 eye=p.getEyePosition(),end=eye.add(p.getViewVector(1).scale(skillRange(sword)));
        var block=p.serverLevel().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));if(block.getType()!=HitResult.Type.MISS)end=block.getLocation();
        final Vec3 finish=end;
        put(sword,COMBO,0);putTime(sword,COMBO_END,0);
        for(var target:p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(eye,finish).inflate(.75),e->enemy(p,e))){
            if(target.getBoundingBox().inflate(.75).clip(eye,finish).isPresent()&&p.hasLineOfSight(target)&&magicHit(p,target,power,pen)){xp(sword,3);if(!target.isAlive())xp(sword,killXP(target));}
        }
        beam(p.serverLevel(),eye.add(0,-.2,0),finish,28);sound(p,SoundEvents.TRIDENT_THROW,1.25F);p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);message(p,"msg.nightfall.void");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onHurt(LivingHurtEvent e){
        if(e.getEntity().level().isClientSide)return;
        if(normalAttack(e.getSource())&&e.getSource().getEntity() instanceof ServerPlayer p){
            long t=now(p);ItemStack sword=p.getMainHandItem(),s=device(p);float amt=e.getAmount();
            if(rapier(sword)){if(RapierItem.broken(sword)){e.setCanceled(true);return;}amt*=1+comboBonus(sword,t);}
            if(catalyst(s)&&finisher(s,t)!=FIN_NONE){
                Runtime r=rt(p);
                if(!dualPair(p,s,r,t)){e.setCanceled(true);return;}
                if(r.charged&&r.primaryTick==t&&r.primary==e.getEntity())r.primaryRaw=amt;
            }
            boolean usable=active(s,t);
            double pen=usable&&upgrade(s)>=3?.2:0;float extra=0;
            if(usable&&time(s,IMBUE_END)>t){pen=1-(1-pen)*.8;extra=4;}
            e.setAmount(e.getSource().is(DamageTypeTags.BYPASSES_ARMOR)?amt+extra:pierce(e.getEntity(),amt,pen,extra));
        }
        if(e.getEntity() instanceof ServerPlayer p){
            long t=now(p);var s=device(p);
            if(active(s,t)){
                if(ultimate(s,t)&&(e.getSource().is(DamageTypeTags.IS_FIRE)||e.getSource().is(DamageTypeTags.IS_FALL))){e.setCanceled(true);return;}

            }
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void onDamage(LivingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer defender&&!e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)){
            long t=now(defender);var s=device(defender);
            if(active(s,t)){double reduction=ultimate(s,t)?.50:upgrade(s)>=1?charge(s)*.03:0;e.setAmount((float)(e.getAmount()*(1-reduction)));}
        }
        if(e.getAmount()<=0||!normalAttack(e.getSource())||!(e.getSource().getEntity() instanceof ServerPlayer p)||!validHit(p,e.getEntity()))return;
        long t=now(p);Runtime r=rt(p);ItemStack sword=p.getMainHandItem(),s=device(p);
        if(dualPair(p,s,r,t)&&r.charged&&r.primaryTick==t&&r.primary==e.getEntity()&&r.primaryRaw>0&&r.followup==null){
            r.followup=new Followup(e.getEntity(),t+2,r.primaryRaw*.75F,id(s),id(sword));
            r.charged=false;r.primary=null;
            CrystalSignals.cast(p,CrystalSignals.RAPIER,e.getEntity().getBoundingBox().getCenter(),p.getViewVector(1),0,resonance(s,t));
        }
        if(catalyst(s)&&t>=r.chargeHit&&gain(p,s,t))r.chargeHit=t+10;
        if(rapier(sword)&&t>=r.comboHit){
            int old=combo(sword,t),n=Math.min(5,old+1);put(sword,COMBO,n);putTime(sword,COMBO_END,t+160);r.comboHit=t+8;
            if(enemy(p,e.getEntity()))xp(sword,1);
            if(n==5&&old<5)sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.7F);
        }
    }
    @SubscribeEvent public static void attack(LivingAttackEvent e){
        if(e.getEntity().level().isClientSide)return;
        if(e.getSource().getDirectEntity() instanceof LivingEntity attacker&&attacker.hasEffect(WeaponEffects.TEMPORAL.get())&&attacker.getRandom().nextFloat()<.8F)e.setCanceled(true);
        if(e.getEntity() instanceof ServerPlayer p&&catalyst(device(p))){
            int phase=finisher(device(p),now(p));
            if((phase==FIN_SLASH||phase==FIN_THRUST)&&!e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)){e.setCanceled(true);return;}
        }
        if(e.getEntity() instanceof ServerPlayer p&&ultimate(device(p),now(p))&&catalyst(device(p))&&
            (e.getSource().is(DamageTypeTags.IS_FIRE)||e.getSource().is(DamageTypeTags.IS_FALL)))e.setCanceled(true);
    }
    @SubscribeEvent public static void jump(LivingEvent.LivingJumpEvent e){if(e.getEntity() instanceof ServerPlayer p&&catalyst(device(p))&&ultimate(device(p),now(p))){Vec3 v=p.getDeltaMovement();p.setDeltaMovement(v.x,v.y*1.5,v.z);p.hurtMarked=true;}}
    private static UUID modId(String key){return UUID.nameUUIDFromBytes(("nightfall/"+key).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    private static final UUID DAMAGE_FLAT=modId("damage_flat"),DAMAGE_MULT=modId("damage_mult"),SPEED_FLAT=modId("speed_flat"),SPEED_MULT=modId("speed_mult"),MOVE=modId("move"),REACH=modId("reach"),KB=modId("kb");
    private static void attr(ServerPlayer p,Attribute attr,UUID id,double v,AttributeModifier.Operation op){
        var a=p.getAttribute(attr);if(a==null)return;var old=a.getModifier(id);if(old!=null&&Double.compare(old.getAmount(),v)==0)return;
        if(old!=null)a.removeModifier(id);if(Math.abs(v)>1e-9)a.addTransientModifier(new AttributeModifier(id,"Nightfall ability",v,op));
    }
    private static void attributes(ServerPlayer p,ItemStack s,long t){
        boolean usable=active(s,t),ult=usable&&ultimate(s,t),imb=usable&&time(s,IMBUE_END)>t,time=usable&&time(s,TIME_END)>t;
        int c=usable?(ult?6:charge(s)):0,res=rapier(p.getMainHandItem())?c:0;
        boolean reaction=p.getPersistentData().getLong(REACTION)>t;
        boolean second=ult&&starVisible(s,t)&&rapier(p.getMainHandItem());
        double mult=(usable&&upgrade(s)>=2?1+.05*c:1)*(second?2.5:ult?2:1)*(second?resonancePower(s,t):1)-1;
        attr(p,Attributes.ATTACK_DAMAGE,DAMAGE_FLAT,res*.5,AttributeModifier.Operation.ADDITION);
        attr(p,Attributes.ATTACK_DAMAGE,DAMAGE_MULT,mult,AttributeModifier.Operation.MULTIPLY_TOTAL);
        attr(p,Attributes.ATTACK_SPEED,SPEED_FLAT,res*.1,AttributeModifier.Operation.ADDITION);
        attr(p,Attributes.ATTACK_SPEED,SPEED_MULT,(second?1.75:ult?1.5:imb?1.2:1)*(reaction?.7:1)-1,AttributeModifier.Operation.MULTIPLY_TOTAL);
        attr(p,Attributes.MOVEMENT_SPEED,MOVE,(ult?1.4:time?1.2:1)*(reaction?.8:1)-1,AttributeModifier.Operation.MULTIPLY_TOTAL);
        attr(p,ForgeMod.ENTITY_REACH.get(),REACH,res*.15+(imb?1:0),AttributeModifier.Operation.ADDITION);
        attr(p,Attributes.KNOCKBACK_RESISTANCE,KB,ult?1:0,AttributeModifier.Operation.ADDITION);
    }
    private static void timeField(ServerPlayer p,long t){
        var level=p.serverLevel();
        for(var mob:targets(p,12))mob.addEffect(new MobEffectInstance(WeaponEffects.TEMPORAL.get(),12,0,false,false,true));
        for(var shot:level.getEntitiesOfClass(Projectile.class,p.getBoundingBox().inflate(12),x->x.getOwner() instanceof LivingEntity owner&&enemy(p,owner)&&p.distanceToSqr(x)<=144)){
            var old=SLOWED.get(shot);double speed=old==null?shot.getDeltaMovement().length():old.speed();
            if(old==null){shot.setDeltaMovement(shot.getDeltaMovement().scale(.2));shot.hurtMarked=true;}
            SLOWED.put(shot,new SlowShot(speed,t+8));
        }
        level.sendParticles(PURPLE,p.getX(),p.getY()+.12,p.getZ(),10,3,.04,3,0);
    }
    @SubscribeEvent public static void serverTick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||SLOWED.isEmpty())return;
        long t=e.getServer().overworld().getGameTime();
        for(var it=SLOWED.entrySet().iterator();it.hasNext();){
            var entry=it.next();var shot=entry.getKey();var state=entry.getValue();
            if(shot==null||shot.isRemoved()){it.remove();continue;}
            Vec3 v=shot.getDeltaMovement();
            if(t>=state.until()){if(!shot.onGround()&&v.length()>1e-4){shot.setDeltaMovement(v.scale(Math.min(5,state.speed()/v.length())));shot.hurtMarked=true;}it.remove();}
            else if(!shot.onGround()&&v.length()>state.speed()*.2&&state.speed()>.01)shot.setDeltaMovement(v.normalize().scale(state.speed()*.2));
        }
    }
    @SubscribeEvent public static void playerTick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||!p.isAlive())return;
        long t=now(p);ItemStack s=device(p);Runtime r=rt(p);
        if(r.primaryTick<t){r.primary=null;r.charged=false;}
        if(p.getPersistentData().hasUUID(OWNER)&&(!catalyst(s)||!ownerMatches(p,s)||!ultimate(s,t)))endIfOwned(p,t);
        if(catalyst(s)){
            UUID uid=ensureId(s);
            if(ultimate(s,t)&&!ownerMatches(p,s)){clearFinisher(s);putTime(s,ULT_END,0);putTime(s,BROKEN_END,Math.max(time(s,BROKEN_END),t+(repairTicks(s))));} 
            if(!ultimate(s,t)&&get(s,FIN_PHASE)!=FIN_NONE)clearFinisher(s);
            if(!Objects.equals(r.held,uid)){r.held=uid;r.nextNatural=t+(rechargeTicks(s));}
            if(time(s,BROKEN_END)>0&&time(s,BROKEN_END)<=t){putTime(s,BROKEN_END,0);r.nextNatural=t+(rechargeTicks(s));sound(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.35F);message(p,"msg.nightfall.repaired");}
            if(active(s,t)&&!ultimate(s,t)){
                if(t>=r.nextNatural){gain(p,s,t);r.nextNatural=t+(rechargeTicks(s));}
                if(time(s,IMBUE_END)>t&&!p.hasEffect(WeaponEffects.IMBUE.get()))addIcon(p,WeaponEffects.IMBUE.get(),(int)(time(s,IMBUE_END)-t));
                if(time(s,TIME_END)>t&&t%5==0)timeField(p,t);
            } else r.nextNatural=t+(rechargeTicks(s));
            if(ultimate(s,t)&&ownerMatches(p,s)){
                if(!p.hasEffect(WeaponEffects.TRANSCEND.get()))addIcon(p,WeaponEffects.TRANSCEND.get(),(int)(time(s,ULT_END)-t));
                int phase=finisher(s,t);
                if(phase==FIN_NONE){
                    ensureBlades(p,s,r,t);
                    if(t>=r.nextBlade){launchBlades(p,s,t,false);r.nextBlade=t+30;}
                }else if(!tickFinisher(p,s,r,t,phase)){attributes(p,s,t);return;}
                if(t%20==0){p.heal(2);p.clearFire();p.serverLevel().sendParticles(PURPLE,p.getX(),p.getY()+1,p.getZ(),8,.35,.65,.35,0);}
                var food=p.getFoodData();if(r.lastFood>=0){food.setFoodLevel(Math.max(r.lastFood,food.getFoodLevel()));food.setSaturation(Math.max(r.lastSat,food.getSaturationLevel()));}food.setExhaustion(0);r.lastFood=food.getFoodLevel();r.lastSat=food.getSaturationLevel();
            }
        }else{r.held=null;r.lastFood=-1;}
        if(!active(s,t)||time(s,IMBUE_END)<=t)p.removeEffect(WeaponEffects.IMBUE.get());
        attributes(p,s,t);
    }
}
