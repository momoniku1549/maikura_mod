import com.nightfall.regalia.client.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipFile;

/** Reproduce the video categories in a deterministic pose sequence:
 * creative rise, horizontal travel, sustained descent, landing, rough
 * ground, walk, sprint, turn, stop. Track the same authored hem nodes. */
public final class DrapedMantleTravelTest {
    static final class Stats {
        int n;double minHeight=100,minWidth=100,maxHeight=-100,maxWidth=-100,meanY,meanZ,jitter;
        void add(float[] p,float[] last,int[] hem){
            float ymin=Float.MAX_VALUE,xmin=ymin,xmax=-ymin,z=0,y=0;double d=0;
            for(int i:hem){
                ymin=Math.min(ymin,p[i+1]);xmin=Math.min(xmin,p[i]);xmax=Math.max(xmax,p[i]);
                y+=p[i+1];z+=p[i+2];
                if(last!=null){double dx=p[i]-last[i],dy=p[i+1]-last[i+1],dz=p[i+2]-last[i+2];d+=Math.sqrt(dx*dx+dy*dy+dz*dz);}
            }
            y/=hem.length;z/=hem.length;n++;
            minHeight=Math.min(minHeight,ymin);minWidth=Math.min(minWidth,xmax-xmin);
            maxHeight=Math.max(maxHeight,ymin);maxWidth=Math.max(maxWidth,xmax-xmin);
            meanY+=y;meanZ+=z;jitter+=d/hem.length;
        }
        @Override public String toString(){return String.format(Locale.ROOT,"min hem y=%.2f width=%.2f avg y=%.2f avg z=%.2f movement/frame=%.3f",minHeight,minWidth,meanY/n,meanZ/n,jitter/n);}
    }
    public static void main(String[] args)throws Exception{
        Path out=Path.of(args[1]);Files.createDirectories(out);
        try(var jar=new ZipFile(args[0])){
            var mesh=WearableMesh.load(jar.getInputStream(jar.getEntry("assets/nightfall/mesh/commander.nfw")));
            DrapedMantlePhysicsTest.fld(WearableMesh.class,"commander").set(null,mesh);
            for(boolean slim:new boolean[]{true,false}){
                var h=DrapedMantlePhysicsTest.humanoid(slim);
                var m=new WearableArmorModel(false);
                DrapedMantlePhysicsTest.set(m,"base",h);
                DrapedMantlePhysicsTest.set(m,"slim",slim);
                DrapedMantlePhysicsTest.set(m,"slot",1);
                var discard=new DrapedMantlePhysicsTest.Discard();
                float[] prev=null;int[] hem=null;
                double x=0,y=0,z=0;float yaw=0,phase=0;
                String[] names={"rest","rise","fly","fall","land","walk","sprint","turn","stop"};
                int[] sample={50,106,161,217,249,365,430,477,550};
                Stats recoveredLand=new Stats();
                Stats[] stats=new Stats[names.length];for(int i=0;i<stats.length;i++)stats[i]=new Stats();
                for(int f=0;f<570;f++){
                    int k=f<60?0:f<120?1:f<180?2:f<240?3:f<300?4:f<390?5:f<450?6:f<510?7:8;
                    float speed=switch(k){case 1->.18f;case 2->.38f;case 3->.22f;case 5->.17f;case 6,7->.31f;default->0;};
                    float dy=switch(k){case 1->.46f;case 3->-.78f;default->0;};
                    boolean ground=k==0||k>=4;
                    if(k==5||k==6||k==7){
                        // Sharp half-block rise over a few frames.
                        if(f%43<3)dy=.5f;
                        else if(f%43>=21&&f%43<24)dy=-.5f;
                    }
                    yaw=f<450?0:f<468?(f-450)*5f:90;
                    x-=speed*Math.sin(Math.toRadians(yaw))/3;z+=speed*Math.cos(Math.toRadians(yaw))/3;y+=dy/3;
                    phase+=speed*1.10f;
                    float gait=k>=5&&k<=7?(float)Math.sin(phase)*(k==5?.72f:1.04f):0;
                    h.rightArm.xRot=gait;h.leftArm.xRot=-gait;h.rightArm.zRot=.075f;h.leftArm.zRot=-.075f;
                    h.rightLeg.xRot=-gait;h.leftLeg.xRot=gait;
                    var frame=WearableMotion.frame(h.rightLeg.xRot,h.leftLeg.xRot,speed,0,dy,ground,speed>.3f,phase,1,0);
                    DrapedMantlePhysicsTest.set(m,"frame",frame);
                    DrapedMantlePhysicsTest.set(m,"clothClock",new WearableArmorModel.Clock(f/3.0,x,y,z,yaw));
                    m.renderToBuffer(new PoseStack(),discard,15728880,0,1,1,1,1);
                    var surface=(DrapedMantleSurface)DrapedMantlePhysicsTest.fld(WearableArmorModel.class,"surface").get(m);
                    var points=surface.copyPositions();
                    if(hem==null){
                        float[] rest=(float[])DrapedMantlePhysicsTest.fld(surface.topology().getClass(),"rest").get(surface.topology());
                        hem=java.util.stream.IntStream.iterate(0,i->i+3).limit(rest.length/3).filter(i->rest[i+1]>20.5).toArray();
                    }
                    for(float p:points)if(!Float.isFinite(p)||Math.abs(p)>55)throw new AssertionError("unstable");
                    stats[k].add(points,prev,hem);if(k==4&&f>=252)recoveredLand.add(points,prev,hem);prev=points;
                    if(f==sample[k]&&slim)DrapedMantlePhysicsTest.capture(m,h,out.resolve(names[k]+".bin"));
                }
                System.out.println((slim?"Alex":"Steve")+" — travel sequence ("+hem.length+" tracked hem nodes)");
                for(int k=0;k<stats.length;k++)System.out.printf("%-8s %s%n",names[k],stats[k]);
                System.out.printf("land after 0.2s: %s%n",recoveredLand);
                if(args.length>2&&args[2].equals("check")){
                    if(stats[1].minHeight<16||recoveredLand.minHeight<15||stats[5].minHeight<13||stats[6].minHeight<12||stats[7].minWidth<9)
                        throw new AssertionError("excessive hem collapse during ordinary motion");
                    if(stats[3].meanY/stats[3].n>=stats[0].meanY/stats[0].n-2)
                        throw new AssertionError("fall lift lost");
                }
            }
        }
    }
}
