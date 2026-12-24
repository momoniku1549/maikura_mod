import com.nightfall.regalia.client.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.LivingEntity;
import java.util.*;
import java.util.zip.ZipFile;
import java.lang.reflect.*;

/** CPU-only test with the actual humanoid model-part transforms. */
public final class DrapedMantleMotionTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static void field(Object instance,String name,Object value)throws Exception{
        Field f=instance.getClass().getDeclaredField(name);f.setAccessible(true);f.set(instance,value);
    }
    record Case(String name,float r,float l,float rz,float lz,float ry,float ly,float rl,float ll,float speed,float up,boolean special){}
    public static void main(String[] args)throws Exception{
        var mk=WearableArmorModel.class.getDeclaredMethod("makeMantlePose");mk.setAccessible(true);
        var cases=List.of(
            new Case("rest",0,0,0,0,0,0,0,0,0,0,false),
            new Case("walk",.58f,-.58f,.08f,-.08f,0,0,-.6f,.6f,.19f,0,false),
            new Case("sprint",1.03f,-1.03f,.14f,-.14f,.1f,-.1f,-1.1f,1.1f,.36f,0,false),
            new Case("jump",-.65f,.42f,.18f,-.18f,0,0,.35f,-.83f,.28f,.42f,false),
            new Case("fall",.42f,-.32f,.18f,-.18f,0,0,-.3f,.8f,.22f,-.58f,false),
            new Case("slash",-1.75f,.18f,.1f,-.12f,-.45f,0,-.22f,.35f,.14f,0,false),
            new Case("block",-1.05f,-.28f,.08f,-.1f,.68f,0,.2f,-.2f,0,0,false),
            new Case("aim",-1.57f,-1.48f,.1f,-.12f,.25f,-.6f,0,0,0,0,false),
            new Case("swim",-2.7f,-.15f,0,0,.15f,-.12f,.45f,-.45f,.2f,0,true),
            new Case("outward",-.6f,-.1f,.70f,-.1f,0,0,0,0,0,0,false));
        try(var jar=new ZipFile(args[0])){
            var mesh=WearableMesh.load(jar.getInputStream(jar.getEntry("assets/nightfall/mesh/commander.nfw")));
            var cloth=mesh.groups().stream().filter(g->(g.flags()&WearableMesh.MANTLE_CLOTH)!=0).toList();
            var model=new WearableArmorModel(false);
            var hum=new HumanoidModel<LivingEntity>(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE,0),64,32).bakeRoot());
            hum.young=false;
            field(model,"base",hum);
            int poses=0;
            for(boolean slim:new boolean[]{true,false}){
                field(model,"slim",slim);
                // Slim shoulders in the vanilla 1.20.1 player model are 0.5 px lower.
                hum.rightArm.y=hum.leftArm.y=slim?2.5f:2;
                for(Case c:cases){
                    hum.rightArm.xRot=c.r;hum.leftArm.xRot=c.l;
                    hum.rightArm.zRot=c.rz;hum.leftArm.zRot=c.lz;
                    hum.rightArm.yRot=c.ry;hum.leftArm.yRot=c.ly;
                    hum.rightLeg.xRot=c.rl;hum.leftLeg.xRot=c.ll;
                    hum.head.yRot=c.name.equals("aim")?.85f:0;
                    // Additional crouched body pose, with translated arm and head pivots.
                    hum.body.xRot=c.name.equals("block")?.5f:0;
                    field(model,"special",c.special);
                    var frame=WearableMotion.frame(c.rl,c.ll,c.speed,0,c.up,c.up==0,!c.special,3,c.special?0:1,hum.head.yRot);
                    field(model,"frame",frame);
                    var pose=(DrapedMantleMotion.Pose)mk.invoke(model);
                    int insideArm=0,insideLeg=0,points=0;
                    var surface=new DrapedMantleSurface(mesh);
                    surface.prepare(pose);
                    float maxDisplacement=0;
                    Map<String,float[]> shared=new HashMap<>();
                    for(var g:cloth){
                        float[] v=g.vertices();
                        for(int i=0;i<v.length;i+=5){
                            float[] p=new float[3];surface.vertex(surface.group(g),i/5,p,0);
                            for(float q:p)check(Float.isFinite(q)&&Math.abs(q)<48,"finite bounded pose");
                            float disp=(float)Math.sqrt(Math.pow(p[0]-pose.widenedX(v[i]),2)+Math.pow(p[1]-v[i+1],2)+Math.pow(p[2]-v[i+2],2));
                            maxDisplacement=Math.max(maxDisplacement,disp);
                            if(pose.rightArm.contains(p[0],p[1],p[2],.26f)||pose.leftArm.contains(p[0],p[1],p[2],.26f))insideArm++;
                            if(pose.rightLeg.contains(p[0],p[1],p[2],.30f)||pose.leftLeg.contains(p[0],p[1],p[2],.30f))insideLeg++;
                            int j4=i/5*4;float[] a=g.cloth();
                            String key=Math.round(a[j4]*10000)+":"+Math.round(a[j4+1]*10000)+":"+Math.round(a[j4+2]*10000)+":"+Math.round(a[j4+3]*10000);
                            float[] prior=shared.putIfAbsent(key,p);
                            if(prior!=null)for(int j=0;j<3;j++)check(Math.abs(prior[j]-p[j])<.015,"shared cloth edge continuity "+key);
                            points++;
                        }
                    }
                    System.out.printf("%s %s: %d points, arm interior %d, leg interior %d, max displacement %.2f px%n",slim?"Alex":"Steve",c.name,points,insideArm,insideLeg,maxDisplacement);
                    check(insideArm==0&&insideLeg==0,"remaining internal mesh points in "+c.name);
                    check(maxDisplacement<18,"unbounded stretching");
                    poses++;
                }
            }
            // Framerate-independent smooth transition; repeated draws at same time stay stable.
            var state=new DrapedMantleMotion.WindState();
            var idle=WearableMotion.frame(0,0,0,0,0,true,false,0,1,0);
            var moving=WearableMotion.frame(0,0,.32f,0,.42f,false,true,1,1,0);
            state.sample(idle,0);
            var mid=state.sample(moving,1);
            check(mid.speed()>0&&mid.speed()<moving.speed(),"wind eases in");
            check(state.sample(moving,1).speed()==mid.speed(),"same frame stable");
            var eased=state.sample(idle,2);
            check(eased.speed()>0&&eased.speed()<mid.speed(),"wind eases out");
            System.out.println("PASS: "+poses+" posed collision and shared-coordinate tests; smoothing verified.");
        }
    }
}
