package com.nightfall.regalia.mantle;

/** Server tick state: darkness 7/9 hysteresis and independent projectile cooldown. */
public final class ShroudState {
    private int darkTicks,cooldown,brightTicks,phantomCooldown;
    private boolean active;
    public boolean tick(boolean equipped,int light){return tick(equipped,light,0);}
    public boolean tick(boolean equipped,int light,int afterimageLevel){
        if(cooldown>0)cooldown--;
        if(phantomCooldown>0)phantomCooldown--;
        if(!equipped){active=false;darkTicks=0;brightTicks=0;return false;}
        if(active){
            if(light<9){brightTicks=0;return true;}
            int grace=40*Math.max(0,Math.min(3,afterimageLevel));
            if(brightTicks++>=grace){breakShroud();return false;}
            return true;
        }
        if(cooldown>0||light>7){darkTicks=0;return false;}
        if(++darkTicks>=20){active=true;darkTicks=0;brightTicks=0;}
        return active;
    }
    public boolean tryPhantom(int level){
        if(!active||level<1||phantomCooldown>0)return false;
        phantomCooldown=20*(13-3*Math.min(3,level)); // 10 / 7 / 4 seconds
        return true;
    }
    public void breakShroud(){active=false;darkTicks=0;brightTicks=0;cooldown=60;}
    public boolean active(){return active;}
    public int phantomCooldown(){return phantomCooldown;}
}
