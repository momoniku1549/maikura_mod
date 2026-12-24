package com.nightfall.regalia.commander;

import com.nightfall.regalia.NightfallRegalia;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid=NightfallRegalia.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CommanderCombat {
    // One transient modifier per attribute and feature. No item NBT attribute
    // rewriting, no persistent modifiers, no accidental stacking across ticks.
    private static UUID uuid(String s){return UUID.nameUUIDFromBytes(("nightfall:commander/"+s).getBytes(StandardCharsets.UTF_8));}
    private static final UUID ARMOR=uuid("armor"),TOUGH=uuid("toughness"),SPEED=uuid("speed"),ATTACK_SPEED=uuid("attack_speed"),
        HEALTH=uuid("health"),KNOCK=uuid("knockback"),AURA_SPEED=uuid("aura_speed"),AURA_ATTACK_SPEED=uuid("aura_attack_speed"),AURA_KNOCK=uuid("aura_knockback");
    private static final AttributeModifier.Operation ADD=AttributeModifier.Operation.ADDITION,MULT=AttributeModifier.Operation.MULTIPLY_TOTAL;
    static void mod(LivingEntity e,Attribute attr,UUID id,double amount,AttributeModifier.Operation op){
        var a=e.getAttribute(attr);if(a==null)return;
        var old=a.getModifier(id);
        if(old!=null&&Math.abs(old.getAmount()-amount)<1e-9)return;
        if(old!=null)a.removeModifier(id);
        if(Math.abs(amount)>1e-9)a.addTransientModifier(new AttributeModifier(id,"Nightfall commander",amount,op));
    }
    public static void refresh(ServerPlayer p){
        int rank=CommanderProgress.rank(p),pieces=p.isSpectator()||!p.isAlive()?0:CommanderProgress.pieces(p),def=0;
        for(int i=0;i<4;i++)if(pieces>0&&CommanderProgress.wearing(p,CommanderProgress.SLOTS[i])){
            def+=CommanderRules.DEFENSE[rank][i]-CommanderRules.DEFENSE[0][i];
        }
        mod(p,Attributes.ARMOR,ARMOR,def,ADD);
        mod(p,Attributes.ARMOR_TOUGHNESS,TOUGH,pieces*CommanderRules.TOUGHNESS[rank],ADD);
        mod(p,Attributes.ATTACK_SPEED,ATTACK_SPEED,pieces>0&&CommanderProgress.wearing(p,EquipmentSlot.HEAD)?CommanderRules.attackSpeed(rank)/100d:0,MULT);
        mod(p,Attributes.MOVEMENT_SPEED,SPEED,pieces>0&&CommanderProgress.wearing(p,EquipmentSlot.LEGS)?CommanderRules.speed(rank)/100d:0,MULT);
        mod(p,Attributes.MAX_HEALTH,HEALTH,pieces==4?CommanderRules.health(rank):0,ADD);
        mod(p,Attributes.KNOCKBACK_RESISTANCE,KNOCK,CommanderRules.knockback(rank,pieces),ADD);
        if(p.getHealth()>p.getMaxHealth())p.setHealth(p.getMaxHealth());
        if(pieces!=4)CommanderProgress.clearCombat(p);
    }
    static boolean friend(ServerPlayer owner,LivingEntity e){
        return e==owner||owner.isAlliedTo(e)||e.isAlliedTo(owner)||
            e instanceof TamableAnimal t&&owner.getUUID().equals(t.getOwnerUUID())||
            e instanceof CommanderSpirit s&&s.serves(owner);
    }
    static boolean enemy(ServerPlayer p,LivingEntity e){return e!=p&&CommanderRules.hostile(e)&&!friend(p,e);}
    /** Recomputed at 5 Hz; identical effects from nearby commanders never stack. */
    private static final class Aura {
        boolean friendly,command,domain;
        double slow,weak;
    }
    private static final Map<LivingEntity,Aura> AURAS=new WeakHashMap<>();
    private static Aura aura(Entity e){return e instanceof LivingEntity l?AURAS.get(l):null;}
    private static void auraMods(LivingEntity e,Aura a){
        mod(e,Attributes.MOVEMENT_SPEED,AURA_SPEED,a==null?0:-a.slow,MULT);
        mod(e,Attributes.ATTACK_SPEED,AURA_ATTACK_SPEED,a!=null&&a.command?.30:0,MULT);
        mod(e,Attributes.KNOCKBACK_RESISTANCE,AURA_KNOCK,a!=null&&a.command?1:0,ADD);
    }
    public static void updateAuras(MinecraftServer server){updateAuras(server.getPlayerList().getPlayers());}
    /** Split from enumeration so the server GameTests can exercise the same aura logic. */
    public static void updateAuras(Collection<ServerPlayer> players){
        Map<LivingEntity,Aura> next=new IdentityHashMap<>();
        for(ServerPlayer p:players){
            if(!CommanderProgress.full(p)||CommanderProgress.rank(p)<4)continue;
            int active=CommanderProgress.active(p);
            boolean command=active==0,domain=active==1;int r=domain?20:16;
            var entities=new ArrayList<>(p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(r),e->e.isAlive()&&p.distanceToSqr(e)<=r*r));
            if(!entities.contains(p))entities.add(p);
            for(var e:entities){
                double distance=p.distanceToSqr(e);
                if(friend(p,e)&&distance<=256){
                    var a=next.computeIfAbsent(e,k->new Aura());a.friendly=true;a.command|=command;
                }else if(enemy(p,e)){
                    if(distance<=256){
                        var a=next.computeIfAbsent(e,k->new Aura());a.slow=Math.max(a.slow,.20);a.weak=Math.max(a.weak,.20);
                    }
                    if(domain){
                        var a=next.computeIfAbsent(e,k->new Aura());a.domain=true;a.slow=Math.max(a.slow,.60);a.weak=Math.max(a.weak,.40);
                    }
                }
            }
        }
        for(var e:new ArrayList<>(AURAS.keySet()))if(e!=null&&!next.containsKey(e))auraMods(e,null);
        for(var e:next.entrySet())auraMods(e.getKey(),e.getValue());
        AURAS.clear();AURAS.putAll(next);
    }
    static ServerPlayer credit(Entity attacker){
        if(attacker instanceof ServerPlayer p)return p;
        if(attacker instanceof CommanderSpirit s)return s.commander();
        if(attacker instanceof TamableAnimal t&&t.getOwner() instanceof ServerPlayer p)return p;
        if(attacker instanceof net.minecraft.world.entity.projectile.Projectile a&&a.getOwner()!=attacker)return credit(a.getOwner());
        return null;
    }
    static ServerPlayer credit(DamageSource source){var p=credit(source.getEntity());return p!=null?p:credit(source.getDirectEntity());}
    private static boolean active(ServerPlayer p,CommanderRules.Skill s){return CommanderProgress.active(p)==s.ordinal();}
    private static void effect(ServerPlayer p,CommanderRules.Skill skill){
        // Legion should show actual soldiers, not floating enchantment glyphs.
        // A small colored dust wisp is emitted by each soldier instead.
        if(skill==CommanderRules.Skill.LEGION)return;
        var level=p.serverLevel();int n=skill==CommanderRules.Skill.DOMAIN?24:14;
        double radius=skill==CommanderRules.Skill.DOMAIN?20:skill==CommanderRules.Skill.COMMAND?3:1.35;
        for(int i=0;i<n;i++){
            double t=i*Math.PI*2/n+p.tickCount*.03;
            level.sendParticles(skill==CommanderRules.Skill.FORTRESS?ParticleTypes.END_ROD:ParticleTypes.ENCHANT,
                p.getX()+Math.cos(t)*radius,p.getY()+.12,p.getZ()+Math.sin(t)*radius,1,0,.08,0,0);
        }
    }
    public static boolean activate(ServerPlayer p){
        if(!CommanderProgress.full(p)||CommanderProgress.rank(p)!=5||CommanderProgress.cooldown(p)>0||CommanderProgress.active(p)>=0)return false;
        var d=CommanderProgress.data(p);
        var skill=CommanderRules.Skill.from(CommanderProgress.selected(p));long now=CommanderProgress.now(p);
        int serial=d.getInt("Serial")+1;d.putInt("Serial",serial);
        d.putInt("Active",skill.ordinal());d.putLong("SkillUntil",now+skill.seconds*20L);
        // Shared cooldown begins after the active period (cannot switch to bypass).
        d.putLong("SkillReady",now+skill.seconds*20L+skill.cooldown*20);
        if(skill==CommanderRules.Skill.LEGION){
            int spawned=0;
            for(int i=0;i<4;i++){
                var soldier=CommanderEntities.SPIRIT.get().create(p.serverLevel());if(soldier==null)continue;
                int role=i<2?CommanderSpirit.SWORD:i==2?CommanderSpirit.ARCHER:CommanderSpirit.GUARD;
                // Try nearby clear positions, never spawn inside the camera/player or a solid block.
                boolean placed=false;
                for(int j=0;j<12&&!placed;j++){
                    double a=i*Math.PI/2+((j%3)-1)*.33;
                    double radius=1.7+(j/3)*.6;
                    double yy=p.getY()+(j>=9?1:0);
                    soldier.moveTo(p.getX()+Math.cos(a)*radius,yy,p.getZ()+Math.sin(a)*radius,p.getYRot(),0);
                    placed=p.level().noCollision(soldier);
                }
                if(!placed)continue;
                soldier.appoint(p,role,serial,now+skill.seconds*20L);
                if(p.serverLevel().addFreshEntity(soldier)){spawned++;soldier.shadowBurst();}
            }
            if(spawned<4)p.displayClientMessage(Component.translatable("commander.legion.spawned",spawned),false);
        }
        if(skill==CommanderRules.Skill.FORTRESS)cleanse(p);
        p.playSound(SoundEvents.BEACON_ACTIVATE,1,.8f);effect(p,skill);
        updateAuras(p.serverLevel().getServer());
        p.displayClientMessage(Component.translatable("commander.activated",Component.translatable(skill.key())),true);
        return true;
    }
    private static void cleanse(ServerPlayer p){
        for(var e:new ArrayList<>(p.getActiveEffects()))if(e.getEffect().getCategory()==MobEffectCategory.HARMFUL)p.removeEffect(e.getEffect());
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        refresh(p);
        if(!CommanderProgress.full(p))return;
        CommanderProgress.desperate(p);
        int r=CommanderProgress.rank(p),active=CommanderProgress.active(p);
        if(r==5)p.clearFire();
        if(active==2){
            cleanse(p);
            if(p.tickCount%20==0)p.heal(p.getMaxHealth()*.05f);
        }
        if(active>=0&&p.tickCount%20==0)effect(p,CommanderRules.Skill.from(active));
        // Low-cost HUD and GUI state comes from a request; no per-tick packet broadcasting.
    }
    @SubscribeEvent public static void serverTick(TickEvent.ServerTickEvent e){
        if(e.phase==TickEvent.Phase.END&&e.getServer().getTickCount()%4==0)updateAuras(e.getServer());
    }
    @SubscribeEvent public static void equipment(LivingEquipmentChangeEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getSlot().isArmor()){
            refresh(p);
            if(e.getFrom().getItem()!=e.getTo().getItem()&&(e.getFrom().getItem() instanceof com.nightfall.regalia.item.CommanderArmorItem||e.getTo().getItem() instanceof com.nightfall.regalia.item.CommanderArmorItem))
                updateAuras(p.serverLevel().getServer());
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(LivingAttackEvent e){
        var target=e.getEntity();var source=e.getSource();
        if((source.getEntity() instanceof CommanderSpirit s||(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile a&&a.getOwner() instanceof CommanderSpirit))){
            var p=credit(source);
            if(p==null||!enemy(p,target)){e.setCanceled(true);return;}
        }
        if(target instanceof ServerPlayer p&&!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&CommanderProgress.full(p)&&CommanderProgress.rank(p)==5
             &&(CommanderProgress.invulnerable(p)||source.is(DamageTypeTags.IS_FIRE)))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.NORMAL) public static void hurt(LivingHurtEvent e){
        if(e.getAmount()<=0||e.getEntity().level().isClientSide)return;
        var source=e.getSource();var target=e.getEntity();Entity attacker=source.getEntity();
        var a=aura(attacker);var t=aura(target);
        double factor=1;
        if(a!=null&&a.weak>0)factor*=1-a.weak;
        var p=credit(source);
        boolean selfAura=attacker instanceof ServerPlayer self&&CommanderProgress.full(self)&&CommanderProgress.rank(self)>=4;
        boolean selfCommand=attacker instanceof ServerPlayer self&&active(self,CommanderRules.Skill.COMMAND);
        if(selfAura||a!=null&&a.friendly)factor*=1.2;
        if(selfCommand||a!=null&&a.command)factor*=1.5;
        if(p!=null&&p!=target&&!p.isSpectator()){
            int r=CommanderProgress.rank(p),pieces=CommanderProgress.pieces(p);
            if(enemy(p,target)){
                factor*=1+CommanderRules.setAttack(r,pieces);
                if(CommanderProgress.full(p)){
                    factor*=1+.02*CommanderProgress.stacks(p);
                    if(CommanderProgress.desperate(p))factor*=1.5;
                }
            }
        }
        if(t!=null&&t.domain)factor*=1.3;
        if(!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)){
            if(t!=null&&t.command||target instanceof ServerPlayer own&&active(own,CommanderRules.Skill.COMMAND))factor*=.7;
            if(target instanceof ServerPlayer victim&&!victim.isSpectator()){
                int rank=CommanderProgress.rank(victim);
                if(CommanderProgress.wearing(victim,EquipmentSlot.CHEST))factor*=1-CommanderRules.reduction(rank)/100d;
                if(CommanderProgress.desperate(victim))factor*=.7;
                if(active(victim,CommanderRules.Skill.FORTRESS))factor*=.2;
            }
        }
        e.setAmount((float)(e.getAmount()*factor));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void damage(LivingDamageEvent e){
        if(e.getAmount()<=0||e.getEntity().level().isClientSide)return;
        if(e.getEntity() instanceof ServerPlayer p&&CommanderProgress.full(p)&&CommanderProgress.rank(p)==5
                &&!e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)&&e.getAmount()>=p.getHealth()
                &&CommanderProgress.reviveCooldown(p)==0){
            var d=CommanderProgress.data(p);long now=CommanderProgress.now(p);
            d.putLong("ReviveReady",now+3600);d.putLong("InvulnerableUntil",now+100);
            e.setAmount(0);p.setHealth(p.getMaxHealth()*.5f);p.clearFire();
            p.serverLevel().sendParticles(ParticleTypes.TOTEM_OF_UNDYING,p.getX(),p.getY()+1,p.getZ(),45,.45,.7,.45,.15);
            p.playSound(SoundEvents.TOTEM_USE,1,.85f);
            p.displayClientMessage(Component.translatable("commander.revived"),true);return;
        }
        var p=credit(e.getSource());
        if(p!=null&&CommanderProgress.full(p)&&CommanderProgress.rank(p)>=1&&enemy(p,e.getEntity()))CommanderProgress.hit(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e){
        if(e.getEntity().level().isClientSide)return;
        if(e.getEntity() instanceof ServerPlayer v){CommanderProgress.clearCombat(v);return;}
        var p=credit(e.getSource());
        if(p==null&&e.getSource().getEntity()==null)p=credit(e.getEntity().getKillCredit());
        if(p==null||!CommanderProgress.full(p)||!enemy(p,e.getEntity()))return;
        boolean boss=CommanderRules.isBoss(e.getEntity().getType());
        var id=ForgeRegistries.ENTITY_TYPES.getKey(e.getEntity().getType());
        CommanderProgress.recordKill(p,boss,id==null?"unknown":id.toString());
        if(CommanderProgress.rank(p)>=2)p.heal(p.getMaxHealth()*(boss?1:.05f));
        if(boss){
            p.displayClientMessage(Component.translatable("commander.boss_kill",e.getEntity().getType().getDescription(),CommanderProgress.bosses(p)),false);
            p.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1,1);
        }
    }
    @SubscribeEvent public static void fall(LivingFallEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&!p.isSpectator()&&CommanderProgress.wearing(p,EquipmentSlot.FEET)){
            int percent=CommanderRules.fall(CommanderProgress.rank(p));
            if(percent>=100)e.setCanceled(true);else e.setDamageMultiplier(e.getDamageMultiplier()*(1-percent/100f));
        }
    }
    @SubscribeEvent public static void healed(LivingHealEvent e){var a=aura(e.getEntity());if(a!=null&&a.domain)e.setCanceled(true);}
    @SubscribeEvent public static void status(MobEffectEvent.Applicable e){
        if(e.getEntity() instanceof ServerPlayer p&&active(p,CommanderRules.Skill.FORTRESS)
                &&e.getEffectInstance().getEffect().getCategory()==MobEffectCategory.HARMFUL)e.setResult(Event.Result.DENY);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){CommanderProgress.copy(e.getOriginal(),e.getEntity());}
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p){refresh(p);CommanderNet.sync(p);}}
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p){refresh(p);CommanderNet.sync(p);}}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p){CommanderProgress.clearCombat(p);refresh(p);updateAuras(p.serverLevel().getServer());CommanderNet.sync(p);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){CommanderProgress.clearCombat(p);}}
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){AURAS.clear();}
    private CommanderCombat(){}
}
