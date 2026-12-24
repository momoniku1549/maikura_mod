import com.nightfall.regalia.client.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import java.util.zip.ZipFile;

/** Regression test on actual emitted GPU input, without a GPU. Compare both
 * cloth skins and shared vertices at rest, during gait/turns and in the air. */
public final class DrapedMantleFlickerTest {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static final class Capture implements VertexConsumer {
        final float[] xyz,norm;
        int at;
        Capture(int n){xyz=new float[n*3];norm=new float[n*3];}
        public VertexConsumer vertex(double x,double y,double z){xyz[at]=(float)x;xyz[at+1]=(float)y;xyz[at+2]=(float)z;return this;}
        public VertexConsumer normal(float x,float y,float z){norm[at]=x;norm[at+1]=y;norm[at+2]=z;return this;}
        public VertexConsumer color(int r,int g,int b,int a){return this;}
        public VertexConsumer uv(float x,float y){return this;}
        public VertexConsumer overlayCoords(int x,int y){return this;}
        public VertexConsumer uv2(int x,int y){return this;}
        public void endVertex(){at+=3;}
        public void defaultColor(int r,int g,int b,int a){}
        public void unsetDefaultColor(){}
    }
    static float dot(float[] a,int i,float[] b,int j){return a[i]*b[j]+a[i+1]*b[j+1]+a[i+2]*b[j+2];}
    static float dist(float[] a,int i,float[] b,int j){
        float x=a[i]-b[j],y=a[i+1]-b[j+1],z=a[i+2]-b[j+2];
        return (float)Math.sqrt(x*x+y*y+z*z);
    }
    public static void main(String[] args)throws Exception{
        boolean strict=args.length>1&&args[1].equals("check");
        try(var jar=new ZipFile(args[0])){
            var mesh=WearableMesh.load(jar.getInputStream(jar.getEntry("assets/nightfall/mesh/commander.nfw")));
            DrapedMantlePhysicsTest.fld(WearableMesh.class,"commander").set(null,mesh);
            var chest=mesh.groups().stream().filter(g->g.slot()==WearableMesh.CHEST).toList();
            int nv=chest.stream().mapToInt(g->g.vertices().length/5).sum();
            for(boolean slim:new boolean[]{true,false}){
                var h=DrapedMantlePhysicsTest.humanoid(slim);var model=new WearableArmorModel(false);
                DrapedMantlePhysicsTest.set(model,"base",h);DrapedMantlePhysicsTest.set(model,"slim",slim);DrapedMantlePhysicsTest.set(model,"slot",1);
                var cap=new Capture(nv);float phase=0,yaw=0;double x=0,y=0,z=0;long hash=1;
                int disagreements=0,badFrames=0,restDisagreements=0,oppositeFailures=0,duplicateFrames=0;
                float minGap=100,maxGap=0,maxSeam=0;
                int nframes=360;
                for(int f=0;f<nframes;f++){
                    float speed=f<45||f>=310?0:f<130?.17f:.31f;
                    float dy=f>=235&&f<260?.42f:f>=260&&f<280?-.65f:0;
                    boolean ground=dy==0;
                    yaw=f<190?0:f<220?(f-190)*3:90;
                    phase+=speed*1.24f;
                    float gait=speed>.01f?(float)Math.sin(phase)*(speed>.3f?1.04f:.72f):0;
                    h.rightArm.xRot=gait;h.leftArm.xRot=-gait;h.rightLeg.xRot=-gait;h.leftLeg.xRot=gait;
                    h.rightArm.zRot=.075f;h.leftArm.zRot=-.075f;
                    x-=speed*Math.sin(Math.toRadians(yaw))/3;z+=speed*Math.cos(Math.toRadians(yaw))/3;y+=dy/3;
                    var frame=WearableMotion.frame(h.rightLeg.xRot,h.leftLeg.xRot,speed,0,dy,ground,speed>.3f,phase,1,0);
                    DrapedMantlePhysicsTest.set(model,"frame",frame);
                    DrapedMantlePhysicsTest.set(model,"clothClock",new WearableArmorModel.Clock(f/3.0,x,y,z,yaw));
                    cap.at=0;model.renderToBuffer(new PoseStack(),cap,15728880,0,1,1,1,1);
                    check(cap.at==nv*3,"renderer emitted unexpected vertex count");
                    var surface=(DrapedMantleSurface)DrapedMantlePhysicsTest.fld(WearableArmorModel.class,"surface").get(model);
                    for(float p:surface.copyPositions())hash=hash*31+Float.floatToIntBits(p);
                    int[] outer=new int[surface.pointCount()],inner=outer.clone(),seams=new int[surface.pointCount()*3];
                    Arrays.fill(outer,-1);Arrays.fill(inner,-1);Arrays.fill(seams,-1);
                    int base=0,bad=0;
                    for(var g:chest){
                        var map=surface.group(g);
                        if(map!=null){
                            for(int v=0;v<map.ids().length;v++){
                                int j=3*(base+v),id=map.ids()[v],depth=Math.round(map.depth()[v]*10);
                                int key=id*3+depth;
                                if(seams[key]<0)seams[key]=j;
                                else maxSeam=Math.max(maxSeam,16*dist(cap.xyz,j,cap.xyz,seams[key]));
                                check(Float.isFinite(dot(cap.norm,j,cap.norm,j)),"invalid normal");
                                if(!surface.smoothFace(map,(v/4)*4))continue;
                                int[] layer=depth==0?outer:inner;
                                if(layer[id]<0)layer[id]=j;
                                else if(dot(cap.norm,j,cap.norm,layer[id])<.999f)bad++;
                            }
                        }
                        base+=g.vertices().length/5;
                    }
                    for(int i=0;i<outer.length;i++){
                        check(outer[i]>=0&&inner[i]>=0,"unmatched outer/lining");
                        float gap=16*dist(cap.xyz,outer[i],cap.xyz,inner[i]);
                        minGap=Math.min(minGap,gap);maxGap=Math.max(maxGap,gap);
                        if(dot(cap.norm,outer[i],cap.norm,inner[i])>-.999f)oppositeFailures++;
                    }
                    disagreements+=bad;if(bad>0)badFrames++;if(f<45)restDisagreements+=bad;
                    if(f%30==0){
                        var again=new Capture(nv);
                        model.renderToBuffer(new PoseStack(),again,15728880,0,1,1,1,1);
                        check(Arrays.equals(cap.xyz,again.xyz)&&Arrays.equals(cap.norm,again.norm),"duplicate pass differed");
                        duplicateFrames++;
                    }
                }
                System.out.printf(Locale.ROOT,"%s %d frames, same-vertex lighting conflicts=%d (%d frames; rest=%d), opposite skin normal conflicts=%d, gap %.4f..%.4f px, seam gap %.6f, duplicate passes %d, motion hash %016x%n",
                    slim?"Alex":"Steve",nframes,disagreements,badFrames,restDisagreements,oppositeFailures,minGap,maxGap,maxSeam,duplicateFrames,hash);
                if(strict){
                    check(disagreements==0&&oppositeFailures==0,"lighting inconsistent across skin");
                    check(minGap>=.229f&&maxGap<=.231f,"skin separation changed");
                    check(maxSeam<.0001f,"cloth seam opened");
                }
            }
        }
        System.out.println("PASS: emitted cloth vertices, shared UV seams, repeat rendering"+(strict?", stable lighting normals and separated skins.":"."));
    }
}
