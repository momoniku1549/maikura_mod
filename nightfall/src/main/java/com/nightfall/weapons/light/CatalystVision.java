package com.nightfall.weapons.light;

import com.nightfall.weapons.NightfallWeaponsTest;
import com.nightfall.weapons.combat.CombatLogic;
import com.nightfall.weapons.combat.WeaponState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** Vanilla Night Vision in real darkness, without changing block light or placing blocks.
 * Only manage an effect instance we supplied. Potion/other-mod effects take priority.
 * Refresh before 200 ticks, the vanilla night-vision warning/flicker window. */
@Mod.EventBusSubscriber(modid=NightfallWeaponsTest.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CatalystVision {
    public static final int DURATION=280,REFRESH_AT=230;
    public static final int DARK_ON=7,BRIGHT_OFF=9;
    // Retain state in the one-level hysteresis band (light level 8).
    private static final Set<ServerPlayer> DARK_ACTIVE=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<ServerPlayer,MobEffectInstance> OWNED=new IdentityHashMap<>();
    private static MobEffectInstance applying;
    private CatalystVision(){}
    public static boolean eligible(ItemStack stack,long now){
        return CombatLogic.catalyst(stack)&&!WeaponState.broken(stack,now)&&!WeaponState.starVisible(stack,now);
    }
    private static void clear(ServerPlayer p){
        DARK_ACTIVE.remove(p);
        MobEffectInstance ours=OWNED.remove(p);
        if(ours!=null&&p.getEffect(MobEffects.NIGHT_VISION)==ours&&signature(ours))p.removeEffect(MobEffects.NIGHT_VISION);
    }
    private static boolean signature(MobEffectInstance e){
        return e.getAmplifier()==0 && e.isAmbient() && !e.isVisible() && e.showIcon() && !e.isInfiniteDuration() && e.getDuration()<=DURATION;
    }
    public static void update(ServerPlayer p){
        long now=CombatLogic.now(p);
        ItemStack off=p.getOffhandItem(),main=p.getMainHandItem();
        // Discard the old lamp NBT when the device is held; it has no rendering meaning now.
        if(CombatLogic.catalyst(off))WeaponState.put(off,WeaponState.LAMP,0);
        if(CombatLogic.catalyst(main))WeaponState.put(main,WeaponState.LAMP,0);
        if(!p.isAlive()||p.isSpectator()||!(eligible(off,now)||eligible(main,now))){clear(p);return;}
        // Raw world brightness combines block light and time-adjusted skylight.
        // Night vision and client shaders never feed back into this measurement.
        BlockPos eye=BlockPos.containing(p.getX(),p.getEyeY(),p.getZ());
        if(!p.serverLevel().hasChunkAt(eye)){clear(p);return;}
        int light=p.serverLevel().getMaxLocalRawBrightness(eye);
        if(light>=BRIGHT_OFF){clear(p);return;}
        if(light<=DARK_ON)DARK_ACTIVE.add(p);
        if(!DARK_ACTIVE.contains(p)){clear(p);return;}
        MobEffectInstance current=p.getEffect(MobEffects.NIGHT_VISION);
        MobEffectInstance ours=OWNED.get(p);
        if(current!=null&&(current!=ours||!signature(current))){OWNED.remove(p);return;}
        if(current!=null&&current.getDuration()>REFRESH_AT)return;
        MobEffectInstance grant=new MobEffectInstance(MobEffects.NIGHT_VISION,DURATION,0,true,false,true);
        applying=grant;
        try{
            if(p.addEffect(grant)){
                MobEffectInstance active=p.getEffect(MobEffects.NIGHT_VISION);
                if(active!=null&&signature(active))OWNED.put(p,active);
            }
        }finally{applying=null;}
    }
    /** Forge posts before merging effect durations. Relinquish if a potion or another mod
     * supplies its own night vision, even if vanilla merges into our original instance. */
    @SubscribeEvent public static void external(MobEffectEvent.Added e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getEffectInstance().getEffect()==MobEffects.NIGHT_VISION&&e.getEffectInstance()!=applying)
            OWNED.remove(p);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase==TickEvent.Phase.END&&e.player instanceof ServerPlayer p)update(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void death(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)clear(p);}
    @SubscribeEvent public static void stop(ServerStoppingEvent e){for(ServerPlayer p:new ArrayList<>(OWNED.keySet()))clear(p);OWNED.clear();DARK_ACTIVE.clear();}
}
