package com.nightfall.weapons.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server only sends one bounded visual message per action, not an entity or
 * individual network particle for every crystal. Damage remains server-owned. */
public final class CrystalSignals {
    public static final int CHARGE_SLASH=0, CHARGE_THRUST=1, SLASH=2, THRUST=3, RAPIER=4, DAGGER=5, COLLAPSE=6, BLOOD=7;
    private CrystalSignals(){}
    public static void cast(ServerPlayer p,int kind,Vec3 origin,Vec3 direction,double range,int resonance){
        if(p instanceof net.minecraftforge.common.util.FakePlayer)return;
        WeaponNetwork.visual(p,new WeaponNetwork.CrystalEffect(kind,p.getId(),p.level().dimension().location(),
            origin,direction.normalize(),(float)Math.max(0,Math.min(48,range)),Math.max(0,Math.min(6,resonance)),p.getRandom().nextLong()));
    }
}
