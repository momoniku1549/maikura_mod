import com.nightfall.regalia.client.*;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import java.util.zip.ZipFile;
import java.lang.reflect.*;

/** Same linear trajectory at different display sample rates. */
public class DrapedMantleRateTest {
    static void set(Object a,String n,Object v)throws Exception{var f=a.getClass().getDeclaredField(n);f.setAccessible(true);f.set(a,v);}
    static float[] run(DrapedMantleSurface surf,DrapedMantleMotion.Pose pose,int fps){
        var state=surf.newState();
        int frames=fps*3;
        for(int n=0;n<=frames;n++){
            double t=(double)n*20/fps;
            double z=.24*Math.max(0,Math.min(35,t)-10);
            var sample=new DrapedMantlePhysics.Sample(t,0,0,z,0,new Matrix4f(),pose,1);
            surf.prepare(state,sample);
        }
        if(state.steps()!=192||state.resets()!=1)throw new AssertionError("wrong fixed step count "+state.steps()+" resets="+state.resets());
        System.out.printf("%d FPS: %d solver steps incl. startup, %d reset%n",fps,state.steps(),state.resets());
        return surf.copyPositions();
    }
    public static void main(String[] args)throws Exception{
        try(var jar=new ZipFile(args[0])){
            var mesh=WearableMesh.load(jar.getInputStream(jar.getEntry("assets/nightfall/mesh/commander.nfw")));
            var h=new PlayerModel<LivingEntity>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE,true),64,64).bakeRoot(),true);
            h.young=false;
            var model=new WearableArmorModel(false);
            set(model,"base",h);set(model,"slim",true);set(model,"frame",WearableMotion.frame(0,0,0,0,0,true,false,0,1,0));
            var fn=model.getClass().getDeclaredMethod("makeMantlePose");fn.setAccessible(true);
            var pose=(DrapedMantleMotion.Pose)fn.invoke(model);
            var surf=new DrapedMantleSurface(mesh);
            float[] a=run(surf,pose,30),b=run(surf,pose,60),c=run(surf,pose,120);
            float worst=0;
            for(int i=0;i<a.length;i++)worst=Math.max(worst,Math.max(Math.abs(a[i]-b[i]),Math.abs(b[i]-c[i])));
            System.out.printf("Max position difference %.6f model pixels%n",worst);
            if(worst>.15f)throw new AssertionError("frame-rate drift");
            System.out.println("PASS: fixed-step motion at 30, 60, 120 FPS for identical continuous torso trajectory.");
        }
    }
}
