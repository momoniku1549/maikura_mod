package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** Short swept crescent, trailing flame tongues and detached falling sparks.
 * Geometry uses the existing full-bright FX batch and never changes the world. */
public final class BloodFlames {
    private static final int WINE=0x57001b, RED=0xd10923, HOT=0xff4423, CORE=0xffb777;
    private static void vertex(PoseStack p,VertexConsumer out,Vec3 v,int rgb){
        var t=p.last();
        out.vertex(t.pose(),(float)v.x,(float)v.y,(float)v.z)
           .color(rgb>>16,(rgb>>8)&255,rgb&255,255).uv(.875f,.5f)
           .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
           .normal(t.normal(),0,1,0).endVertex();
    }
    private static void band(PoseStack p,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int base,int tip){
        vertex(p,v,a,base);vertex(p,v,b,base);vertex(p,v,c,tip);vertex(p,v,d,tip);
    }
    private static Vec3 ray(Vec3 f,Vec3 side,double angle){
        return f.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
    }
    public static void draw(PoseStack p,VertexConsumer v,Vec3 center,Vec3 f,Vec3 right,Vec3 up,
                            float degrees,long seed,int quality,float age){
        if(age<0||age>=10||quality<=0)return;
        double angle=Math.toRadians(degrees);
        Vec3 side=right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
        Vec3 normal=up.scale(Math.cos(angle)).subtract(right.scale(Math.sin(angle)));
        double life=age/10,fade=1-life*life;
        double radius=1.34+.64*(1-Math.exp(-.42*age));
        double sweep=Math.min(1,.28+age*.32);
        int steps=14+quality*6;
        Vec3 lastBase=null,lastMid=null,lastRim=null;
        for(int i=0;i<=steps;i++){
            double t=i/(double)steps, a=(t*sweep-.5)*2.42;
            double taper=Math.sin(Math.PI*t),w=(.012+.113*taper)*fade;
            Vec3 dir=ray(f,side,a);
            Vec3 mid=center.add(dir.scale(radius)).add(normal.scale(-.24+.09*taper));
            Vec3 edge=mid.add(normal.scale(.28*w)).add(dir.scale(.22*w));
            Vec3 root=mid.subtract(normal.scale(w)).subtract(dir.scale(.6*w));
            if(i>0){
                band(p,v,lastBase,root,mid,lastMid,WINE,RED);
                band(p,v,lastMid,mid,edge,lastRim,RED,life<.46?CORE:HOT);
            }
            lastBase=root;lastMid=mid;lastRim=edge;
            if(i==0||i==steps||i%2==0)continue;
            double flicker=.5+.5*Math.sin(i*9.3+age*.78+(seed&127));
            double h=(.14+.38*flicker)*taper*fade;
            Vec3 bend=normal.scale(h*.46).add(0,h*.24,0).add(side.scale(-h*.24));
            Vec3 knee=mid.add(bend);
            Vec3 tip=knee.add(normal.scale(.42*h)).add(0,.34*h,0)
                         .add(side.scale(-h*(.32+.23*Math.sin(i+age))));
            Vec3 width=side.scale(.084*fade*taper), neck=width.scale(.46);
            band(p,v,mid.subtract(width),mid.add(width),knee.add(neck),knee.subtract(neck),HOT,RED);
            band(p,v,knee.subtract(neck),knee.add(neck),tip.add(neck.scale(.04)),tip,RED,WINE);
            double u=(age-.2*(i%7))/9;
            if(u<=0||u>=1)continue;
            Vec3 ember=mid.add(dir.scale(.26*u)).add(side.scale(-.31*u))
                         .add(0,.14+u*(.6+flicker)-.85*u*u,0);
            Vec3 dx=side.scale(.023*(1-u)),dy=normal.scale(.05*(1-u));
            band(p,v,ember.subtract(dy),ember.add(dx),ember.add(dy),ember.subtract(dx),RED,u<.6?CORE:HOT);
        }
    }
}
