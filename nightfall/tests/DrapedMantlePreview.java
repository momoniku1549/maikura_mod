import com.nightfall.regalia.client.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.LivingEntity;
import java.util.zip.ZipFile;
import java.lang.reflect.*;
import java.io.*;
import java.nio.file.*;
/** Dump exact CPU-side rendered vertex streams from the armor renderer. */
public class DrapedMantlePreview {
    static void field(Class<?> cl,Object instance,String n,Object v)throws Exception{var f=cl.getDeclaredField(n);f.setAccessible(true);f.set(instance,v);}
    static class Capture implements VertexConsumer{
        DataOutputStream d;float x,y,z,u,v,nx,ny,nz;boolean skin;
        Capture(DataOutputStream d){this.d=d;}
        public VertexConsumer vertex(double a,double b,double c){x=(float)a;y=(float)b;z=(float)c;return this;}
        public VertexConsumer color(int r,int g,int b,int a){return this;}
        public VertexConsumer uv(float a,float b){u=a;v=b;return this;}
        public VertexConsumer overlayCoords(int a,int b){return this;}
        public VertexConsumer uv2(int a,int b){return this;}
        public VertexConsumer normal(float a,float b,float c){nx=a;ny=b;nz=c;return this;}
        public void endVertex(){try{
            d.writeFloat(x);d.writeFloat(1.5f-y);d.writeFloat(-z);
            d.writeFloat(u);d.writeFloat(v);d.writeFloat(nx);d.writeFloat(-ny);d.writeFloat(-nz);d.writeFloat(skin?1:0);
        }catch(IOException e){throw new UncheckedIOException(e);}}
        public void defaultColor(int r,int g,int b,int a){}public void unsetDefaultColor(){}
    }
    public static void main(String[] args)throws Exception{
        try(var jar=new ZipFile(args[0])){
            var mesh=WearableMesh.load(jar.getInputStream(jar.getEntry("assets/nightfall/mesh/commander.nfw")));
            field(WearableMesh.class,null,"commander",mesh);
            var model=new WearableArmorModel(false);
            var hum=new PlayerModel<LivingEntity>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE,true),64,64).bakeRoot(),true);
            hum.young=false;
            field(WearableArmorModel.class,model,"base",hum);
            field(WearableArmorModel.class,model,"slim",true);
            var dir=Path.of(args[1]);Files.createDirectories(dir);
            for(String pose:new String[]{"rest","run","jump","arm"}){
                float ar=0,al=0,az=0,lz=0,lr=0,ll=0,speed=0,dy=0;
                if(pose.equals("run")){ar=.95f;al=-.95f;az=.09f;lz=-.09f;lr=-1.0f;ll=1.0f;speed=.34f;}
                if(pose.equals("jump")){ar=-.62f;al=.42f;lr=.4f;ll=-.72f;speed=.24f;dy=.42f;}
                if(pose.equals("arm")){ar=-.58f;az=.72f;al=-.12f;lz=-.06f;}
                hum.rightArm.xRot=ar;hum.leftArm.xRot=al;hum.rightArm.zRot=az;hum.leftArm.zRot=lz;
                hum.rightLeg.xRot=lr;hum.leftLeg.xRot=ll;
                var f=WearableMotion.frame(lr,ll,speed,0,dy,dy==0,speed>.3f,2,1,0);
                field(WearableArmorModel.class,model,"frame",f);
                try(var d=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(dir.resolve(pose+".bin"))))){
                    var cap=new Capture(d);
                    cap.skin=true;
                    for(var part:new net.minecraft.client.model.geom.ModelPart[]{hum.head,hum.body,hum.rightArm,hum.leftArm,hum.rightLeg,hum.leftLeg})
                        part.render(new PoseStack(),cap,15728880,0,1,1,1,1);
                    cap.skin=false;
                    for(int i=0;i<4;i++){
                        field(WearableArmorModel.class,model,"slot",i);
                        model.renderToBuffer(new PoseStack(),cap,15728880,0,1,1,1,1);
                    }
                }
            }
            System.out.println("Actual CPU renderer pose streams captured.");
        }
    }
}
