package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.*;
import com.nightfall.weapons.NightfallWeaponsTest;
import com.nightfall.weapons.combat.WeaponNetwork.CrystalEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import java.util.*;
import static com.nightfall.weapons.combat.CrystalSignals.*;

/** Original faceted opaque 3D effects, rebuilt locally from one seeded packet.
 * No world entities, block changes, transparent sorting or custom shaders.
 * All model streams are loaded once and share a single atlas and buffer. */
@Mod.EventBusSubscriber(modid=NightfallWeaponsTest.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CrystalEffects {
    private static final ResourceLocation TEX=new ResourceLocation(NightfallWeaponsTest.MOD_ID,"textures/item/crystal_fx.png");
    private static final int MAX_BURSTS=24, MAX_SPIKES=54;
    private static final int LIT=LightTexture.FULL_BRIGHT, MID=LightTexture.pack(11,11);
    private static final float[] PURPLE={.70F,.38F,1F}, WHITE={.96F,.96F,1F},
        DARK={.38F,.21F,.68F}, LAVENDER={.82F,.74F,1F}, PEARL={.91F,.88F,1F};
    private static final ArrayList<Burst> BURSTS=new ArrayList<>();
    private static ClientLevel world;
    private static final ArrayList<net.minecraft.client.player.AbstractClientPlayer> AURA=new ArrayList<>();
    private static class Assets {
        static final CatalystMesh MESH=CatalystMesh.load("/assets/nightfall_weapons_test/meshes/crystal_fx.nfm",8);
        static final MultiBufferSource.BufferSource BUFFER=MultiBufferSource.immediate(new BufferBuilder(512*1024));
        static final RenderType TYPE=RenderType.entityCutoutNoCull(TEX);
    }
    private record Spike(Vec3 base,Vec3 axis,float height,float width,int variant,int color,float delay,float azimuth){}
    private static final class Burst {
        final CrystalEffect m; final long start; final int quality; final Vec3 forward,right,up;
        final List<Spike> spikes=new ArrayList<>(); boolean shatterSound;
        Burst(CrystalEffect m,ClientLevel l,int q){
            this.m=m;start=l.getGameTime();quality=q;
            forward=m.direction().lengthSqr()>.01?m.direction().normalize():new Vec3(0,0,1);
            Vec3 side=forward.cross(new Vec3(0,1,0)).normalize();
            right=side.lengthSqr()<.01?new Vec3(1,0,0):side;
            up=right.cross(forward).normalize();
            Random rng=new Random(m.seed());
            if(m.kind()==SLASH){
                int n=Math.min(MAX_SPIKES,12+q*8+m.resonance()*3);
                for(int i=0;i<n;i++){
                    double angle=-Math.PI/2+Math.PI*(i+.25+rng.nextDouble()*.5)/n;
                    // Stagger rows, not a perfectly uniform ring. Clusters rise along
                    // two expanding arcs and the intervening fan.
                    double r=3.0+12.5*(.3+.7*rng.nextDouble());
                    Vec3 lateral=right.scale(Math.sin(angle));
                    Vec3 pos=m.origin().add(forward.scale(r*Math.cos(angle))).add(lateral.scale(r));
                    Vec3 base=ground(l,pos);if(base==null)continue;
                    float height=(float)(1.45+rng.nextDouble()*1.9+.25*m.resonance());
                    Vec3 axis=new Vec3(lateral.x*.31+(rng.nextDouble()-.5)*.25,1,lateral.z*.31+(rng.nextDouble()-.5)*.25).normalize();
                    spikes.add(new Spike(base,axis,height,(float)(.19+.12*rng.nextDouble()+height*.075),i%8,palette(i,m.resonance()),(float)(r*.48+rng.nextDouble()*2),rng.nextFloat()*6.28F));
                }
            }else if(m.kind()==THRUST){
                int n=Math.min(MAX_SPIKES,Math.max(1,(int)(m.range()*(.35+.19*q)+m.resonance())));
                if(m.range()>.2)for(int i=0;i<n;i++){
                    double d=(i+.3)/n*m.range(),a=d*1.7+rng.nextDouble()*.8;
                    Vec3 outward=right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                    Vec3 base=m.origin().add(forward.scale(d)).add(outward.scale(.18+rng.nextDouble()*.45));
                    Vec3 axis=outward.add(forward.scale(.5)).normalize();
                    float h=(float)(.5+rng.nextDouble()*.85+m.resonance()*.13);
                    spikes.add(new Spike(base,axis,h,h*.18F,i%8,palette(i,m.resonance()),(float)(d/Math.max(.1,m.range())*7+3),rng.nextFloat()*6.28F));
                }
            }
        }
        int duration(){return switch(m.kind()){case CHARGE_SLASH->10;case CHARGE_THRUST->30;case SLASH,THRUST->52;case RAPIER,DAGGER->9;case BLOOD->10;default->22;};}
        private static int palette(int i,int r){return r>=6&&i%5==0?2:r>=3&&i%3==0?1:i%4==0?3:0;}
        private static Vec3 ground(ClientLevel l,Vec3 p){
            if(!l.hasChunkAt(BlockPos.containing(p)))return null;
            var mc=Minecraft.getInstance();if(mc.player==null)return null;
            HitResult hit=l.clip(new ClipContext(p.add(0,3,0),p.add(0,-7,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
            return hit.getType()==HitResult.Type.BLOCK?hit.getLocation().add(0,.018,0):null;
        }
    }
    private CrystalEffects(){}
    public static void receive(CrystalEffect m){
        var mc=Minecraft.getInstance();var l=mc.level;
        if(l==null||!l.dimension().location().equals(m.dimension())||!m.valid())return;
        if(world!=l){BURSTS.clear();world=l;}
        int quality=CrystalOptions.QUALITY.get();
        if(quality<=0)return;
        if(m.kind()==BLOOD){
            // A local swing is a fallback for vanilla attacks. A native slash
            // supplies the true roll and supersedes the same swing.
            for(int i=BURSTS.size()-1;i>=0;i--){
                Burst old=BURSTS.get(i);
                if(old.m.kind()!=BLOOD||old.m.owner()!=m.owner()||l.getGameTime()-old.start>2)continue;
                if(m.resonance()==0||old.m.resonance()>0)return;
                BURSTS.remove(i);
            }
        }
        // The release replaces the same player's charge. Avoid overlapped
        // animations if packets arrive together or a world is switched.
        if(m.kind()==SLASH||m.kind()==THRUST||m.kind()==COLLAPSE)
            BURSTS.removeIf(b->b.m.owner()==m.owner()&&(b.m.kind()==CHARGE_SLASH||b.m.kind()==CHARGE_THRUST));
        if(m.kind()==SLASH||m.kind()==THRUST){
            long heavy=BURSTS.stream().filter(b->b.m.kind()==SLASH||b.m.kind()==THRUST).count();
            if(heavy>=5){for(int i=0;i<BURSTS.size();i++)if(BURSTS.get(i).m.kind()==SLASH||BURSTS.get(i).m.kind()==THRUST){BURSTS.remove(i);break;}}
        }
        if(BURSTS.size()>=MAX_BURSTS)BURSTS.remove(0);
        BURSTS.add(new Burst(m,l,quality));
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var l=Minecraft.getInstance().level;
        if(l!=world){BURSTS.clear();AURA.clear();world=l;return;}
        AURA.clear();
        if(l==null)return;
        long now=l.getGameTime();
        BURSTS.removeIf(b->now-b.start>=b.duration()+1);
        if(CrystalOptions.QUALITY.get()==0)return;
        var local=Minecraft.getInstance().player;
        if(local==null)return;
        for(Burst b:BURSTS){
            long age=now-b.start;int kind=b.m.kind();
            if(!b.shatterSound&&(kind==SLASH||kind==THRUST)&&age>=(kind==SLASH?22:15)){
                b.shatterSound=true;Vec3 q=b.m.origin().add(b.forward.scale(kind==SLASH?6:Math.min(18,b.m.range())));
                if(local.distanceToSqr(q)<70*70){
                    l.playLocalSound(q.x,q.y,q.z,net.minecraft.sounds.SoundEvents.GLASS_BREAK,net.minecraft.sounds.SoundSource.PLAYERS,.8F,.75F,false);
                    l.playLocalSound(q.x,q.y,q.z,net.minecraft.sounds.SoundEvents.AMETHYST_CLUSTER_BREAK,net.minecraft.sounds.SoundSource.PLAYERS,.75F,1.25F,false);
                    if(b.m.resonance()==6)l.playLocalSound(q.x,q.y,q.z,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE,net.minecraft.sounds.SoundSource.PLAYERS,.8F,.65F,false);
                }
            }
        }
        for(var player:l.players()){
            if(player.swinging&&player.swingTime==1&&player.swingingArm==net.minecraft.world.InteractionHand.MAIN_HAND
                    &&player.isAlive()&&!player.isInvisible()&&player.distanceToSqr(local)<48*48){
                var stack=player.getMainHandItem();
                if(com.nightfall.weapons.combat.BloodTrail.swingFlame(stack)){
                    float roll=player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?24:156;
                    receive(new CrystalEffect(BLOOD,player.getId(),l.dimension().location(),
                        player.getEyePosition().add(0,-.32,0),player.getLookAngle(),roll/10,0,now^player.getId()));
                }
            }
            if(AURA.size()>=8)continue;
            if(player.isAlive()&&!player.isInvisible()&&player.distanceToSqr(local)<24*24
                &&player.getOffhandItem().is(NightfallWeaponsTest.CATALYST.get())
                &&com.nightfall.weapons.combat.WeaponState.dualActive(player.getOffhandItem(),now)
                &&com.nightfall.weapons.combat.WeaponState.resonance(player.getOffhandItem(),now)==6)AURA.add(player);
        }
    }
    private static float clamp(float x){return Mth.clamp(x,0,1);}
    private static float smooth(float x){x=clamp(x);return x*x*(3-2*x);}
    private static float[] color(int c){return switch(c){case 1->WHITE;case 2->DARK;case 3->LAVENDER;default->PURPLE;};}
    private static void prism(PoseStack p,VertexConsumer v,Vec3 pos,Vec3 axis,float h,float w,int shape,int palette,float azimuth,int light){
        if(h<.008||w<.005)return;
        p.pushPose();p.translate(pos.x,pos.y,pos.z);
        Vec3 d=axis.normalize();
        p.mulPose(new Quaternionf().rotationTo(0,1,0,(float)d.x,(float)d.y,(float)d.z));
        p.mulPose(com.mojang.math.Axis.YP.rotation(azimuth));
        p.scale(w,h,w);
        float[] c=color(palette);
        Assets.MESH.emit(shape%8,p.last(),v,light,OverlayTexture.NO_OVERLAY,c[0],c[1],c[2]);
        p.popPose();
    }
    private static void vert(PoseStack p,VertexConsumer v,Vec3 q,float[] c,float u,float vv){
        var pose=p.last();
        v.vertex(pose.pose(),(float)q.x,(float)q.y,(float)q.z).color(c[0],c[1],c[2],1F).uv(u,vv)
            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LIT).normal(pose.normal(),0,1,0).endVertex();
    }
    private static void ribbon(PoseStack p,VertexConsumer v,Vec3 a,Vec3 b,Vec3 aw,Vec3 bw,float[] c){
        // Two halves meet on a pearl-white spine. The atlas and vertex
        // gradient create a crystalline edge without transparency/extra passes.
        Vec3 al=a.subtract(aw),ar=a.add(aw),bl=b.subtract(bw),br=b.add(bw);
        vert(p,v,al,c,.762F,.98F);vert(p,v,a,PEARL,.875F,.98F);
        vert(p,v,b,PEARL,.875F,.02F);vert(p,v,bl,c,.762F,.02F);
        vert(p,v,a,PEARL,.875F,.98F);vert(p,v,ar,c,.992F,.98F);
        vert(p,v,br,c,.992F,.02F);vert(p,v,b,PEARL,.875F,.02F);
    }
    /** Tiny star-shaped glints, two pointed quads in a plane facing the
     * effect direction; bounded count and shared opaque crystal atlas. */
    private static void glint(PoseStack p,VertexConsumer v,Vec3 center,Vec3 a,Vec3 b,float size){
        Vec3 x=a.scale(size*.52),y=b.scale(size),wx=a.scale(size*.075),wy=b.scale(size*.075);
        ribbon(p,v,center.subtract(y),center,new Vec3(0,0,0),wx,LAVENDER);
        ribbon(p,v,center,center.add(y),wx,new Vec3(0,0,0),LAVENDER);
        ribbon(p,v,center.subtract(x),center,new Vec3(0,0,0),wy,WHITE);
        ribbon(p,v,center,center.add(x),wy,new Vec3(0,0,0),WHITE);
    }
    private static void ring(PoseStack p,VertexConsumer v,Vec3 center,Vec3 a,Vec3 b,double radius,double width,float[] c,int segments){
        for(int i=0;i<segments;i++){
            double t=2*Math.PI*i/segments,n=2*Math.PI*(i+1)/segments;
            Vec3 d=a.scale(Math.cos(t)).add(b.scale(Math.sin(t))),dn=a.scale(Math.cos(n)).add(b.scale(Math.sin(n)));
            ribbon(p,v,center.add(d.scale(radius)),center.add(dn.scale(radius)),d.scale(width),dn.scale(width),c);
        }
    }
    private static void crossingWaves(PoseStack p,VertexConsumer v,Burst b,float age){
        if(age>15)return;
        double radius=2.2+13.8*smooth(age/9F),strength=Math.max(0,1-age/15F);
        int n=18+b.quality*3;
        for(int side:new int[]{-1,1})for(int i=0;i<n;i++){
            double a=-Math.PI/2+Math.PI*i/n,c=-Math.PI/2+Math.PI*(i+1)/n;
            Vec3 q=b.m.origin().add(b.forward.scale(Math.cos(a)*radius)).add(b.right.scale(Math.sin(a)*radius)).add(0,side*Math.sin(a)*Math.min(2.45,radius*.25),0);
            Vec3 next=b.m.origin().add(b.forward.scale(Math.cos(c)*radius)).add(b.right.scale(Math.sin(c)*radius)).add(0,side*Math.sin(c)*Math.min(2.45,radius*.25),0);
            double w=.38*Math.pow(Math.sin(Math.PI*i/n),.72)*strength;
            double wn=.38*Math.pow(Math.sin(Math.PI*(i+1)/n),.72)*strength;
            ribbon(p,v,q,next,new Vec3(0,w,0),new Vec3(0,wn,0),side<0?LAVENDER:PURPLE);
        }
        if(b.m.resonance()==6&&age>5&&age<14){
            ring(p,v,b.m.origin().add(0,-.95,0),b.right,b.forward,2.7+age*.8,.10*(1-age/15),LAVENDER,32);
            if(b.quality>=2)ring(p,v,b.m.origin().add(0,-.93,0),b.right,b.forward,2.95+age*.8,.025*(1-age/15),WHITE,32);
        }
    }
    private static void growAndShatter(PoseStack p,VertexConsumer v,Burst b,float age){
        for(Spike s:b.spikes){
            float t=age-s.delay();if(t<=0)continue;
            float grow=smooth(t/6F),breakAt=b.m.kind()==SLASH?19F:12F;
            if(t<breakAt){
                prism(p,v,s.base(),s.axis(),s.height()*grow,s.width()*(.38F+.62F*grow),s.variant(),s.color(),s.azimuth(),s.color()==1||s.color()==3?LIT:MID);
                if(b.quality>=2&&s.variant()%4==0&&t>5&&t<breakAt-1){
                    float glintSize=.17F*(float)Math.sin(Math.PI*clamp((t-5)/(breakAt-6)));
                    glint(p,v,s.base().add(s.axis().scale(s.height()*grow*.83)),b.right,b.up,glintSize);
                }
                continue;
            }
            float split=(t-breakAt)/20F;if(split>=1)continue;
            int fragments=b.quality==1?2:3;float fade=1-smooth((split-.32F)/.68F);
            for(int j=0;j<fragments;j++){
                double a=s.azimuth()+j*2.4,spread=split*(1.0+s.height()*.28)*(1+.13*j);
                Vec3 q=s.base().add(s.axis().scale(s.height()*(.25+j*.23))).add(Math.cos(a)*spread,.9*Math.sin(split*Math.PI)-split*.8,Math.sin(a)*spread);
                Vec3 axis=new Vec3(Math.cos(a)*split+.16,1-split*1.1,Math.sin(a)*split+.11).normalize();
                prism(p,v,q,axis,s.height()*(.20F+.045F*j)*fade,s.width()*(.29F+.05F*j)*fade,(s.variant()+j)%8,j==0?1:j==1?3:s.color(),s.azimuth()+split*(4+j),LIT);
            }
            if(b.quality>=2&&s.variant()%4==0&&split>.2F){
                float size=.19F*(float)Math.sin(Math.PI*clamp((split-.2F)/.8F));
                glint(p,v,s.base().add(s.axis().scale(s.height()*.74)).add(0,split*.28,0),b.right,b.up,size);
            }
        }
    }
    private static void lance(PoseStack p,VertexConsumer v,Burst b,float age){
        double range=b.m.range();if(range<.1||age>13)return;
        double tip=range*clamp((age+1)/7F);
        float fade=1-smooth((age-7)/6F);
        double len=Math.min(tip,4.2+.43*b.m.resonance());
        Vec3 base=b.m.origin().add(b.forward.scale(tip-len));
        prism(p,v,base,b.forward,(float)(len*fade),(.62F+.06F*b.m.resonance())*fade,2,0,age*.20F,LIT);
        for(int i=0;i<6;i++){
            double a=i*Math.PI/3+age*.48,rad=.75+.065*b.m.resonance();
            Vec3 out=b.right.scale(Math.cos(a)*rad).add(b.up.scale(Math.sin(a)*rad));
            Vec3 pos=base.add(out).add(b.forward.scale(len*.1));
            prism(p,v,pos,b.forward.add(out.scale(-.18)).normalize(),(float)(len*.8*fade),.12F*fade,i,i%2==0?1:3,age*.25F,LIT);
        }
        for(int i=0;i<3;i++){
            Vec3 center=base.add(b.forward.scale(len*(.1+i*.26)));
            ring(p,v,center,b.right,b.up,(1-i*.15)*fade,.025*fade, i==0?WHITE:LAVENDER,20);
        }
        if(b.quality>=2){
            // One narrow spiral following the lance, fading with the core.
            int n=26;
            for(int i=0;i<n;i++){
                double t=(double)i/n,nt=(double)(i+1)/n,a=t*4*Math.PI+age*.22,na=nt*4*Math.PI+age*.22;
                Vec3 r=b.right.scale(Math.cos(a)).add(b.up.scale(Math.sin(a)));
                Vec3 nr=b.right.scale(Math.cos(na)).add(b.up.scale(Math.sin(na)));
                Vec3 q=base.add(b.forward.scale(len*t)).add(r.scale((.88-.45*t)*fade));
                Vec3 nq=base.add(b.forward.scale(len*nt)).add(nr.scale((.88-.45*nt)*fade));
                ribbon(p,v,q,nq,r.scale(.025*fade*Math.sin(Math.PI*t)),nr.scale(.025*fade*Math.sin(Math.PI*nt)),WHITE);
            }
        }
    }
    private static void charge(PoseStack p,VertexConsumer v,Burst b,float age,float partial){
        var l=Minecraft.getInstance().level;var entity=l==null?null:l.getEntity(b.m.owner());
        Vec3 o=b.m.origin(),f=b.forward;
        if(entity!=null){o=entity.getEyePosition(partial);f=entity.getViewVector(partial).normalize();}
        Vec3 right=f.cross(new Vec3(0,1,0)).normalize();if(right.lengthSqr()<.01)right=b.right;
        Vec3 up=right.cross(f).normalize();float a=clamp(age/b.duration());
        boolean spear=b.m.kind()==CHARGE_THRUST;
        Vec3 center=o.add(f.scale(spear?2.3:1.7)).add(0,-.35,0);
        float radius=1.15F-.72F*a;
        int n=6+b.quality*2+(b.m.resonance()==6?6:0);
        for(int i=0;i<n;i++){
            double theta=i*Math.PI*2/n+a*7;
            Vec3 offset=right.scale(radius*Math.cos(theta)).add(up.scale(radius*Math.sin(theta)));
            Vec3 axis=spear?f.add(offset.scale(-.6)).normalize():offset.scale(-1).normalize();
            prism(p,v,center.add(offset),axis,.24F+.36F*a,.065F+.035F*a,i,i%3==0?1:0,(float)theta,LIT);
        }
        ring(p,v,center,right,up,radius,.022,WHITE,24);
        if(b.quality>=2){
            ring(p,v,center,right,up,radius+.095,.012,LAVENDER,24);
            for(int i=0;i<3;i++){
                double angle=i*2*Math.PI/3+a*4;
                glint(p,v,center.add(right.scale((radius+.095)*Math.cos(angle))).add(up.scale((radius+.095)*Math.sin(angle))),right,up,.075F+.035F*a);
            }
        }
        if(spear){
            ring(p,v,center.add(f.scale(.55)),right,up,radius*.8,.025,PURPLE,24);
            prism(p,v,center.add(f.scale(-.9)),f,1.35F*a,.23F*a,5,0,a*2,LIT);
        }
    }
    private static void normalHit(PoseStack p,VertexConsumer v,Burst b,float age){
        float scale=1-smooth(age/9F);if(scale<=0)return;
        if(b.m.kind()==RAPIER){
            // A pointed violet streak through the exact hit point.
            Vec3 start=b.m.origin().subtract(b.forward.scale(1.0));
            prism(p,v,start,b.forward,1.7F*scale,.045F*scale,7,0,0,LIT);
            for(int i=0;i<4;i++)prism(p,v,b.m.origin().add(b.right.scale((i-1.5)*.12)),b.forward,.28F*scale,.025F*scale,i,3,i,LIT);
        }else{
            // Contrasting white crescent, follows the second hit 2 ticks later.
            Vec3 center=b.m.origin().subtract(b.forward.scale(.35));
            int n=14;
            for(int i=0;i<n;i++){
                double a=-1.35+2.7*i/n,d=-1.35+2.7*(i+1)/n;
                Vec3 q=center.add(b.right.scale(Math.sin(a)*.91)).add(b.forward.scale(Math.cos(a)*.68)).add(0,-.26*Math.sin(a),0);
                Vec3 r=center.add(b.right.scale(Math.sin(d)*.91)).add(b.forward.scale(Math.cos(d)*.68)).add(0,-.26*Math.sin(d),0);
                float width=(float)(.14*Math.sin(Math.PI*i/n))*scale;
                float nextWidth=(float)(.14*Math.sin(Math.PI*(i+1)/n))*scale;
                ribbon(p,v,q,r,new Vec3(0,width,0),new Vec3(0,nextWidth,0),LAVENDER);
            }
            for(int i=0;i<6;i++){
                double a=i*2.399+age*.15;Vec3 off=b.right.scale(Math.cos(a)*age*.08).add(b.up.scale(Math.sin(a)*age*.08));
                prism(p,v,b.m.origin().add(off),b.forward.add(off).normalize(),.20F*scale,.04F*scale,i,b.m.resonance()==6?1:3,i,LIT);
            }
        }
    }
    private static void collapse(PoseStack p,VertexConsumer v,Burst b,float age){
        float f=clamp(age/22F),fade=1-smooth((f-.35F)/.65F);
        for(int i=0;i<8+b.quality*2;i++){
            double a=i*2.399,rad=.12+f*.9;
            Vec3 dir=new Vec3(Math.cos(a),.25+Math.sin(i*1.71)*.7,Math.sin(a)).normalize();
            prism(p,v,b.m.origin().add(dir.scale(rad)).add(0,.25-f*f*.65,0),dir,.31F*fade,.063F*fade,i,i%3==0?2:1,(float)(a+f*8),LIT);
        }
    }
    @SubscribeEvent public static void worldRender(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||(BURSTS.isEmpty()&&AURA.isEmpty())||CrystalOptions.QUALITY.get()==0)return;
        var l=Minecraft.getInstance().level;if(l==null||l!=world)return;
        PoseStack pose=e.getPoseStack();Vec3 camera=e.getCamera().getPosition();float partial=e.getPartialTick();
        pose.pushPose();pose.translate(-camera.x,-camera.y,-camera.z);
        var v=Assets.BUFFER.getBuffer(Assets.TYPE);
        // At most 24 life-limited effects. Far effects (including large ones)
        // cull outside an 84-block center radius; quality controls geometry.
        try{
            for(Burst b:BURSTS){
                float age=l.getGameTime()-b.start+partial;
                if(age<0||age>=b.duration()||camera.distanceToSqr(b.m.origin())>84*84)continue;
                switch(b.m.kind()){
                    case CHARGE_SLASH,CHARGE_THRUST->charge(pose,v,b,age,partial);
                    case SLASH->{crossingWaves(pose,v,b,age);growAndShatter(pose,v,b,age);}
                    case THRUST->{lance(pose,v,b,age);growAndShatter(pose,v,b,age);}
                    case RAPIER,DAGGER->normalHit(pose,v,b,age);
                    case BLOOD->BloodFlames.draw(pose,v,b.m.origin(),b.forward,b.right,b.up,
                            b.m.range()*10,b.m.seed(),b.quality,age);
                    case COLLAPSE->collapse(pose,v,b,age);
                }
            }
            // Two sparse clusters by the hands at full resonance (no spawned entities).
            float spin=(l.getGameTime()%80+partial)*.15F;
            for(var player:AURA){
                Vec3 pos=player.getPosition(partial);
                Vec3 f=Vec3.directionFromRotation(0,player.getViewYRot(partial)),r=new Vec3(f.z,0,-f.x);
                for(int side:new int[]{-1,1})for(int j=0;j<2;j++){
                    double a=spin+j*Math.PI+side;
                    Vec3 q=pos.add(r.scale(side*(.54+.12*Math.cos(a)))).add(f.scale(.31+.08*Math.sin(a))).add(0,1.06+.18*Math.sin(a),0);
                    prism(pose,v,q,new Vec3(.18*Math.cos(a),1,.18*Math.sin(a)),.17F,.037F,j+2,side<0?1:0,spin,LIT);
                }
            }
        }finally{Assets.BUFFER.endBatch(Assets.TYPE);pose.popPose();}
    }
    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level!=world||!CrystalOptions.SHAKE.get()||CrystalOptions.QUALITY.get()==0)return;
        float shake=0;
        for(Burst b:BURSTS)if(b.m.owner()==mc.player.getId()&&(b.m.kind()==SLASH||b.m.kind()==THRUST)){
            float age=(float)(mc.level.getGameTime()-b.start+e.getPartialTick());
            if(age>=0&&age<10)shake+=(float)(Math.sin(age*2.8)*(.38+.035*b.m.resonance())*(1-age/10));
        }
        e.setPitch(e.getPitch()+Mth.clamp(shake,-.65F,.65F));
        e.setYaw(e.getYaw()+Mth.clamp(shake*.45F,-.3F,.3F));
    }
}
