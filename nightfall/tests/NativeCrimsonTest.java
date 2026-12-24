import com.nightfall.weapons.client.CrimsonArc;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
import com.mojang.blaze3d.vertex.*;
public class NativeCrimsonTest extends CatalystMeshSmokeTest.Counter {
 int colours;
 public VertexConsumer vertex(double x,double y,double z){return this;}
 public VertexConsumer uv(float u,float v){return this;}
 public VertexConsumer uv2(int u,int v){return this;}
 public VertexConsumer normal(float x,float y,float z){return this;}
 public VertexConsumer overlayCoords(int u,int v){return this;}
 public VertexConsumer color(int r,int g,int b,int a){
    if(r<100||r>225||b>=r/5||g>=b)throw new AssertionError("white arc");
    colours++;return this;
 }
 public void endVertex(){count++;}
 public static void main(String[] args)throws Exception {
  var out=new NativeCrimsonTest();
  try(var in=NativeCrimsonTest.class.getResourceAsStream("/assets/slashblade/model/util/slash.obj")){
   var obj=new WavefrontObject("slash.obj",in);
   for(int c:new int[]{0xffffffff,0xff555555,0xffdc082d,0x55555555})
     obj.tessellateOnly(new CrimsonArc(out),new PoseStack(),15728880,c,"base");
   if(out.count==0||out.colours!=out.count||out.count%3!=0)throw new AssertionError();
   System.out.println("PASS native SlashBlade OBJ: "+out.count+" vertices crimson");
  }
 }
}
