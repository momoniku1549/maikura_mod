package com.nightfall.weapons.combat;

import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Bounded vanilla particle effects: no entities, custom shaders, or per-tick
 * search over the world. All effects use the server-validated strike direction. */
final class FinisherVisuals {
    private static final DustParticleOptions VIOLET=new DustParticleOptions(new Vector3f(.59F,.19F,.94F),1.15F);
    private static final DustParticleOptions WHITE=new DustParticleOptions(new Vector3f(.91F,.82F,1F),.85F);
    private static final DustParticleOptions DARK=new DustParticleOptions(new Vector3f(.30F,.10F,.58F),1.55F);
    private FinisherVisuals(){}
    static Vec3 handAnchor(ServerPlayer p){
        double a=Math.toRadians(p.getYRot()),side=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        return p.position().add(side*.58*Math.cos(a)-.34*Math.sin(a),1.03,side*.58*Math.sin(a)+.34*Math.cos(a));
    }
    private static void dot(ServerLevel l,Vec3 p,DustParticleOptions kind){
        l.sendParticles(kind,p.x,p.y,p.z,1,0,0,0,0);
    }
    static void gatherTrail(ServerLevel l,Vec3 p){
        l.sendParticles(VIOLET,p.x,p.y,p.z,3,.10,.10,.10,0);
        l.sendParticles(ParticleTypes.END_ROD,p.x,p.y,p.z,1,.04,.04,.04,.02);
    }
    static void materialize(ServerPlayer p){
        var at=handAnchor(p);var l=p.serverLevel();
        l.sendParticles(WHITE,at.x,at.y,at.z,24,.17,.23,.17,0);
        l.sendParticles(ParticleTypes.END_ROD,at.x,at.y,at.z,10,.15,.18,.15,.05);
    }
    static void charge(ServerPlayer p,int phase,double a){
        Vec3 hand=handAnchor(p);ServerLevel l=p.serverLevel();
        // Six lights spiral inward to the dark core. Sparse rings on the thrust.
        double radius=.60-.40*a;
        for(int i=0;i<6;i++){
            double phi=i*Math.PI/3+a*7.0;
            dot(l,hand.add(Math.cos(phi)*radius,Math.sin(phi)*radius,.09*Math.sin(phi*2)),i%2==0?WHITE:VIOLET);
        }
        if(phase==WeaponState.FIN_THRUST){
            Vec3 f=p.getViewVector(1);dot(l,p.getEyePosition().add(0,-.15,0).add(f.scale(.9+a)),WHITE);
        }
    }
    static Vec3 horizontal(ServerPlayer p){
        return Vec3.directionFromRotation(0,p.getYRot()).normalize();
    }
    static void release(ServerPlayer p,boolean thrust,Vec3 origin,Vec3 direction,double range){
        ServerLevel l=p.serverLevel();
        l.sendParticles(ParticleTypes.FLASH,origin.x,origin.y,origin.z,1,0,0,0,0);
        l.sendParticles(VIOLET,origin.x,origin.y,origin.z,10,.24,.20,.24,.03);
        if(thrust){
            Vec3 end=origin.add(direction.scale(range));
            l.sendParticles(ParticleTypes.END_ROD,end.x,end.y,end.z,10,.18,.18,.18,.06);
        }
    }
    static void sweep(ServerLevel l,Vec3 origin,Vec3 forward,double radius){
        // Sparse vanilla fallback accents; crystal mesh carries the visible wave.
        for(double side:new double[]{-.72,0,.72}){
            Vec3 q=origin.add(forward.scale(radius*Math.sqrt(1-side*side)))
                .add(new Vec3(forward.z,0,-forward.x).scale(radius*side));
            l.sendParticles(VIOLET,q.x,q.y,q.z,2,.07,.07,.07,0);
        }
    }
    static void collapse(ServerPlayer p){
        var at=handAnchor(p);
        p.serverLevel().sendParticles(ParticleTypes.END_ROD,at.x,at.y,at.z,8,.18,.20,.18,.07);
        p.serverLevel().sendParticles(DARK,at.x,at.y,at.z,18,.22,.24,.22,.01);
    }
}
