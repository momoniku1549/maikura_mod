import com.nightfall.weapons.client.CrimsonArc;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
public class CrimsonArcTest extends CatalystMeshSmokeTest.Counter {
 public record Slash(int value){
    public int getColor(){return value;}
    public Object getShooter(){return null;}
 }
 int expected;
 public VertexConsumer vertex(double x,double y,double z){return this;}
 public VertexConsumer color(int r,int g,int b,int a){
    if(a!=expected||r<=b*5||g>=b||r>225)throw new AssertionError();
    count++;return this;
 }
 public static void main(String[] args){
    if(!CrimsonArc.applies(new Slash(0x6edc082d))||CrimsonArc.applies(new Slash(0xffdc082d))||CrimsonArc.applies(new Slash(-1)))throw new AssertionError("scope");
    var test=new CrimsonArcTest();
    var stream=CrimsonArc.wrap(x->test).getBuffer(null);
    for(int shade:new int[]{34,64,85,220,255})for(int alpha=0;alpha<=255;alpha++){
        test.expected=alpha;
        stream.vertex(new Matrix4f(),0,0,0).color(shade,shade,shade,alpha);
    }
    if(test.count!=1280)throw new AssertionError();
    System.out.println("PASS native arc tint: 1280 samples, alpha unchanged, unrelated effects excluded.");
 }
}
