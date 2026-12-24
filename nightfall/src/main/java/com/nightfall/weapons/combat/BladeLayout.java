package com.nightfall.weapons.combat;
import net.minecraft.world.phys.Vec3;
/** Three height tiers on each flank, pointing forwards instead of a vertical fan. */
public final class BladeLayout {
    private BladeLayout(){}
    public static Vec3 offset(int i,float yaw,double tick){
        double angle=Math.toRadians(yaw),side=(i%2==0?-1:1),row=i/2;
        double x=side*(row==1?1.23:row==0?.95:1.02),z=row==0?.32:row==1?.52:.70;
        double y=2.28-row*.59+Math.sin(tick*.095+i*1.47)*.065;
        return new Vec3(x*Math.cos(angle)-z*Math.sin(angle),y,x*Math.sin(angle)+z*Math.cos(angle));
    }
    public static Vec3 direction(int i,float yaw){
        float angle=yaw+(i%2==0?1:-1)*(7+(i/2)*3);
        return Vec3.directionFromRotation((i/2-1)*6,angle);
    }
}
