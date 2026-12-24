import java.nio.file.*;
import mods.flammpfeil.slashblade.client.renderer.model.obj.WavefrontObject;
public class CrimsonObjTest {
 public static void main(String[] args)throws Exception {
  try(var in=Files.newInputStream(Path.of("src/main/resources/assets/nightfall_weapons_test/model/crimson.obj"))){
   var obj=new WavefrontObject("crimson.obj",in);
   if(obj.groupObjects.size()!=7||obj.vertices.isEmpty())throw new AssertionError();
   System.out.println("PASS Resharped OBJ loader "+obj.groupObjects.size()+" groups, "+obj.vertices.size()+" vertices");
  }
 }
}
