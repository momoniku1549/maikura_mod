package com.nightfall.regalia.client;

import org.joml.Matrix4f;

/**
 * Continuous, body-local cloth motion. No independent cloth entities, allocations
 * per vertex, GPU shader or simulation ticks. Arm pose uses the exact relative
 * model-part transforms, and shell points share a position-only deformation.
 */
public final class DrapedMantleMotion {
    private DrapedMantleMotion() {}
    static float clamp(float v,float a,float b){return Math.max(a,Math.min(v,b));}
    static float smooth(float v){v=clamp(v,0,1);return v*v*(3-2*v);}
    static float lerp(float a,float b,float t){return a+(b-a)*t;}

    /** A model-part local box in model pixels, plus its transform to the torso. */
    public static final class Bone {
        private final Matrix4f toBody,toLocal;
        private final float minX,minY,minZ,maxX,maxY,maxZ;
        public Bone(Matrix4f bodyFromPart,float minX,float minY,float minZ,float maxX,float maxY,float maxZ){
            // ModelPart translates in blocks; the cloth and collision bounds use pixels.
            toBody=new Matrix4f(bodyFromPart);
            toBody.m30(toBody.m30()*16).m31(toBody.m31()*16).m32(toBody.m32()*16);
            toLocal=new Matrix4f(toBody).invert();
            this.minX=minX;this.minY=minY;this.minZ=minZ;this.maxX=maxX;this.maxY=maxY;this.maxZ=maxZ;
        }
        public float bodyX(float x,float y,float z){return toBody.m00()*x+toBody.m10()*y+toBody.m20()*z+toBody.m30();}
        public float bodyY(float x,float y,float z){return toBody.m01()*x+toBody.m11()*y+toBody.m21()*z+toBody.m31();}
        public float bodyZ(float x,float y,float z){return toBody.m02()*x+toBody.m12()*y+toBody.m22()*z+toBody.m32();}
        private float localX(float x,float y,float z){return toLocal.m00()*x+toLocal.m10()*y+toLocal.m20()*z+toLocal.m30();}
        private float localY(float x,float y,float z){return toLocal.m01()*x+toLocal.m11()*y+toLocal.m21()*z+toLocal.m31();}
        private float localZ(float x,float y,float z){return toLocal.m02()*x+toLocal.m12()*y+toLocal.m22()*z+toLocal.m32();}
        public boolean contains(float x,float y,float z,float inset){
            float a=localX(x,y,z),b=localY(x,y,z),c=localZ(x,y,z);
            return a>minX+inset&&a<maxX-inset&&b>minY+inset&&b<maxY-inset&&c>minZ+inset&&c<maxZ-inset;
        }
        /** PBD contact: project a point out of a padded oriented box. The
         * preferred direction keeps the cloth on its authored side when
         * a fast-moving limb has crossed the surface between samples. */
        void project(float[] p,int i,float dx,float dy,float dz,float margin){
            float x=localX(p[i],p[i+1],p[i+2]),y=localY(p[i],p[i+1],p[i+2]),z=localZ(p[i],p[i+1],p[i+2]);
            float a=x-minX+margin,b=maxX+margin-x,c=y-minY+margin,d=maxY+margin-y,e=z-minZ+margin,f=maxZ+margin-z;
            if(Math.min(Math.min(Math.min(a,b),Math.min(c,d)),Math.min(e,f))<=0)return;
            float vx=toLocal.m00()*dx+toLocal.m10()*dy+toLocal.m20()*dz;
            float vy=toLocal.m01()*dx+toLocal.m11()*dy+toLocal.m21()*dz;
            float vz=toLocal.m02()*dx+toLocal.m12()*dy+toLocal.m22()*dz;
            // Prefer the outward-facing surface, but don't eject a point
            // through a distant end of the limb when it is on a nearby side.
            float sa=a*(1+.75f*Math.max(0,vx)),sb=b*(1+.75f*Math.max(0,-vx));
            float sc=c*(1+.75f*Math.max(0,vy)),sd=d*(1+.75f*Math.max(0,-vy));
            float se=e*(1+.75f*Math.max(0,vz)),sf=f*(1+.75f*Math.max(0,-vz));
            float nearest=Math.min(Math.min(Math.min(sa,sb),Math.min(sc,sd)),Math.min(se,sf));
            if(nearest==sa)x=minX-margin-.015f;else if(nearest==sb)x=maxX+margin+.015f;
            else if(nearest==sc)y=minY-margin-.015f;else if(nearest==sd)y=maxY+margin+.015f;
            else if(nearest==se)z=minZ-margin-.015f;else z=maxZ+margin+.015f;
            p[i]=bodyX(x,y,z);p[i+1]=bodyY(x,y,z);p[i+2]=bodyZ(x,y,z);
        }
        /** Ray/OBB clearance. Keep the point on its authored side of the arm,
         * not the unstable nearest face. For legs the ray is body-backwards. */
        void push(float[] p,int i,float dx,float dy,float dz,boolean bodyDir,float maxEntry,float maxTravel){
            if(bodyDir){
                float a=toLocal.m00()*dx+toLocal.m10()*dy+toLocal.m20()*dz;
                float b=toLocal.m01()*dx+toLocal.m11()*dy+toLocal.m21()*dz;
                float c=toLocal.m02()*dx+toLocal.m12()*dy+toLocal.m22()*dz;
                dx=a;dy=b;dz=c;
            }
            float len=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
            if(len<1e-6f)return;
            dx/=len;dy/=len;dz/=len;
            float x=localX(p[i],p[i+1],p[i+2]),y=localY(p[i],p[i+1],p[i+2]),z=localZ(p[i],p[i+1],p[i+2]);
            float lo=-1000,hi=1000;
            if(Math.abs(dx)<1e-6f){if(x<minX||x>maxX)return;}
            else{float a=(minX-x)/dx,b=(maxX-x)/dx;lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));}
            if(Math.abs(dy)<1e-6f){if(y<minY||y>maxY)return;}
            else{float a=(minY-y)/dy,b=(maxY-y)/dy;lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));}
            if(Math.abs(dz)<1e-6f){if(z<minZ||z>maxZ)return;}
            else{float a=(minZ-z)/dz,b=(maxZ-z)/dz;lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));}
            if(hi<0||lo>hi||lo>maxEntry)return;
            if(hi>maxTravel){
                // For a point genuinely inside an extreme pose, escape through
                // the closest side rather than stretch a panel across the arm.
                if(lo<=0){
                    float a=x-minX,b=maxX-x,c=y-minY,d=maxY-y,e=z-minZ,f=maxZ-z;
                    float nearest=Math.min(Math.min(Math.min(a,b),Math.min(c,d)),Math.min(e,f));
                    if(nearest==a)x=minX-.04f;else if(nearest==b)x=maxX+.04f;
                    else if(nearest==c)y=minY-.04f;else if(nearest==d)y=maxY+.04f;
                    else if(nearest==e)z=minZ-.04f;else z=maxZ+.04f;
                }else return;
            }else{
                float t=hi+.04f;x+=dx*t;y+=dy*t;z+=dz*t;
            }
            p[i]=bodyX(x,y,z);p[i+1]=bodyY(x,y,z);p[i+2]=bodyZ(x,y,z);
        }
    }

    /** Framerate-independent, per wearer smoothing of travel and vertical wind.
     * Pose-driven arm tracking is deliberately not delayed. */
    public static final class WindState {
        private double time=Double.NaN;
        private float speed,forward,side,rise,fall;
        public WearableMotion.Frame sample(WearableMotion.Frame raw,double now){
            if(!Double.isFinite(time)||now<time||now-time>20){
                speed=raw.speed();forward=raw.forward();side=raw.side();rise=raw.rise();fall=raw.fall();
            }else{
                float dt=clamp((float)(now-time),0,4);
                float k=(float)(1-Math.exp(-dt*.38));
                speed=lerp(speed,raw.speed(),k);forward=lerp(forward,raw.forward(),k);
                side=lerp(side,raw.side(),k);rise=lerp(rise,raw.rise(),k);fall=lerp(fall,raw.fall(),k);
            }
            time=now;
            return new WearableMotion.Frame(raw.rightLeg(),raw.leftLeg(),speed,forward,side,rise,fall,
                    raw.power(),raw.phase(),raw.yaw());
        }
    }

    public static final class Pose {
        public final Bone rightArm,leftArm,rightLeg,leftLeg,head,torso;
        private final boolean slim,special,coat,clearance;
        private final float rearSlope,rearLimit,rightArmRear,leftArmRear;
        private final WearableMotion.Frame f;
        public Pose(Bone rightArm,Bone leftArm,Bone rightLeg,Bone leftLeg,Bone head,Bone torso,
                    boolean slim,boolean special,WearableMotion.Frame f){
            this(rightArm,leftArm,rightLeg,leftLeg,head,torso,slim,special,f,false,false);
        }
        public Pose(Bone rightArm,Bone leftArm,Bone rightLeg,Bone leftLeg,Bone head,Bone torso,
                    boolean slim,boolean special,WearableMotion.Frame f,boolean coat,boolean clearance){
            this.coat=coat;this.clearance=clearance;
            this.rightArm=rightArm;this.leftArm=leftArm;this.rightLeg=rightLeg;this.leftLeg=leftLeg;this.head=head;this.torso=torso;
            this.slim=slim;this.special=special;this.f=f;
            float slope=0,limit=4.6f;
            for(Bone leg:new Bone[]{rightLeg,leftLeg}){
                for(float xx:new float[]{leg.minX,leg.maxX})for(float yy:new float[]{leg.minY,leg.maxY})for(float zz:new float[]{leg.minZ,leg.maxZ}){
                    float py=leg.bodyY(xx,yy,zz),pz=leg.bodyZ(xx,yy,zz);
                    slope=Math.max(slope,(pz-3.55f)/Math.max(3.3f,py-8.5f));
                    limit=Math.max(limit,pz+.85f);
                }
            }
            rearSlope=clamp(slope,0,1.65f);rearLimit=limit;
            rightArmRear=rearCorner(rightArm);leftArmRear=rearCorner(leftArm);
        }
        private float rearCorner(Bone b){
            float z=3.8f;
            for(float xx:new float[]{b.minX,b.maxX})for(float yy:new float[]{b.minY,b.maxY})for(float zz:new float[]{b.minZ,b.maxZ})z=Math.max(z,b.bodyZ(xx,yy,zz));
            return z+.65f;
        }
        public float widenedX(float x){
            if(slim||Math.abs(x)<=4)return x;
            return Math.copySign(4+(Math.abs(x)-4)*4/3,x);
        }
        public boolean slim(){return slim;}
        public boolean special(){return special;}
        public WearableMotion.Frame motion(){return f;}
        /** Fixed neck seam plus a soft shoulder attachment. No wind or
         * leg-angle deformation is used for these rest targets. */
        public void attachment(float x,float y,float z,float[] out,int i){
            if(coat){
                float fade=clearance?1-clamp((y-10.2f)/7f,0,1):0;
                out[i]=x*(1+.15f*fade);out[i+1]=y;out[i+2]=z*(1+.19f*fade);
                return;
            }
            float ax=Math.abs(x),sign=x<0?-1:1;
            x=widenedX(x);
            float shoulder=smooth((ax-4.1f)/2.3f);
            float front=smooth((2.0f-z)/3.2f);
            float w=shoulder*(.55f*smooth((2.5f-y)/3f)+.65f*front*smooth((9f-y)/4.5f));
            w=Math.min(.92f,w);
            Bone arm=sign<0?rightArm:leftArm;
            float lx=x-sign*5,ly=y-(slim?2.5f:2f);
            out[i]=lerp(x,arm.bodyX(lx,ly,z),w);
            out[i+1]=lerp(y,arm.bodyY(lx,ly,z),w);
            out[i+2]=lerp(z,arm.bodyZ(lx,ly,z),w);
        }
        /** Contacts operate on the simulated surface, not on a prescribed
         * pose. Rearward rays prevent the fast back-swinging boot from
         * tunneling through the sheet. No whole-width leg envelope. */
        public void collide(float[] p,int i,float x,float y,float z){
            if(coat){
                if(y<=10.30f)return;
                float dx=x*.25f,dz=z*.5f;
                if(Math.abs(x)>4.5f){dx=Math.copySign(1,x);dz*=.35f;}
                // The slit is allowed to follow the forward thigh; rear cloth
                // stays behind the heel. Correct along the authored side.
                if(y>14.5f&&z>1.2f&&Math.abs(x)<5.5f){
                    float rear=smooth((z-1.2f)/2.4f)*smooth((5.5f-Math.abs(x))/2.6f);
                    float target=Math.min(rearLimit,3.25f+rearSlope*Math.max(0,p[i+1]-11.5f));
                    p[i+2]+=Math.max(0,target-p[i+2])*rear*smooth((y-14.5f)/5.0f)*.72f;
                }
                if(y>13f&&Math.abs(x)<3.9f&&(z>1.3f||z<-1.3f)){
                    float dir=Math.signum(z);
                    rightLeg.push(p,i,0,0,dir,true,.16f,7f);
                    leftLeg.push(p,i,0,0,dir,true,.16f,7f);
                }
                if(y>12.0f)torso.project(p,i,dx,0,dz,.15f);
                rightLeg.project(p,i,dx,0,dz,.28f);
                leftLeg.project(p,i,dx,0,dz,.28f);
                // Sleeves hang outside the skirt. Forcing its waist through
                // the arm's outer face tears the narrow belt seam. Only
                // react to actual arm intersections below upper thigh.
                if(y>14.0f&&y<17f){rightArm.project(p,i,-dx,0,dz,.08f);leftArm.project(p,i,-dx,0,dz,.08f);}
                return;
            }
            float side=x<0?-1:1,ax=Math.abs(x);
            float dx=ax>4.5f?side:side*.25f, dz=z>0?1:-1;
            if(p[i+1]<3.5f)head.project(p,i,dx,-.7f,dz,.22f);
            if(p[i+1]<15f){
                torso.project(p,i,dx,0,dz,.31f);
                rightArm.project(p,i,dx,y<.8f?-.8f:0,dz,.30f);
                leftArm.project(p,i,dx,y<.8f?-.8f:0,dz,.30f);
                // The shoulder cloth covers the rear of the upper arm.
                // Top and arm collision can overlap; always keep the cloth
                // on the outside of the actual torso.
                torso.project(p,i,dx,0,dz,.31f);
            }
            if(p[i+1]>7.8f){
                if(z>.8f){
                    rightLeg.push(p,i,0,0,1,true,.12f,9f);
                    leftLeg.push(p,i,0,0,1,true,.12f,9f);
                }
                rightLeg.project(p,i,dx,0,dz,.32f);
                leftLeg.project(p,i,dx,0,dz,.32f);
            }
        }
        public void deform(float x,float y,float z,float[] out,int i){
            if(coat){attachment(x,y,z,out,i);collide(out,i,x,y,z);return;}
            float origX=x,origY=y,origZ=z;
            x=widenedX(x);
            float side=x<0?-1:1,ax=Math.abs(origX);
            Bone arm=side<0?rightArm:leftArm;
            // Spatial weights match the real authored structure, including
            // the collar and the exact seam between upper and lower shell.
            float w=smooth((ax-4.35f)/2.8f)*smooth((3.55f-z)/4.9f)
                    *smooth((17.5f-y)/9.6f)*(1-.18f*smooth((.6f-y)/1.8f));
            if(special)w*=.55f;
            float sy=Math.min(y,8f),lx=x-side*5,ly=sy-2;
            float dx=arm.bodyX(lx,ly,z)-x;
            float dy=arm.bodyY(lx,ly,z)-sy;
            float dz=arm.bodyZ(lx,ly,z)-z;
            x+=dx*w;y+=dy*w;z+=dz*w;

            // Lower cloth hangs freely. Continuous moderate lift, not a sum
            // of separate rotating slabs. Resting cape retains its silhouette.
            float t=smooth((origY-5.4f)/16.4f);
            if(f.power()>0&&t>0){
                float gait=Math.max(Math.abs(f.rightLeg()),Math.abs(f.leftLeg()));
                float angle=clamp(f.power()*(.12f*f.speed()+.24f*f.forward()+.14f*f.rise()+.23f*f.fall()+.09f*gait),0,.66f)*t;
                float backy=y-5.4f,backz=z-3.8f;
                float c=(float)Math.cos(angle),s=(float)Math.sin(angle);
                y=5.4f+backy*c-backz*s;
                z=3.8f+backy*s+backz*c;
                // Small slow ripple, phase-staggered from shoulder to hem.
                float flutter=(.055f+.19f*f.speed()+.11f*f.rise()+.07f*f.fall())*f.power()*t;
                z+=flutter*(float)Math.sin(f.phase()*.82f-origY*.27f+origX*.11f);
                x+=f.power()*(.48f*f.side()+.075f*(float)Math.sin(f.phase()*.65f-origY*.21f))*t*t;
                y-=f.power()*(.32f*f.rise()+.18f*f.fall())*t;
            }
            // Spread backward sleeve contact through the adjoining cloth rather
            // than leaving an isolated sharp hole at the cuff.
            if(origZ>.8f&&origY>1f&&origY<18f){
                float armRear=side<0?rightArmRear:leftArmRear;
                float spread=smooth((origZ-.8f)/2.6f)*smooth((ax-2.0f)/3.6f)
                    *smooth((origY-1f)/4.8f)*smooth((18f-origY)/6.2f);
                z+=Math.max(0,armRear-z)*spread;
            }
            // A broad continuous rear envelope follows the most rearward boot.
            // Avoid a sharply punched-out single vertex (faces between them
            // can still intersect a moving boot even with safe vertices).
            if(origY>8.5f&&origZ>0.8f){
                float cover=smooth((origZ-.8f)/2.8f);
                float target=Math.min(rearLimit,3.55f+rearSlope*Math.max(0,y-8.5f)+.65f);
                z+=Math.max(0,target-z)*cover*smooth((origY-8.5f)/3.0f);
            }
            out[i]=x;out[i+1]=y;out[i+2]=z;

            // Broad rear leg protection: ray backwards from the cloth also
            // catches a boot that has moved through and beyond the surface.
            if(origY>10.5f&&origZ>.8f&&Math.abs(origX)<7.8f){
                rightLeg.push(out,i,0,0,1,true,6.5f,12f);
                leftLeg.push(out,i,0,0,1,true,6.5f,12f);
            }

            // The arm push uses the exact live limb orientation and a
            // conservative sleeve+skin box. Forearm collision is handled
            // without forcing the player's arms to stop swinging.
            if(origY<17.0f){
                for(int k=0;k<2;k++){
                    pushArm(rightArm,-1,origX,origY,origZ,out,i);
                    pushArm(leftArm,1,origX,origY,origZ,out,i);
                    // Head/collar and jacket guard, including rotated or crouched body.
                    if(origY<2.3f)head.push(out,i,origX,origY<-.4f?-.12f:0,origZ,true,0,6);
                    if(origY<12.5f&&origY>-.5f)torso.push(out,i,origX*.72f,0,origZ,true,0,6);
                }
                // If two colliders overlap (notably swimming with an arm
                // overhead), normal alternating projection may push back
                // into the other one. Escape the union along the same
                // outward ray so every subsequent projection is monotone.
                if(rightArm.contains(out[i],out[i+1],out[i+2],0)||
                   leftArm.contains(out[i],out[i+1],out[i+2],0)){
                    float sideOut=origX<0?-1:1;
                    for(int k=0;k<2;k++){
                        head.push(out,i,sideOut,0,0,true,0,16);
                        torso.push(out,i,sideOut,0,0,true,0,16);
                        rightArm.push(out,i,sideOut,0,0,true,0,16);
                        leftArm.push(out,i,sideOut,0,0,true,0,16);
                    }
                }
            }
        }

        private void pushArm(Bone arm,int side,float x,float y,float z,float[] p,int i){
            float ex=widenedX(x)-side*(slim?5.5f:6f);
            // True opposite-arm contact is still checked if saber poses
            // bring it across the torso, but only for a point inside its box.
            float entry=x*side>4.2f?.9f:0;
            float vx=ex,vz=z,vy=0;
            if(y<.25f&&Math.abs(x)>4.1f){vy=-2.5f;vx*=.55f;vz*=.45f;}
            else if(Math.abs(vx)+Math.abs(vz)<.24f)vx=side;
            arm.push(p,i,vx,vy,vz,false,entry,7.2f);
        }
    }
}
