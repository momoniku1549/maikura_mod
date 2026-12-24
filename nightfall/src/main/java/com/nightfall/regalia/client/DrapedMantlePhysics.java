package com.nightfall.regalia.client;

import java.util.*;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Client-side cloth solver (world-space Verlet + position based constraints).
 * Model coordinates are pixels. A floating origin at the newest entity root
 * keeps the simulation accurate even at large Minecraft world coordinates.
 * Time is in game ticks; a fixed 1/3 tick step (60 Hz) is independent of FPS.
 */
public final class DrapedMantlePhysics {
    public static final double STEP=1.0/3.0;
    private DrapedMantlePhysics(){}
    public record Sample(double time,double x,double y,double z,float yaw,Matrix4f body,
                         DrapedMantleMotion.Pose pose,float strength) {
        /** The vanilla third-person renderer: yaw rotation, upside-down model
         * matrix, then torso part. Translation in model pixels. */
        Matrix4f worldRotation(){
            Matrix4f m=new Matrix4f(body);
            m.m30(m.m30()*16).m31(m.m31()*16).m32(m.m32()*16);
            return new Matrix4f().rotateY((float)Math.toRadians(180-yaw)).scale(-1,-1,1).mul(m);
        }
    }
    private record Constraint(int a,int b,float slim,float wide,float stiffness){}
    private record Tether(int a,int pin,float slim,float wide){}
    public static final class Topology {
        final float[] rest,wide,invMass,attachment;
        final int[] tris;
        final boolean coat;
        final Constraint[] constraints;
        final Tether[] tethers;
        public Topology(float[] rest,int[] triangles){this(rest,triangles,false);}
        public Topology(float[] rest,int[] triangles,boolean coat){
            this.coat=coat;
            this.rest=rest.clone();wide=rest.clone();tris=triangles.clone();
            int n=rest.length/3;invMass=new float[n];attachment=new float[n];
            for(int j=0;j<n;j++){
                int i=j*3;float x=rest[i],y=rest[i+1],ax=Math.abs(x);
                if(!coat&&ax>4)wide[i]=Math.copySign(4+(ax-4)*4/3,x);
                // The actual neck seam remains attached. The first shoulder
                // row can slide/flex; there is no kinematic pin at the waist.
                boolean neck=coat?y<=10.30f:ax<=4.41f&&y<=1.25f;
                float shoulder=DrapedMantleMotion.smooth((1.35f-y)/1.75f)
                    *DrapedMantleMotion.smooth((ax-4.2f)/1.4f);
                invMass[j]=neck?0:1-.65f*shoulder;
                float top=.18f*DrapedMantleMotion.smooth((2.4f-y)/3.1f);
                float nearArm=.18f*DrapedMantleMotion.smooth((9f-y)/3.9f)
                    *DrapedMantleMotion.smooth((2f-rest[i+2])/3f)
                    *DrapedMantleMotion.smooth((ax-4f)/1.7f);
                attachment[j]=neck?1:coat?0:Math.max(.55f*shoulder,Math.max(top,nearArm));
            }
            LinkedHashMap<Long,Constraint> edges=new LinkedHashMap<>();
            Map<Long,Integer> opposite=new HashMap<>();
            List<long[]> bends=new ArrayList<>();
            for(int k=0;k<triangles.length;k+=3){
                int a=triangles[k],b=triangles[k+1],c=triangles[k+2];
                if(a==b||b==c||a==c)continue;
                edge(edges,opposite,bends,a,b,c);
                edge(edges,opposite,bends,b,c,a);
                edge(edges,opposite,bends,c,a,b);
            }
            // Both diagonals of each original quad resist shear.
            for(int k=0;k+5<triangles.length;k+=6){
                if(triangles[k]==triangles[k+3]&&triangles[k+2]==triangles[k+4])
                    add(edges,triangles[k+1],triangles[k+5],.82f);
            }
            // Cross-edge distance constraints act as compliant bending
            // springs; these preserve folds without locking mesh strips.
            for(long[] pair:bends)add(edges,(int)pair[0],(int)pair[1],.16f);
            constraints=edges.values().toArray(Constraint[]::new);
            // A compliant long-range stretch limit is independent of the
            // local iterative springs. Each node is limited by its nearest
            // two neckline pins, but is free to shorten, fold and rotate.
            List<Tether> ts=new ArrayList<>();
            for(int a=0;a<n;a++){
                if(invMass[a]==0)continue;
                int first=-1,second=-1;float d1=Float.MAX_VALUE,d2=d1;
                for(int b=0;b<n;b++)if(invMass[b]==0){
                    float d=distance(rest,a,b);
                    if(d<d1){second=first;d2=d1;first=b;d1=d;}
                    else if(d<d2){second=b;d2=d;}
                }
                if(first>=0)ts.add(new Tether(a,first,d1*1.12f+.55f,distance(wide,a,first)*1.12f+.55f));
                if(second>=0)ts.add(new Tether(a,second,d2*1.12f+.55f,distance(wide,a,second)*1.12f+.55f));
            }
            tethers=ts.toArray(Tether[]::new);
        }
        private static long key(int a,int b){return ((long)Math.min(a,b)<<32)|(Math.max(a,b)&0xffffffffL);}
        private float distance(float[] p,int a,int b){
            a*=3;b*=3;float x=p[a]-p[b],y=p[a+1]-p[b+1],z=p[a+2]-p[b+2];
            return (float)Math.sqrt(x*x+y*y+z*z);
        }
        private void add(Map<Long,Constraint> edges,int a,int b,float stiffness){
            if(a==b||distance(rest,a,b)<.005f)return;
            long key=key(a,b);
            edges.putIfAbsent(key,new Constraint(a,b,distance(rest,a,b),distance(wide,a,b),stiffness));
        }
        private void edge(Map<Long,Constraint> edges,Map<Long,Integer> opposite,List<long[]> bends,int a,int b,int c){
            add(edges,a,b,.96f);
            Integer other=opposite.putIfAbsent(key(a,b),c);
            if(other!=null&&other!=c)bends.add(new long[]{other,c});
        }
        public int points(){return invMass.length;}
        public int constraintCount(){return constraints.length;}
        public int pinnedCount(){int n=0;for(float m:invMass)if(m==0)n++;return n;}
        public String stretchInfo(float[] p,boolean slim){
            float mx=0;Constraint worst=null;
            for(Constraint c:constraints)if(c.stiffness>.9f){
                float d=distance(p,c.a,c.b)/(slim?c.slim:c.wide);
                if(d>mx){mx=d;worst=c;}
            }
            if(worst==null)return "";
            return String.format("edge %.2f (%.2f -> %.2f) %s : %s",mx,slim?worst.slim:worst.wide,distance(p,worst.a,worst.b),
                Arrays.toString(Arrays.copyOfRange(rest,worst.a*3,worst.a*3+3)),Arrays.toString(Arrays.copyOfRange(rest,worst.b*3,worst.b*3+3)));
        }
        public float maxStretch(float[] p,boolean slim){
            float mx=0;
            for(Constraint c:constraints)if(c.stiffness>.9f)mx=Math.max(mx,distance(p,c.a,c.b)/(slim?c.slim:c.wide));
            return mx;
        }
    }

