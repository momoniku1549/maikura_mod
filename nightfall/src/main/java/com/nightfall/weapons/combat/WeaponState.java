package com.nightfall.weapons.combat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import java.util.UUID;

/** Stack-persistent state. Reading does not mutate the stack. All mutations are server-side. */
public final class WeaponState {
    private WeaponState() {}
    public static final String LAMP="LampLevel", CHARGE="Charge", UPGRADE="Upgrade", XP="Experience", COMBO="Combo", COMBO_END="ComboEnd",
        COMBO_UP="ComboUpgrade", SKILL_UP="SkillUpgrade", IMBUE_END="ImbueEnd", IMBUE_CD="ImbueCooldown",
        TIME_END="TimeEnd", TIME_CD="TimeCooldown", ULT_END="UltimateEnd", BROKEN_END="BrokenEnd", ID="DeviceId", FIN_PHASE="FinisherPhase", FIN_END="FinisherEnd", RESONANCE="StarResonance", RESONANCE_END="StarResonanceEnd", FOLLOWUP_TICK="StarFollowupTick";
    // Server-owned phase; values are stable for equipment NBT synchronization.
    public static final int FIN_NONE=0, FIN_GATHER=1, FIN_READY=2, FIN_SLASH=3, FIN_THRUST=4, FIN_SLASH_RECOVERY=5, FIN_THRUST_RECOVERY=6;
    public static final int GATHER_TICKS=18, READY_TICKS=1200, SLASH_TICKS=10, THRUST_TICKS=30, RECOVERY_TICKS=8;
    public static int finisher(ItemStack s,long now){
        return ultimate(s,now)?Mth.clamp(get(s,FIN_PHASE),FIN_NONE,FIN_THRUST_RECOVERY):FIN_NONE;
    }
    public static boolean starVisible(ItemStack s,long now){return finisher(s,now)>=FIN_READY;}
    public static int phaseDuration(int phase){return switch(phase){
        case FIN_GATHER->GATHER_TICKS;case FIN_READY->READY_TICKS;case FIN_SLASH->SLASH_TICKS;case FIN_THRUST->THRUST_TICKS;
        case FIN_SLASH_RECOVERY,FIN_THRUST_RECOVERY->RECOVERY_TICKS;default->1;};}
    public static float phaseProgress(ItemStack s,long now,float partial){
        int phase=finisher(s,now);return Mth.clamp(1F-(time(s,FIN_END)-now-partial)/phaseDuration(phase),0F,1F);
    }
    public static int resonance(ItemStack s,long now){
        return starVisible(s,now)&&time(s,RESONANCE_END)>now?Mth.clamp(get(s,RESONANCE),0,6):0;
    }
    public static float resonancePower(ItemStack s,long now){return 1F+.1F*resonance(s,now);}
    public static boolean dualActive(ItemStack s,long now){return finisher(s,now)==FIN_READY&&time(s,FIN_END)>now;}
    public static float daggerSwing(ItemStack s,long now,float partial){
        long start=time(s,FOLLOWUP_TICK);return start>0?Mth.clamp((now-start+partial)/6F,0F,1F):1F;
    }
    public static void clearFinisher(ItemStack s){put(s,FIN_PHASE,0);putTime(s,FIN_END,0);put(s,RESONANCE,0);putTime(s,RESONANCE_END,0);putTime(s,FOLLOWUP_TICK,0);}
    private static final String ROOT="Nightfall";
    private static final CompoundTag EMPTY=new CompoundTag();
    private static CompoundTag read(ItemStack s) { var t=s.getTag();return t==null||!t.contains(ROOT,10)?EMPTY:t.getCompound(ROOT); }
    private static CompoundTag write(ItemStack s) { return s.getOrCreateTagElement(ROOT); }
    public static int get(ItemStack s,String k){return read(s).getInt(k);}
    public static long time(ItemStack s,String k){return read(s).getLong(k);}
    public static void put(ItemStack s,String k,int v){if(get(s,k)!=v)write(s).putInt(k,v);}
    public static void putTime(ItemStack s,String k,long v){if(time(s,k)!=v)write(s).putLong(k,v);}
    public static UUID id(ItemStack s){var t=read(s);return t.hasUUID(ID)?t.getUUID(ID):null;}
    public static UUID ensureId(ItemStack s){UUID id=id(s);if(id==null){id=UUID.randomUUID();write(s).putUUID(ID,id);}return id;}
    // Six target positions, quantized to 1/32 block; sent via ordinary equipment NBT.
    public static void bladeStrike(ItemStack s,long tick,int[] points){if(points.length!=18)throw new IllegalArgumentException();write(s).putIntArray("BladeTargets",points);putTime(s,"BladeTick",tick);}
    public static int[] bladeTargets(ItemStack s){return read(s).getIntArray("BladeTargets");}
    public static int charge(ItemStack s){return Mth.clamp(get(s,CHARGE),0,6);}
    public static int upgrade(ItemStack s){return Mth.clamp(get(s,UPGRADE),0,5);}
    public static int comboUp(ItemStack s){return Mth.clamp(get(s,COMBO_UP),0,5);}
    public static int skillUp(ItemStack s){return Mth.clamp(get(s,SKILL_UP),0,5);}
    public static int combo(ItemStack s,long now){return time(s,COMBO_END)>now?Mth.clamp(get(s,COMBO),0,5):0;}
    public static boolean ultimate(ItemStack s,long now){return time(s,ULT_END)>now;}
    public static boolean broken(ItemStack s,long now){return !ultimate(s,now)&&time(s,BROKEN_END)>now;}
    public static int repairTicks(ItemStack s){return upgrade(s)==5?1800:2400;}
    public static int rechargeTicks(ItemStack s){return upgrade(s)>=4?60:100;}
    // Increasing cost: level n -> n+1 costs 20+4(n-1) XP; cap at level 100.
    public static int threshold(int level){int n=Mth.clamp(level,1,100)-1;return 20*n+2*n*(n-1);}
    public static int xp(ItemStack s){return Mth.clamp(get(s,XP),0,threshold(100));}
    public static int level(ItemStack s){int xp=xp(s),lo=1,hi=100;while(lo<hi){int mid=(lo+hi+1)/2;if(threshold(mid)<=xp)lo=mid;else hi=mid-1;}return lo;}
    public static void xp(ItemStack s,int amount){put(s,XP,Math.min(threshold(100),xp(s)+Math.max(0,amount)));}
    public static double base(ItemStack s){return 9+(level(s)-1)*.1;}
    public static double comboBonus(ItemStack s,long now){return combo(s,now)*(.10+.02*comboUp(s));}
    public static double skillMultiplier(ItemStack s){return 5+.5*skillUp(s);}
    public static double skillRange(ItemStack s){return 20+2*skillUp(s);}
    public static double skillPierce(ItemStack s){return .50+.05*skillUp(s);}
    public static boolean spend(ItemStack s,int n){int x=charge(s);if(x<n)return false;put(s,CHARGE,x-n);return true;}
}
