package com.nightfall.weapons.combat;

import com.nightfall.weapons.BloodLink;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Listen only to actual Resharped slashes. Do not hook clicks, cancel
 * combat events or create hitboxes. Each burst shares the crystal FX channel. */
@Mod.EventBusSubscriber(modid="nightfall_weapons_test")
public final class BloodTrail {
    public static final int COLOR=0xffdc082d;
    // Resharped masks the upper byte before applying its own lifetime alpha.
    public static final int SLASH_MARKER=0x6edc082d;
    private static final String ROOT="mods.flammpfeil.slashblade.";
    private static boolean warned;
    private static void warn(Throwable ex){
        if(!warned)com.mojang.logging.LogUtils.getLogger().warn("Resharped trail unavailable",ex);
        warned=true;
    }
    public static boolean swingFlame(ItemStack s){
        return s.getItem() instanceof com.nightfall.weapons.BloodBlade && com.nightfall.weapons.BloodBlade.open(s);
    }
    public static boolean crimson(ItemStack s) {
        return BloodLink.linked(s) || (s.hasTag() && s.getTag().contains("bladeState",10) &&
            "item.nightfall_weapons_test.bloodcrystal_crimson".equals(s.getTag().getCompound("bladeState").getString("translationKey")));
    }
    // A previously saved blade carries its old effect colour in a capability.
    public static void tint(ItemStack s){
        if(!BloodLink.linked(s))return;
        try{
            var type=Class.forName(ROOT+"item.ItemSlashBlade");
            var key=(net.minecraftforge.common.capabilities.Capability<?>)type.getField("BLADESTATE").get(null);
            Object state=s.getCapability(key).resolve().orElse(null);
            if(state!=null){
                var api=Class.forName(ROOT+"capability.slashblade.ISlashBladeState");
                api.getMethod("setColorCode",int.class).invoke(state,COLOR);
                api.getMethod("setEffectColorInverse",boolean.class).invoke(state,false);
            }
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn(ex);}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void spawned(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide())return;
        var entity=event.getEntity();
        var type=entity.getClass();
        if(!type.getName().equals(ROOT+"entity.EntitySlashEffect"))return;
        try{
            if(!(type.getMethod("getShooter").invoke(entity) instanceof ServerPlayer p)
                || !crimson(p.getMainHandItem()))return;
            type.getMethod("setColor",int.class).invoke(entity,SLASH_MARKER);
            float roll=(float)type.getMethod("getRotationRoll").invoke(entity);
            if(!Float.isFinite(roll))return;
            float angle=(roll%360+360)%360;
            CrystalSignals.cast(p,CrystalSignals.BLOOD,p.getEyePosition().add(0,-.32,0),
                p.getLookAngle(),angle/10f,1);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){warn(ex);}
    }
}
