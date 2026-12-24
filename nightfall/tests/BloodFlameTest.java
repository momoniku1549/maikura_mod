import com.nightfall.weapons.client.BloodFlames;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.Vec3;
public class BloodFlameTest extends CatalystMeshSmokeTest.Counter {
 public VertexConsumer vertex(double x,double y,double z){if(!Double.isFinite(x+y+z))throw new AssertionError();return this;}
 public VertexConsumer color(int r,int g,int b,int a){if(r<g||r<b||a!=255)throw new AssertionError();return this;}
 public VertexConsumer uv(float x,float y){return this;}
 public VertexConsumer overlayCoords(int u,int v){return this;}
 public VertexConsumer uv2(int u,int v){return this;}
 public VertexConsumer normal(float x,float y,float z){return this;}
 public void endVertex(){count++;}
 public static void main(String[] args){
  int checked=0;
  for(int quality=0;quality<=3;quality++)for(int i=0;i<=40;i++)for(int roll=0;roll<360;roll+=30){
    var v=new BloodFlameTest();
    BloodFlames.draw(new PoseStack(),v,Vec3.ZERO,new Vec3(0,0,1),new Vec3(1,0,0),new Vec3(0,1,0),roll,13L,quality,i*.25f);
    if((v.count==0)!=(quality==0||i==40)||v.count%4!=0||v.count>500)throw new AssertionError();
    checked++;
  }
  System.out.println("PASS "+checked+" blood flame frames, colour, finite geometry, quality settings and expiry.");
 }
}
