import com.nightfall.regalia.client.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.zip.ZipFile;
import org.joml.Matrix4f;

/** Drive the actual renderer/solver with time, translations and posed limbs.
 * Requires no OpenGL context or Minecraft display. */
public class DrapedMantlePhysicsTest {
    static Field fld(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    static void set(Object a,String n,Object v)throws Exception{fld(a.getClass(),n).set(a,v);}
    static void check(boolean a,String msg){if(!a)throw new AssertionError(msg);}
    static final class Discard implements VertexConsumer {
        public VertexConsumer vertex(double x,double y,double z){return this;}
        public VertexConsumer color(int r,int g,int b,int a){return this;}
        public VertexConsumer uv(float u,float v){return this;}
        public VertexConsumer overlayCoords(int u,int v){return this;}
        public VertexConsumer uv2(int u,int v){return this;}
        public VertexConsumer normal(float x,float y,float z){return this;}
        public void endVertex(){}
        public void defaultColor(int r,int g,int b,int a){}public void unsetDefaultColor(){}
    }
    static HumanoidModel<LivingEntity> humanoid(boolean slim){
        var h=new PlayerModel<LivingEntity>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE,slim),64,64).bakeRoot(),slim);h.young=false;return h;
    }
    static float[] centroid(DrapedMantleSurface surf){
        float[] p=surf.copyPositions();float z=0,x=0,y=0;int n=0;
        // The lowest ~quarter of the author mesh are the freely hanging hem.
        // Index order may interleave shoulders and hem; identify the authored
        // hem indices in the topology via the undeformed initial state below.
        for(int i=0;i<p.length;i+=3)if(p[i+1]>13){x+=p[i];y+=p[i+1];z+=p[i+2];n++;}
        return new float[]{x/n,y/n,z/n};
    }
    static void capture(WearableArmorModel model,HumanoidModel<?> hum,Path path)throws Exception{
        try(var d=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))){
            var cap=new DrapedMantlePreview.Capture(d);
            cap.skin=true;
            for(ModelPart part:new ModelPart[]{hum.head,hum.body,hum.rightArm,hum.leftArm,hum.rightLeg,hum.leftLeg})
                part.render(new PoseStack(),cap,15728880,0,1,1,1,1);
            cap.skin=false;
            for(int k=0;k<4;k++){
                set(model,"slot",k);model.renderToBuffer(new PoseStack(),cap,15728880,0,1,1,1,1);
            }
            set(model,"slot",1);
        }
    }
    public static void main(String[] args)throws Exception{
        Path out=Path.of(args[1]);Files.createDirectories(out);
        try(var jar=new ZipFile(args[0])){
            var mesh=WearableMesh.load(jar.getInputStream(jar.getEntry("assets/nightfall/mesh/commander.nfw")));
            fld(WearableMesh.class,"commander").set(null,mesh);
            var cloth=mesh.groups().stream().filter(g->g.cloth()!=null).toList();
            for(boolean slim:new boolean[]{true,false}){
                var hum=humanoid(slim);var m=new WearableArmorModel(false);
                set(m,"base",hum);set(m,"slim",slim);set(m,"slot",1);
                var pm=WearableArmorModel.class.getDeclaredMethod("makeMantlePose");pm.setAccessible(true);
                var discard=new Discard();
                float yaw=0,speed=0,x=0,z=0,y=0,phase=0;
                float worstStretch=0,restZ=0,runZ=0,stopZ=0,settleZ=0;int interior=0,faceInterior=0,frames=0,totalPoints=0,maxInside=0;
                int[] captures={50,128,160,180,225,270,302,342};
                String[] names={"rest","run","turn","stop","settle","jump","fall","attack"};
                long start=System.nanoTime();
                for(int f=0;f<380;f++){
                    float target=f>=60&&f<170?.31f:0;
                    if(f>=250&&f<306)target=.22f;
                    // hard stop at f170. Movement at fixed sample rate.
                    speed=target;
                    yaw=f<135?0:f<157?(f-135)*90f/22:90;
                    x-=speed*(float)Math.sin(Math.toRadians(yaw))/3;
                    z+=speed*(float)Math.cos(Math.toRadians(yaw))/3;
                    if(f>=250&&f<=287){
                        float t=(f-250)/3f;
                        y=Math.max(0,.42f*t-.034f*t*t);
                    }else y=0;
                    phase+=speed*1.24f;
                    float gait=speed>.01f?(float)Math.sin(phase)*1.02f:0;
                    hum.rightArm.xRot=gait;hum.leftArm.xRot=-gait;
                    hum.rightArm.zRot=.075f;hum.leftArm.zRot=-.075f;
                    hum.rightLeg.xRot=-gait;hum.leftLeg.xRot=gait;
                    if(f>=322&&f<356){hum.rightArm.xRot=-1.3f;hum.rightArm.zRot=.65f;hum.rightArm.yRot=-.35f;}
                    else hum.rightArm.yRot=0;
                    if(f>=250&&f<=287){hum.rightLeg.xRot=-.5f;hum.leftLeg.xRot=.36f;}
                    float dy=f>=250&&f<=287?.42f-.068f*(f-250)/3f:0;
                    var frame=WearableMotion.frame(hum.rightLeg.xRot,hum.leftLeg.xRot,speed,0,dy,y==0,speed>.3f,phase,1,0);
                    set(m,"frame",frame);
                    set(m,"clothClock",new WearableArmorModel.Clock(f/3.0,x,y,z,yaw));
                    m.renderToBuffer(new PoseStack(),discard,15728880,0,1,1,1,1);
                    var surf=(DrapedMantleSurface)fld(WearableArmorModel.class,"surface").get(m);
                    var state=(DrapedMantlePhysics.State)fld(WearableArmorModel.class,"localState").get(m);
                    float[] p=surf.copyPositions();
                    for(float v:p)check(Float.isFinite(v)&&Math.abs(v)<55,"stable finite positions at "+f);
                    float stretch=surf.topology().maxStretch(p,slim);if(stretch>worstStretch&&stretch>2.8f)System.out.println("frame "+f+" "+surf.topology().stretchInfo(p,slim));worstStretch=Math.max(stretch,worstStretch);
                    var pose=(DrapedMantleMotion.Pose)pm.invoke(m);
                    int bad=0;
                    for(var g:cloth){
                        var cg=surf.group(g);float[] q=new float[12];
                        for(int k=0;k<cg.ids().length;k+=4){
                            for(int j=0;j<4;j++){
                                surf.vertex(cg,k+j,q,3*j);
                                float a=q[3*j],b=q[3*j+1],c=q[3*j+2];
                                if(pose.rightArm.contains(a,b,c,.28f)||pose.leftArm.contains(a,b,c,.28f)
                                   ||pose.rightLeg.contains(a,b,c,.32f)||pose.leftLeg.contains(a,b,c,.32f))bad++;
                                totalPoints++;
                            }
                            float a=(q[0]+q[3]+q[6]+q[9])/4,b=(q[1]+q[4]+q[7]+q[10])/4,c=(q[2]+q[5]+q[8]+q[11])/4;
                            if(pose.rightArm.contains(a,b,c,.2f)||pose.leftArm.contains(a,b,c,.2f)
                                   ||pose.rightLeg.contains(a,b,c,.2f)||pose.leftLeg.contains(a,b,c,.2f))faceInterior++;
                        }
                    }
                    interior+=bad;maxInside=Math.max(maxInside,bad);frames++;
                    float[] center=centroid(surf);
                    if(f==50)restZ=center[2];if(f==128)runZ=center[2];if(f==180)stopZ=center[2];if(f==225)settleZ=center[2];
                    for(int k=0;k<captures.length;k++)if(f==captures[k]){
                        System.out.printf("%s %-7s hem center=(%.2f, %.2f, %.2f), stretch=%.2f, internal=%d, steps=%d%n",slim?"Alex":"Steve",names[k],center[0],center[1],center[2],stretch,bad,state.steps());
                        if(slim)capture(m,hum,out.resolve(names[k]+".bin"));
                        // An identical-time second render must not integrate again.
                        int before=state.steps();
                        m.renderToBuffer(new PoseStack(),discard,15728880,0,1,1,1,1);
                        check(state.steps()==before,"duplicate render stepped simulation");
                    }
                }
                var surf=(DrapedMantleSurface)fld(WearableArmorModel.class,"surface").get(m);
                var state=(DrapedMantlePhysics.State)fld(WearableArmorModel.class,"localState").get(m);
                System.out.printf("%s nodes=%d pinned=%d constraints=%d frames=%d steps=%d resets=%d maxStretch=%.2f pointInside=%d/%d maxInsideFrame=%d faceCenterInside=%d elapsed=%.2fs%n",
                    slim?"Alex":"Steve",surf.topology().points(),surf.topology().pinnedCount(),surf.topology().constraintCount(),frames,state.steps(),state.resets(),worstStretch,interior,totalPoints,maxInside,faceInterior,(System.nanoTime()-start)/1e9);
                check(runZ>restZ+1,"running didn't lift cloth rearward");
                check(Math.abs(settleZ-restZ)<2,"cloth did not settle");
                check(worstStretch<8f,"unstable stretch");
                check(state.resets()==1,"unexpected reset");
                // Teleport and disabled handling.
                set(m,"clothClock",new WearableArmorModel.Clock(400/3.0,90000,100,90000,yaw));
                m.renderToBuffer(new PoseStack(),discard,15728880,0,1,1,1,1);
                check(state.resets()==2,"teleport was not reset");
                set(m,"frame",WearableMotion.frame(0,0,0,0,0,true,false,0,0,0));
                set(m,"clothClock",new WearableArmorModel.Clock(401/3.0,90000,100,90000,yaw));
                m.renderToBuffer(new PoseStack(),discard,15728880,0,1,1,1,1);
                int oldSteps=state.steps();
                set(m,"clothClock",new WearableArmorModel.Clock(402/3.0,90000,100,90000,yaw));
                m.renderToBuffer(new PoseStack(),discard,15728880,0,1,1,1,1);
                check(state.steps()==oldSteps,"disabled motion advanced");
            }
        }
        System.out.println("PASS: actual renderer / fixed-step sequences, turn, jump, recovery, duplicate render, teleport, disabled.");
    }
}
