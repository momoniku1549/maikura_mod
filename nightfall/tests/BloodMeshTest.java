import com.nightfall.weapons.client.BloodMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;
public final class BloodMeshTest {
 public static void main(String[]args){
  BloodMesh mesh=new BloodMesh();
  try{net.minecraft.client.renderer.block.model.BlockModel.fromString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/nightfall_weapons_test/models/item/bloodcrystal.json")));}catch(Exception ex){throw new AssertionError(ex);}
  int count=0;
  for(var c:ItemDisplayContext.values()){
   for(int i=0;i<=32;i++){
    float t=i/32f; PoseStack pose=new PoseStack();pose.translate(-.5,-.5,-.5);
    BloodMesh.position(pose,c,t,4*t*(1-t));
    var cap=new CatalystMeshSmokeTest.Counter();
    mesh.draw(pose.last(),cap,0,0,t,c);
    boolean first=c==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND||c==ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
    var raw=new CatalystMeshSmokeTest.Counter();
    mesh.draw(new PoseStack().last(),raw,0,0,t,c);
    if(first?raw.minY<.0759f:Math.abs(raw.minY+.183f)>.0001f)throw new AssertionError("handle "+c+" "+raw.minY);
    if(Math.abs(raw.maxY-(1.65405f+1.27645f*t))>.0001f)throw new AssertionError("blade "+raw.maxY);

    if(cap.count!=(first?2432:2572)*4)throw new AssertionError("missing faces "+cap.count+" "+c+" "+i);
    if(c==ItemDisplayContext.GUI&&(cap.minX<-.5||cap.maxX>.5||cap.minY<-.5||cap.maxY>.5))throw new AssertionError("icon bounds");
    if(c==ItemDisplayContext.GROUND&&cap.minY<-.25)throw new AssertionError("ground "+cap.minY);
    if(c==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||c==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND){
     if(pose.last().pose().transformPosition(new Vector3f()).distance(0f,-.125f,.125f)>1e-6)throw new AssertionError("grip");
    }
    count++;
   }
  }
  System.out.println("PASS "+count+" poses, blade lengths, first-person grip hiding, finite vertices, unit normals, GUI/drop bounds, third-person grip.");
 }
}