    /** One state per entity; all mesh arrays are shared and only this
     * position/velocity state varies between players. */
    public static final class State {
        final Topology topology;
        private final float[] p,old,before,targets,guide,local,draw;
        private final float[] contact=new float[3];
        private final Matrix4f transform=new Matrix4f(),inverse=new Matrix4f();
        private final Matrix4f priorStep=new Matrix4f(),priorInverse=new Matrix4f();
        private float shapeRelease,smoothSpeed,smoothForward,smoothSide;
        private float strength;
        private final Quaternionf qa=new Quaternionf(),qb=new Quaternionf(),qr=new Quaternionf();
        private Sample last;
        private Matrix4f lastMatrix;
        private double solved;
        private int steps,resets;
        public State(Topology topology){
            this.topology=topology;int n=topology.rest.length;
            p=new float[n];old=new float[n];before=new float[n];targets=new float[n];guide=new float[n];local=new float[n];draw=new float[n];
        }
        public int steps(){return steps;}
        public int resets(){return resets;}
        public Topology topology(){return topology;}
        public void invalidate(){last=null;}
        private static void point(Matrix4f m,float x,float y,float z,float[] out,int i){
            out[i]=m.m00()*x+m.m10()*y+m.m20()*z+m.m30();
            out[i+1]=m.m01()*x+m.m11()*y+m.m21()*z+m.m31();
            out[i+2]=m.m02()*x+m.m12()*y+m.m22()*z+m.m32();
        }
        private static void copy(float[] from,float[] to){System.arraycopy(from,0,to,0,from.length);}
        private void shift(float[] a,float x,float y,float z){
            for(int i=0;i<a.length;i+=3){a[i]+=x;a[i+1]+=y;a[i+2]+=z;}
        }
        private void buildTargets(DrapedMantleMotion.Pose pose){
            float[] rest=topology.rest;
            for(int i=0;i<rest.length;i+=3){
                pose.attachment(rest[i],rest[i+1],rest[i+2],targets,i);
                // Fix the neckline to the garment, but allow a tiny local
                // contact offset for the square head or raised shoulder.
                if(!topology.coat&&topology.invMass[i/3]==0)
                    relaxContact(targets,i,pose,rest[i],rest[i+1],rest[i+2],.65f);
            }
        }
        /** A heavy tailored mantle should keep its broad silhouette during
         * ordinary motion, not bunch like an unstructured thin scarf.
         * This is a soft, continuous shape constraint on top of Verlet:
         * at falling speed it gradually releases and the old free cloth
         * solver takes over. No discrete animation or state swap. */
        private static float release(WearableMotion.Frame f){
            return DrapedMantleMotion.smooth((f.fall()-.04f)/.28f);
        }
        private void updateMotion(DrapedMantleMotion.Pose pose,float strength,boolean reset){
            WearableMotion.Frame f=pose.motion();
            this.strength=strength;
            float target=release(f)*(topology.coat?.66f:1);
            if(reset){
                shapeRelease=target;smoothSpeed=f.speed();smoothForward=f.forward();smoothSide=f.side();
            }else{
                shapeRelease=DrapedMantleMotion.lerp(shapeRelease,target,target>shapeRelease?.26f:.31f);
                smoothSpeed=DrapedMantleMotion.lerp(smoothSpeed,f.speed(),.13f);
                smoothForward=DrapedMantleMotion.lerp(smoothForward,f.forward(),.13f);
                smoothSide=DrapedMantleMotion.lerp(smoothSide,f.side(),.11f);
            }
            buildGuide(pose);
        }
        private void buildGuide(DrapedMantleMotion.Pose pose){
            float angle=Math.min(.49f,(.30f*smoothSpeed+.15f*smoothForward)*strength);
            float[] rest=topology.rest;
            for(int i=0;i<rest.length;i+=3){
                float x=targets[i],y=targets[i+1],z=targets[i+2];
                // Maintain the shoulder contour; a single progressive arc
                // flows through the entire lower sheet.
                if(topology.coat){
                    float t=DrapedMantleMotion.smooth((rest[i+1]-10.28f)/12.8f);
                    var f=pose.motion();
                    float lift=(.80f*f.rise()+.62f*f.fall())*t*strength;
                    float back=DrapedMantleMotion.smooth((z+2.8f)/5.6f);
                    // Preserve the silhouette around the waist; the hem bends
                    // as an arc and lags behind the body, not around the knees.
                    float a=Math.max(0,Math.min(.40f,(.11f*smoothSpeed+.15f*smoothForward+.09f*f.fall())*strength))*back;
                    float dy=y-10.28f,dz=z-2.8f;
                    guide[i]=x-.24f*smoothSide*t*strength;
                    guide[i+1]=10.28f+dy*(float)Math.cos(a)-dz*(float)Math.sin(a)-lift;
                    guide[i+2]=2.8f+dy*(float)Math.sin(a)+dz*(float)Math.cos(a);
                    continue;
                }
                float t=DrapedMantleMotion.smooth((rest[i+1]-4.5f)/9.0f);
                float a=angle*t;
                float c=(float)Math.cos(a),si=(float)Math.sin(a);
                float vy=y-4.5f,vz=z-3.8f;
                guide[i]=x-.72f*smoothSide*t*strength;
                guide[i+1]=4.5f+vy*c-vz*si;
                guide[i+2]=3.8f+vy*si+vz*c;
            }
        }
        private void retainShape(float[] a,Matrix4f m,float weight){
            float retain=1-shapeRelease;
            if(retain<.005f)return;
            for(int j=0;j<topology.points();j++){
                if(topology.invMass[j]==0)continue;
                int i=j*3;
                float h=DrapedMantleMotion.smooth((topology.rest[i+1]-(topology.coat?10.28f:3f))/13.0f);
                float x=guide[i],y=guide[i+1],z=guide[i+2];
                float dx=m.m00()*x+m.m10()*y+m.m20()*z+m.m30()-a[i];
                float dy=m.m01()*x+m.m11()*y+m.m21()*z+m.m31()-a[i+1];
                float dz=m.m02()*x+m.m12()*y+m.m22()*z+m.m32()-a[i+2];
                // The upper back is allowed to move out of the way of a
                // rearward swinging arm. Reduce only the inward component
                // of the shape spring, rather than forcing an arm through
                // the sheet or weakening the whole garment.
                if(!topology.coat&&topology.rest[i+2]>1.1f&&topology.rest[i+1]<14f){
                    float inward=m.m20()*dx+m.m21()*dy+m.m22()*dz;
                    if(inward<0){
                        float fraction=.84f*(1-DrapedMantleMotion.smooth((topology.rest[i+1]-7f)/7f));
                        dx-=inward*m.m20()*fraction;dy-=inward*m.m21()*fraction;dz-=inward*m.m22()*fraction;
                    }
                }
                float len2=dx*dx+dy*dy+dz*dz;
                if(len2<1e-8f)continue;
                float len=(float)Math.sqrt(len2);
                // Shoulder guidance is stronger than hem guidance. A soft
                // travel limit prevents the lower fabric flipping inside-out.
                float k=(topology.coat?.24f-.09f*h:.17f-.10f*h)*retain*weight;
                float tolerance=1.15f+1.7f*h+14f*shapeRelease;
                if(len>tolerance)k=Math.max(k,(1-tolerance/len)*.42f*retain*weight);
                k=Math.min(k,.72f/len);
                a[i]+=dx*k;a[i+1]+=dy*k;a[i+2]+=dz*k;
            }
        }
        private void pins(float[] a,Matrix4f m,float weight){
            for(int j=0;j<topology.points();j++){
                float k=topology.attachment[j];if(k<=0)continue;
                if(k<1)k*=weight;
                int i=j*3;float x=targets[i],y=targets[i+1],z=targets[i+2];
                float tx=m.m00()*x+m.m10()*y+m.m20()*z+m.m30();
                float ty=m.m01()*x+m.m11()*y+m.m21()*z+m.m31();
                float tz=m.m02()*x+m.m12()*y+m.m22()*z+m.m32();
                a[i]+=(tx-a[i])*k;a[i+1]+=(ty-a[i+1])*k;a[i+2]+=(tz-a[i+2])*k;
            }
        }
        private void projectDistances(float[] a,boolean slim,boolean reverse){
            Constraint[] edges=topology.constraints;
            for(int k=0;k<edges.length;k++){
                Constraint c=edges[reverse?edges.length-1-k:k];
                float wa=topology.invMass[c.a],wb=topology.invMass[c.b],sum=wa+wb;
                if(sum==0)continue;
                int i=c.a*3,j=c.b*3;
                float x=a[j]-a[i],y=a[j+1]-a[i+1],z=a[j+2]-a[i+2];
                float len2=x*x+y*y+z*z;
                if(len2<1e-8f)continue;
                float len=(float)Math.sqrt(len2),rest=slim?c.slim:c.wide;
                float f=(len-rest)/len*c.stiffness/sum;
                x*=f;y*=f;z*=f;
                a[i]+=wa*x;a[i+1]+=wa*y;a[i+2]+=wa*z;
                a[j]-=wb*x;a[j+1]-=wb*y;a[j+2]-=wb*z;
            }
        }
        private void limitStretch(float[] a,boolean slim){
            for(Tether t:topology.tethers){
                int i=t.a*3,j=t.pin*3;float x=a[i]-a[j],y=a[i+1]-a[j+1],z=a[i+2]-a[j+2];
                float len2=x*x+y*y+z*z,lim=slim?t.slim:t.wide;
                if(len2<=lim*lim)continue;
                float f=(1-lim/(float)Math.sqrt(len2))*.9f;
                a[i]-=x*f;a[i+1]-=y*f;a[i+2]-=z*f;
            }
        }
        private void relaxContact(float[] a,int i,DrapedMantleMotion.Pose pose,float x,float y,float z,float maximum){
            float ox=a[i],oy=a[i+1],oz=a[i+2];
            pose.collide(a,i,x,y,z);
            float dx=a[i]-ox,dy=a[i+1]-oy,dz=a[i+2]-oz,len2=dx*dx+dy*dy+dz*dz;
            if(len2>maximum*maximum){
                float f=maximum/(float)Math.sqrt(len2);
                a[i]=ox+dx*f;a[i+1]=oy+dy*f;a[i+2]=oz+dz*f;
            }
        }
        private void contacts(float[] a,Matrix4f m,DrapedMantleMotion.Pose pose,boolean world,boolean faces){
            if(world)inverse.set(m).invert();
            float[] rest=topology.rest;
            for(int i=0;i<a.length;i+=3){
                if(world)point(inverse,a[i],a[i+1],a[i+2],local,i);
                else{local[i]=a[i];local[i+1]=a[i+1];local[i+2]=a[i+2];}
                if(topology.invMass[i/3]!=0)relaxContact(local,i,pose,rest[i],rest[i+1],rest[i+2],.85f);
            }
            if(faces){
                // Point-only collision can miss a limb passing between nodes.
                // Project the centers of triangles and distribute corrections
                // over their free vertices; the structural springs then relax.
                for(int t=0;t<topology.tris.length;t+=3){
                    int u=topology.tris[t],v=topology.tris[t+1],w=topology.tris[t+2];
                    float wa=topology.invMass[u],wb=topology.invMass[v],wc=topology.invMass[w],sum=wa+wb+wc;
                    if(sum==0)continue;
                    u*=3;v*=3;w*=3;
                    float x=(local[u]+local[v]+local[w])/3,y=(local[u+1]+local[v+1]+local[w+1])/3,z=(local[u+2]+local[v+2]+local[w+2])/3;
                    contact[0]=x;contact[1]=y;contact[2]=z;
                    pose.collide(contact,0,(rest[u]+rest[v]+rest[w])/3,(rest[u+1]+rest[v+1]+rest[w+1])/3,(rest[u+2]+rest[v+2]+rest[w+2])/3);
                    float cx=contact[0]-x,cy=contact[1]-y,cz=contact[2]-z;
                    float m2=cx*cx+cy*cy+cz*cz;if(m2<1e-7f)continue;
                    float f=Math.min(.65f,.42f/(float)Math.sqrt(m2))*3/sum;
                    cx*=f;cy*=f;cz*=f;
                    local[u]+=cx*wa;local[u+1]+=cy*wa;local[u+2]+=cz*wa;
                    local[v]+=cx*wb;local[v+1]+=cy*wb;local[v+2]+=cz*wb;
                    local[w]+=cx*wc;local[w+1]+=cy*wc;local[w+2]+=cz*wc;
                }
                for(int i=0;i<a.length;i+=3)if(topology.invMass[i/3]!=0)relaxContact(local,i,pose,rest[i],rest[i+1],rest[i+2],.85f);
            }
            for(int i=0;i<a.length;i+=3){
                if(world)point(m,local[i],local[i+1],local[i+2],a,i);
                else{a[i]=local[i];a[i+1]=local[i+1];a[i+2]=local[i+2];}
            }
        }
        private void integrate(Matrix4f m,DrapedMantleMotion.Pose pose,float strength){
            copy(p,before);
            // World-relative drag provides cloth lag also at constant travel
            // speed. Gravity points down in world coordinates, regardless
            // of the entity's facing or torso tilt. No sine-wave displacement.
            updateMotion(pose,strength,false);
            float retain=1-shapeRelease;
            float drag=.985f-.022f*Math.min(1.5f,strength),gravity=.105f;
            // Resist the huge vertical impulses from stairs, flight ascent
            // and landing. Follow the moving torso more strongly until a
            // genuine fall begins. Preserve the world's old Verlet motion
            // in a sustained fall.
            priorInverse.set(priorStep).invert();
            for(int j=0;j<topology.points();j++){
                int i=j*3;
                if(topology.invMass[j]==0)continue;
                float vx=(p[i]-old[i])*drag,vy=(p[i+1]-old[i+1])*drag,vz=(p[i+2]-old[i+2])*drag;
                point(priorInverse,p[i],p[i+1],p[i+2],local,i);
                float lx=local[i],ly=local[i+1],lz=local[i+2];
                float dx=m.m00()*lx+m.m10()*ly+m.m20()*lz+m.m30()-p[i];
                float dy=m.m01()*lx+m.m11()*ly+m.m21()*lz+m.m31()-p[i+1];
                float dz=m.m02()*lx+m.m12()*ly+m.m22()*lz+m.m32()-p[i+2];
                vx=DrapedMantleMotion.lerp(vx,dx,(topology.coat?.42f:.32f)*retain);
                vy=DrapedMantleMotion.lerp(vy,dy,.67f*retain);
                vz=DrapedMantleMotion.lerp(vz,dz,(topology.coat?.42f:.32f)*retain);
                float mag=vx*vx+vy*vy+vz*vz;
                if(mag>6.25f){float k=2.5f/(float)Math.sqrt(mag);vx*=k;vy*=k;vz*=k;}
                p[i]+=vx;p[i+1]+=vy-gravity;p[i+2]+=vz;
            }
            copy(before,old);
            int iterations=topology.coat?16:18;
            for(int it=0;it<iterations;it++){
                pins(p,m,.20f);
                retainShape(p,m,1);
                projectDistances(p,pose.slim(),(it&1)!=0);
                limitStretch(p,pose.slim());
                contacts(p,m,pose,true,it%4==3||it==iterations-1);
            }
            pins(p,m,0);
            priorStep.set(m);
            steps++;
        }
        private void reset(Sample s,Matrix4f m){
            resets++;buildTargets(s.pose);updateMotion(s.pose,s.strength,true);priorStep.set(m);
            for(int i=0;i<p.length;i+=3)point(m,targets[i],targets[i+1],targets[i+2],p,i);
            contacts(p,m,s.pose,true,true);
            copy(p,old);copy(p,before);
            // Relax the rest pose at equip/teleport; discard artificial
            // startup velocity. This is not a preanimated pose.
            if(s.strength>0&&!s.pose.special())for(int k=0;k<12;k++)integrate(m,s.pose,s.strength);
            copy(p,old);copy(p,before);
            solved=s.time;
        }
        /** Return body-local coordinates for rendering. Repeated renders at
         * identical time do not advance physics (shader/shadow passes). */
        public void sample(Sample s,float[] out){
            Matrix4f m=s.worldRotation();
            double dt=last==null?0:s.time-last.time;
            float dx=last==null?0:(float)((last.x-s.x)*16),
                  dy=last==null?0:(float)((last.y-s.y)*16),
                  dz=last==null?0:(float)((last.z-s.z)*16);
            boolean disabled=s.strength<=0||s.pose.special();
            boolean resetting=last==null||!Double.isFinite(dt)||dt<-.0001||dt>3.1||dx*dx+dy*dy+dz*dz>38*38
                    ||s.pose.slim()!=last.pose.slim()
                    ||disabled!=(last.strength<=0||last.pose.special());
            if(resetting){
                reset(s,m);
            }else if(disabled){
                // Static disabled mode: keep the authored shape and only
                // resolve contacts. Never add wind or step the simulation.
                buildTargets(s.pose);updateMotion(s.pose,0,true);priorStep.set(m);
                for(int i=0;i<p.length;i+=3)point(m,targets[i],targets[i+1],targets[i+2],p,i);
                contacts(p,m,s.pose,true,true);copy(p,old);copy(p,before);solved=s.time;
            }else if(dt>1e-6){
                shift(p,dx,dy,dz);shift(old,dx,dy,dz);shift(before,dx,dy,dz);
                priorStep.m30(priorStep.m30()+dx).m31(priorStep.m31()+dy).m32(priorStep.m32()+dz);
                lastMatrix.getNormalizedRotation(qa);m.getNormalizedRotation(qb);
                buildTargets(s.pose);
                int count=0;
                while(solved+STEP<=s.time+1e-6&&count++<10){
                    solved+=STEP;
                    float t=DrapedMantleMotion.clamp((float)((solved-last.time)/dt),0,1);
                    qr.set(qa).slerp(qb,t);
                    transform.rotation(qr).m30(DrapedMantleMotion.lerp(lastMatrix.m30()+dx,m.m30(),t))
                        .m31(DrapedMantleMotion.lerp(lastMatrix.m31()+dy,m.m31(),t))
                        .m32(DrapedMantleMotion.lerp(lastMatrix.m32()+dz,m.m32(),t));
                    integrate(transform,s.pose,s.strength);
                }
            }else{
                // A screen preview or duplicate shadow pass may provide
                // a changed camera/body with the same game time. Render
                // with the current frame without changing persistent state.
                m=lastMatrix;
            }
            float f=DrapedMantleMotion.clamp((float)((s.time-solved)/STEP),0,1);
            inverse.set(m).invert();
            for(int i=0;i<p.length;i+=3){
                float x=DrapedMantleMotion.lerp(before[i],p[i],f),
                      y=DrapedMantleMotion.lerp(before[i+1],p[i+1],f),
                      z=DrapedMantleMotion.lerp(before[i+2],p[i+2],f);
                point(inverse,x,y,z,draw,i);
            }
            // Correct the one-step interpolation lag at the fixed neckline
            // and collisions without adding energy to the persistent state.
            buildTargets(s.pose);buildGuide(s.pose);
            transform.identity();
            for(int it=0;it<4;it++){
                pins(draw,transform,.10f);
                retainShape(draw,transform,.55f);
                projectDistances(draw,s.pose.slim(),(it&1)!=0);
                limitStretch(draw,s.pose.slim());
                contacts(draw,transform,s.pose,false,true);
            }
            // Finish with collision relaxation rather than shaping the
            // rendered sheet inward. Keep the extra passes close to normal
            // operation; the old free-falling solver remains unchanged.
            if(shapeRelease<.8f){
                for(int k=0;k<2;k++){
                    projectDistances(draw,s.pose.slim(),k==1);
                    contacts(draw,transform,s.pose,false,true);
                }
            }
            pins(draw,transform,0);
            copy(draw,out);
            boolean finite=true;for(float q:out)if(!Float.isFinite(q)||Math.abs(q)>80){finite=false;break;}
            if(!finite){
                reset(s,m);inverse.set(m).invert();
                for(int i=0;i<p.length;i+=3)point(inverse,p[i],p[i+1],p[i+2],out,i);
            }
            if(resetting||dt>1e-6){last=s;lastMatrix=new Matrix4f(m);}
        }
    }
}
