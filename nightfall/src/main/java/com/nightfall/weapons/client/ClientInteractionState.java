package com.nightfall.weapons.client;

/** Client-only state for the shared HUD and the catalyst's press/release gate.
 * Vanilla retries its use binding every four ticks while held. Only the first
 * offhand catalyst attempt is allowed until release. NBT sync/recharge cannot
 * extend the HUD timer. Pure Java so it can be exercised without a graphics client. */
public final class ClientInteractionState {
    public static final int HOLD_TICKS=100, FADE_TICKS=20;
    private static final long NEVER=Long.MIN_VALUE;
    private long lastActivity=NEVER;
    private boolean catalystPressed, attackPressed, previousCatalyst, previousRapier, previousUltimate;
    private int previousSlot=-1;

    public void reset(){
        lastActivity=NEVER; catalystPressed=false; attackPressed=false; previousCatalyst=false;
        previousRapier=false; previousUltimate=false; previousSlot=-1;
    }
    public void touch(long now){lastActivity=now;}
    public boolean catalystAttempt(long now){
        if(catalystPressed)return false;
        catalystPressed=true;touch(now);return true;
    }
    public void releaseUse(){catalystPressed=false;}
    public boolean finisherAttempt(long now){
        if(attackPressed)return false;
        attackPressed=true;touch(now);return true;
    }
    public void releaseAttack(){attackPressed=false;}
    public void equipment(long now,boolean catalyst,boolean rapier,int slot,boolean ultimate){
        if(catalyst&&!previousCatalyst || rapier&&(!previousRapier||slot!=previousSlot)
                || catalyst&&previousUltimate&&!ultimate)touch(now);
        if(!catalyst&&!rapier)lastActivity=NEVER;
        previousCatalyst=catalyst;previousRapier=rapier;previousSlot=slot;previousUltimate=ultimate;
        // Do not reset the input latch on equipment changes while the button is held.
    }
    public float alpha(long now,float partialTick,boolean ultimate){
        if(ultimate)return 1F;
        if(lastActivity==NEVER)return 0F;
        double age=Math.max(0,now-lastActivity+Math.max(0,Math.min(1,partialTick)));
        if(age<=HOLD_TICKS)return 1F;
        if(age>=HOLD_TICKS+FADE_TICKS)return 0F;
        return (float)(1-(age-HOLD_TICKS)/FADE_TICKS);
    }
    /** ARGB scaling preserves RGB and existing alpha for HUD backgrounds. */
    public static int fade(int argb,float alpha){
        return (argb&0x00ffffff) | (Math.round(((argb>>>24)&255)*Math.max(0,Math.min(1,alpha)))<<24);
    }
}
