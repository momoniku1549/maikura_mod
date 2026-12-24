package com.nightfall.regalia.mantle;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.item.MantleArmorItem;
import com.nightfall.regalia.enchantment.MantleEnchantments;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=NightfallRegalia.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class MantleEvents {
    private static final UUID ARMOR_ID=UUID.fromString("6f9c0175-2101-47ce-8d08-48083a4e15e1");
    private static final UUID SPEED_ID=UUID.fromString("9f049ec1-699f-41f9-a6fa-dd7f6e85a201");
    private record AmbushStrike(Entity target,int tick,int level){}
    private static final Map<ServerPlayer,AmbushStrike> STRIKES=new WeakHashMap<>();
    private static final Map<ServerPlayer,ItemStack> LAST=new WeakHashMap<>();
    private static final Map<ServerPlayer,ShroudState> SHROUD=new WeakHashMap<>();
    private static final Map<ServerPlayer,Boolean> OUR_EFFECT=new WeakHashMap<>();
    public static ShroudState state(ServerPlayer p){return SHROUD.computeIfAbsent(p,k->new ShroudState());}
    public static void applyArmor(ServerPlayer p){
        AttributeInstance a=p.getAttribute(Attributes.ARMOR);
        if(a==null)return;
        ItemStack item=MantleEquipment.get(p);
        int defense=item.getItem() instanceof MantleArmorItem m?m.getDefense():0;
        AttributeModifier old=a.getModifier(ARMOR_ID);
        if(old!=null&&(defense==0||old.getAmount()!=defense)){a.removeModifier(ARMOR_ID);old=null;}
        if(old==null&&defense>0)a.addTransientModifier(new AttributeModifier(ARMOR_ID,"Nightfall outer armor",defense,AttributeModifier.Operation.ADDITION));
    }
    private static boolean shrouded(ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&MantleEquipment.hasShroud(MantleEquipment.get(p))
                &&state(p).active()&&p.hasEffect(MobEffects.INVISIBILITY);
    }
    public static void applyShadowstep(ServerPlayer p){
        AttributeInstance a=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if(a==null)return;
        int level=shrouded(p)?MantleEnchantments.level(MantleEquipment.get(p),MantleEnchantments.SHADOWSTEP):0;
        double bonus=level*.1;
        AttributeModifier old=a.getModifier(SPEED_ID);
        if(old!=null&&(level==0||Math.abs(old.getAmount()-bonus)>1e-6)){a.removeModifier(SPEED_ID);old=null;}
        if(old==null&&level>0)a.addTransientModifier(new AttributeModifier(SPEED_ID,"Nightfall shadowstep",bonus,AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.player instanceof ServerPlayer p))return;
        // Migrate an existing v0.12 mantle from the old chest slot, without deleting it.
        ItemStack legacy=p.getItemBySlot(EquipmentSlot.CHEST);
        if(MantleEquipment.accepts(legacy)){
            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            if(MantleEquipment.get(p).isEmpty())MantleEquipment.set(p,legacy);
            else if(!p.getInventory().add(legacy))p.drop(legacy,false);
        }
        applyArmor(p);
        ItemStack item=MantleEquipment.get(p);
        ItemStack before=LAST.get(p);
        if(before==null||!ItemStack.matches(before,item)){
            LAST.put(p,item.copy());MantleNet.broadcast(p);
        }
        int light=p.level().getMaxLocalRawBrightness(BlockPos.containing(p.getX(),p.getEyeY(),p.getZ()));
        boolean active=state(p).tick(MantleEquipment.hasShroud(item)&&p.isAlive()&&!p.isSpectator(),light,
                MantleEnchantments.level(item,MantleEnchantments.AFTERIMAGE));
        AmbushStrike pending=STRIKES.get(p);
        if(pending!=null&&pending.tick()!=p.tickCount)STRIKES.remove(p);
        MobEffectInstance invis=p.getEffect(MobEffects.INVISIBILITY);
        // Do not modify/revoke potion effects from other sources. Our own short
        // leases expire within 8 ticks when the shroud breaks or the mantle is removed.
        boolean ours=Boolean.TRUE.equals(OUR_EFFECT.get(p));
        if(invis!=null&&(invis.getDuration()>8||!invis.isAmbient()||invis.isVisible()||invis.getAmplifier()!=0)){
            ours=false;OUR_EFFECT.remove(p);
        }
        if(active&&(invis==null||ours&&invis.getDuration()<=4)){
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,8,0,true,false,true));
            OUR_EFFECT.put(p,true);
        }else if(!active&&invis==null)OUR_EFFECT.remove(p);
        applyShadowstep(p);
    }
    private static void disrupt(ServerPlayer p){
        if(MantleEquipment.accepts(MantleEquipment.get(p)))state(p).breakShroud();
        applyShadowstep(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void attack(AttackEntityEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            // The vanilla AttackEntityEvent fires BEFORE the actual damage event.
            // Snapshot only the intended primary target; sweeping damage cannot reuse it.
            STRIKES.remove(p);
            if(shrouded(p)){
                int level=MantleEnchantments.level(MantleEquipment.get(p),MantleEnchantments.AMBUSH);
                if(level>0)STRIKES.put(p,new AmbushStrike(event.getTarget(),p.tickCount,level));
            }
            disrupt(p);
        }
    }
    private static boolean projectile(DamageSource source){
        return source.is(DamageTypeTags.IS_PROJECTILE)&&!source.is(DamageTypeTags.IS_EXPLOSION);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void deflect(LivingAttackEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||event.getAmount()<=0||!projectile(event.getSource())
                ||event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)||!shrouded(p))return;
        int level=MantleEnchantments.level(MantleEquipment.get(p),MantleEnchantments.PHANTOM);
        // Cancel before armor/durability processing. No shroud disruption on defense.
        if(state(p).tryPhantom(level))event.setCanceled(true);
    }
    private static int ambushLevel(ServerPlayer attacker,LivingHurtEvent event){
        if(event.getAmount()<=0||event.getEntity()==attacker)return 0;
        DamageSource source=event.getSource();
        if(source.getDirectEntity()==attacker&&source.is(DamageTypes.PLAYER_ATTACK)){
            AmbushStrike pending=STRIKES.get(attacker);
            if(pending!=null&&pending.tick()==attacker.tickCount&&pending.target()==event.getEntity()){
                STRIKES.remove(attacker);
                return Math.min(pending.level(),MantleEnchantments.level(MantleEquipment.get(attacker),MantleEnchantments.AMBUSH));
            }
            // Alternate direct melee implementations may omit AttackEntityEvent.
            if(shrouded(attacker))return MantleEnchantments.level(MantleEquipment.get(attacker),MantleEnchantments.AMBUSH);
        }else if(projectile(source)&&shrouded(attacker)){
            // A ranged attack consumes the bonus on its first positive damage event.
            return MantleEnchantments.level(MantleEquipment.get(attacker),MantleEnchantments.AMBUSH);
        }
        return 0;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void hurt(LivingHurtEvent event){
        if(event.getSource().getEntity() instanceof ServerPlayer attacker){
            int level=ambushLevel(attacker,event);
            if(level>0)event.setAmount(event.getAmount()*(1f+(5+15*level)/100f));
            disrupt(attacker);
        }
        if(!(event.getEntity() instanceof ServerPlayer p)||event.getAmount()<=0||event.getSource().is(DamageTypeTags.BYPASSES_ARMOR))return;
        ItemStack item=MantleEquipment.get(p);
        if(!MantleEquipment.accepts(item)||!item.isDamageableItem()||p.isCreative())return;
        // Like standard armor durability, one point minimum; Unbreaking is processed by hurtAndBreak.
        item.hurtAndBreak(Math.max(1,(int)(event.getAmount()/4)),p,owner->owner.playSound(SoundEvents.ITEM_BREAK,1,1));
        if(item.isEmpty())MantleEquipment.set(p,ItemStack.EMPTY);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void drops(LivingDropsEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))return;
        ItemStack item=MantleEquipment.get(p).copy();
        MantleEquipment.set(p,ItemStack.EMPTY);
        state(p).breakShroud();applyShadowstep(p);STRIKES.remove(p);
        if(item.isEmpty()||EnchantmentHelper.hasVanishingCurse(item))return;
        ItemEntity drop=new ItemEntity(p.level(),p.getX(),p.getY()+.4,p.getZ(),item);
        drop.setDefaultPickUpDelay();event.getDrops().add(drop);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event){
        Player old=event.getOriginal(),p=event.getEntity();
        MantleEquipment.hidden(p,MantleEquipment.hidden(old));
        if(!event.isWasDeath()||p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))
            MantleEquipment.set(p,MantleEquipment.get(old));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer p){applyArmor(p);MantleNet.send(p,p);}
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event){
        if(event.getEntity() instanceof ServerPlayer p){state(p).breakShroud();applyArmor(p);applyShadowstep(p);MantleNet.send(p,p);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){state(p).breakShroud();applyShadowstep(p);STRIKES.remove(p);}
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer p)MantleNet.broadcast(p);
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking event){
        if(event.getEntity() instanceof ServerPlayer p&&event.getTarget() instanceof ServerPlayer target)MantleNet.send(p,target);
    }
}
