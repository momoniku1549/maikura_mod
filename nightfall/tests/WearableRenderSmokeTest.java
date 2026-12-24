import com.nightfall.regalia.client.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.LivingEntity;
import java.util.zip.ZipFile;
import java.lang.reflect.Field;
/** Exercises the actual mesh-to-VertexConsumer pipeline without a GL window. */
public final class WearableRenderSmokeTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static void field(Class<?> cls,Object instance,String name,Object value)throws Exception{
        Field f=cls.getDeclaredField(name);f.setAccessible(true);f.set(instance,value);
    }
    static final class Capture implements VertexConsumer{
        int count;double hash;float x,y,z;
        public VertexConsumer vertex(double a,double b,double c){
            check(Double.isFinite(a)&&Double.isFinite(b)&&Double.isFinite(c)&&Math.abs(a)<4&&Math.abs(b)<4&&Math.abs(c)<4,"finite world vertex");
            x=(float)a;y=(float)b;z=(float)c;return this;
        }
        public VertexConsumer color(int r,int g,int b,int a){return this;}
        public VertexConsumer uv(float u,float v){check(Float.isFinite(u)&&Float.isFinite(v)&&u>=0&&u<=1&&v>=0&&v<=1,"UV");return this;}
        public VertexConsumer overlayCoords(int u,int v){return this;}
        public VertexConsumer uv2(int u,int v){return this;}
        public VertexConsumer normal(float a,float b,float c){check(Float.isFinite(a)&&Float.isFinite(b)&&Float.isFinite(c)&&a*a+b*b+c*c>.3,"normal");return this;}
        public void endVertex(){count++;hash+=(x+2*y+4*z)*count;}
        public void defaultColor(int r,int g,int b,int a){}
        public void unsetDefaultColor(){}
    }
    public static void main(String[] args)throws Exception{
        try(var jar=new ZipFile(args[0])){
            for(boolean coat:new boolean[]{false}){
                String file=coat?"dusk_overcoat":"commander";
                var mesh=WearableMesh.load(jar.getInputStream(jar.getEntry("assets/nightfall/mesh/"+file+".nfw")));
                field(WearableMesh.class,null,coat?"coat":"commander",mesh);
                var model=new WearableArmorModel(coat);
                var humanoid=new HumanoidModel<LivingEntity>(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE,0),64,32).bakeRoot());
                humanoid.young=false;
                field(WearableArmorModel.class,model,"base",humanoid);
                field(WearableArmorModel.class,model,"frame",WearableMotion.frame(0,0,0,0,0,true,false,0,0,0));
                int totals=0;
                for(int slot:coat?new int[]{4}:new int[]{0,1,2,3}){
                    field(WearableArmorModel.class,model,"slot",slot);field(WearableArmorModel.class,model,"slim",true);
                    int expected=mesh.groups().stream().filter(g->g.slot()==slot).mapToInt(g->g.vertices().length/5).sum();
                    Capture rest=new Capture();model.renderToBuffer(new PoseStack(),rest,15728880,0,1,1,1,1);
                    check(rest.count==expected,"rest complete "+file+" slot "+slot+" "+rest.count+"/"+expected);
                    totals+=rest.count;
                    humanoid.rightArm.xRot=.5f;humanoid.leftArm.xRot=-.5f;humanoid.head.yRot=.5f;
                    field(WearableArmorModel.class,model,"slim",false);
                    field(WearableArmorModel.class,model,"frame",WearableMotion.frame(1,-1,.35f,.05f,.35f,false,true,2,1,.5f));
                    Capture action=new Capture();model.renderToBuffer(new PoseStack(),action,15728880,0,1,1,1,1);
                    check(action.count==expected,"active complete "+file+" slot "+slot+" "+action.count+"/"+expected);
                    if(slot==1||slot==4)check(Math.abs(rest.hash-action.hash)>.1,"motion and arm follow");
                    humanoid.rightArm.xRot=0;humanoid.leftArm.xRot=0;humanoid.head.yRot=0;
                    field(WearableArmorModel.class,model,"frame",WearableMotion.frame(0,0,0,0,0,true,false,0,0,0));
                }
                if(!coat){
                    field(WearableArmorModel.class,model,"slot",1);
                    field(WearableArmorModel.class,model,"hideCommanderCape",true);
                    var hiddenCape=new Capture();model.renderToBuffer(new PoseStack(),hiddenCape,15728880,0,1,1,1,1);
                    int visible=mesh.groups().stream().filter(g->g.slot()==1&&(g.flags()&WearableMesh.CAPE)==0&&!g.name().startsWith("Body_Cape_Fastener"))
                        .mapToInt(g->g.vertices().length/5).sum();
                    check(hiddenCape.count==visible,"hooded mantle hides only commander cape");
                    for(var arm:net.minecraft.world.entity.HumanoidArm.values()){
                        field(WearableArmorModel.class,model,"stowedArm",arm);
                        int limb=arm==net.minecraft.world.entity.HumanoidArm.LEFT?WearableMesh.LEFT_ARM:WearableMesh.RIGHT_ARM;
                        int hidden=mesh.groups().stream().filter(g->g.slot()==1&&g.limb()==limb&&(g.flags()&WearableMesh.CAPE)==0&&!g.name().startsWith("Body_Cape_Fastener"))
                            .mapToInt(g->g.vertices().length/5).sum();
                        var stowed=new Capture();model.renderToBuffer(new PoseStack(),stowed,15728880,0,1,1,1,1);
                        check(hidden>0&&stowed.count==visible-hidden,"only offhand armor sleeve suppressed");
                    }
                }
                System.out.println("PASS: "+file+" actual renderer emitted "+totals+" rest vertices, all active poses finite; slot selection and layer suppression checked.");
            }
        }
    }
}
