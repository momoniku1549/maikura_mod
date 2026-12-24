import java.nio.file.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;
import com.mojang.math.Axis;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import javax.imageio.ImageIO;

/** Real Minecraft JSON model parser and transform checks; no OpenGL. */
public class VoxelModelSmokeTest {
 public static void main(String[] args) throws Exception {
  Path assets=Path.of(args[0]);
  var vanilla=BlockModel.fromStream(new InputStreamReader(VoxelModelSmokeTest.class.getResourceAsStream("/assets/minecraft/models/item/handheld.json")));
  var generated=BlockModel.fromStream(new InputStreamReader(VoxelModelSmokeTest.class.getResourceAsStream("/assets/minecraft/models/item/generated.json")));
  var sprite=ImageIO.read(VoxelModelSmokeTest.class.getResourceAsStream("/assets/minecraft/textures/item/diamond_sword.png"));
  double minD=Double.POSITIVE_INFINITY,maxD=Double.NEGATIVE_INFINITY;
  // Use the bottom-left to top-right axial extent of the actual sword sprite.
  for(int x=0;x<sprite.getWidth();x++)for(int y=0;y<sprite.getHeight();y++)
    if((sprite.getRGB(x,y)>>>24)>0){
      minD=Math.min(minD,(x+sprite.getHeight()-1-y)/Math.sqrt(2.0));
      maxD=Math.max(maxD,(x+sprite.getHeight()-y+1)/Math.sqrt(2.0));
    }
  double vanillaLength=(maxD-minD)/sprite.getWidth();
  System.out.printf("Vanilla sword axial silhouette: %.4f model pixels%n",vanillaLength*16);
  var vanillaGrip=new Vector3f(3.5F/16F-.5F,3.5F/16F-.5F,0F);
  for(String name:List.of("rapier","dagger")){
    var path=assets.resolve("nightfall_weapons_test/models/item/"+name+".json");
    String json=Files.readString(path);
    var model=BlockModel.fromString(json);
    var entries=JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("elements");
    Vector3f grip=null;
    float bladeThickness=0;
    for(int i=0;i<entries.size();i++){
      var element=model.getElements().get(i);
      String label=entries.get(i).getAsJsonObject().get("name").getAsString();
      if(label.equals("wrapped grip")||label.equals("grip")){
        grip=new Vector3f(element.from).add(element.to).mul(.5F/16F).sub(.5F,.5F,.5F);
      }
      if(label.startsWith("blade slender")||label.startsWith("blade flats"))bladeThickness=(element.to.z-element.from.z);
    }
    if(grip==null||grip.length()>1e-6F)throw new AssertionError("grip pivot does not align "+grip);
    if(bladeThickness<=0||bladeThickness>.53F)throw new AssertionError("blade is too thick: "+bladeThickness);
    var loc=new ResourceLocation("nightfall_weapons_test","item/"+name);
    var texture=new ResourceLocation("nightfall_weapons_test","item/nocturne_voxel");
    if(!model.getMaterial("atlas").texture().equals(texture))throw new AssertionError("atlas material missing");
    if(!Files.isRegularFile(assets.resolve(texture.getNamespace()+"/textures/"+texture.getPath()+".png")))throw new AssertionError("atlas missing on disk");
    var corners=new ArrayList<Vector3f>();
    int faces=0;
    for(var part:model.getElements()) {
      for(var face:part.faces.entrySet()) {
        if(!model.getMaterial(face.getValue().texture).texture().equals(texture))throw new AssertionError("unresolved face texture");
        for(float uv:face.getValue().uv.uvs)if(uv<0||uv>16)throw new AssertionError("invalid UV");
        faces++;
      }
      for(int i=0;i<8;i++){
        var v=new Vector3f((i&1)==0?part.from.x:part.to.x,(i&2)==0?part.from.y:part.to.y,(i&4)==0?part.from.z:part.to.z).div(16);
        if(part.rotation!=null){
          var r=part.rotation;
          v.sub(r.origin());
          float rad=(float)Math.toRadians(r.angle());
          switch(r.axis()){case X->v.rotateX(rad);case Y->v.rotateY(rad);case Z->v.rotateZ(rad);}
          v.add(r.origin());
        }
        corners.add(v);
      }
    }
    int expected=name.equals("rapier")?372:108;
    if(faces!=expected)throw new AssertionError("face count: "+faces);
    for(var context:List.of(ItemDisplayContext.GUI,ItemDisplayContext.FIXED,ItemDisplayContext.GROUND,ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,ItemDisplayContext.THIRD_PERSON_LEFT_HAND,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,ItemDisplayContext.FIRST_PERSON_LEFT_HAND)){
      var tr=model.getTransforms().getTransform(context);
      if(tr.scale.x<=0)throw new AssertionError("missing transform");
      PoseStack pose=new PoseStack();
      tr.apply(context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND,pose);
      float minX=Float.POSITIVE_INFINITY,maxX=Float.NEGATIVE_INFINITY,minY=Float.POSITIVE_INFINITY,maxY=Float.NEGATIVE_INFINITY;
      for(var corner:corners){
        Vector3f point=new Vector3f(corner).sub(.5F,.5F,.5F).mulPosition(pose.last().pose());
        if(!Float.isFinite(point.x)||!Float.isFinite(point.y)||!Float.isFinite(point.z))throw new AssertionError("nonfinite vertex");
        minX=Math.min(minX,point.x);maxX=Math.max(maxX,point.x);minY=Math.min(minY,point.y);maxY=Math.max(maxY,point.y);
      }
      if((context==ItemDisplayContext.GUI||context==ItemDisplayContext.FIXED)&&Math.max(Math.max(Math.abs(minX),Math.abs(maxX)),Math.max(Math.abs(minY),Math.abs(maxY)))>.501F)throw new AssertionError("clipped "+context+" "+minX+" "+maxX+" "+minY+" "+maxY);
      if(context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND||context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND||context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND){
        // Project transformed model vertices onto the weapon's transformed
        // longitudinal axis, independent of perspective/camera angle.
        var along=new Vector3f(0,1,0).mulDirection(pose.last().pose()).normalize();
        double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
        for(var c:corners){
          double d=new Vector3f(c).sub(.5F,.5F,.5F).mulPosition(pose.last().pose()).dot(along);
          lo=Math.min(lo,d);hi=Math.max(hi,d);
        }
        double vanillaSize=vanillaLength*vanilla.getTransforms().getTransform(context).scale.y;
        double ratio=(hi-lo)/vanillaSize;
        double targetRatio=name.equals("rapier")?1.55:.65;
        if(Math.abs(ratio-targetRatio)>.002)throw new AssertionError("wrong length "+ratio+" expected "+targetRatio);
        System.out.printf("  length %.4f blocks vs vanilla %.4f blocks = %.1f%% (%s)%n",hi-lo,vanillaSize,ratio*100,context);
      }
      if(context==ItemDisplayContext.GROUND){
        double vanillaSize=vanillaLength*generated.getTransforms().getTransform(context).scale.y;
        double ratio=(maxY-minY)/vanillaSize;
        double target=name.equals("rapier")?1.55:.65;
        if(Math.abs(ratio-target)>.002)throw new AssertionError("ground length ratio "+ratio);
        double bottom=minY+.25*tr.scale.y; // Vanilla renderer offset, excluding nonnegative bob.
        if(Math.abs(bottom-.03)>.001)throw new AssertionError("ground clearance "+bottom);
        System.out.printf("  ground length %.4f blocks = %.1f%% vanilla; minimum floor clearance %.4f blocks%n",maxY-minY,ratio*100,bottom);
      }
      boolean left=context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
      if(context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND||context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND){
        // Same sequence as vanilla ItemInHandLayer after player arm transform.
        PoseStack arm=new PoseStack();
        arm.mulPose(Axis.XP.rotationDegrees(-90));
        arm.mulPose(Axis.YP.rotationDegrees(180));
        arm.translate((left?-1F:1F)/16F,2F/16F,-10F/16F);
        tr.apply(left,arm);
        Vector3f actual=new Vector3f(grip).mulPosition(arm.last().pose());
        Vector3f target=new Vector3f((left?1F:-1F)/16F,8F/16F,0);
        if(actual.distance(target)>1e-5F)throw new AssertionError("grip misses hand center "+actual+" expected "+target);
        // Model +X holds the knuckle bow; it must point away from the wrist.
        Vector3f outer=new Vector3f(grip).add(.25F,0,0).mulPosition(arm.last().pose());
        if(outer.y<=actual.y)throw new AssertionError("bow points into arm");
        System.out.printf("  grip center in arm pixels %.3f %.3f %.3f; error %.6f pixels%n",actual.x*16,actual.y*16,actual.z*16,actual.distance(target)*16);
      }
      if(context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND||context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND){
        PoseStack vanillaPose=new PoseStack();
        vanilla.getTransforms().getTransform(context).apply(left,vanillaPose);
        Vector3f target=new Vector3f(vanillaGrip).mulPosition(vanillaPose.last().pose());
        Vector3f actual=new Vector3f(grip).mulPosition(pose.last().pose());
        if(actual.distance(target)>.001F)throw new AssertionError("first person grip differs from vanilla grip "+actual+" expected "+target);
        System.out.printf("  first-person grip error vs vanilla %.5f pixels%n",actual.distance(target)*16);
      }
      System.out.printf("%s %s x %.3f..%.3f y %.3f..%.3f%n",name,context,minX,maxX,minY,maxY);
    }
    System.out.printf("PASS %s — %d cuboids, %d standard model faces; blade flats %.2f model units thick%n",name,model.getElements().size(),faces,bladeThickness);
  }
 }
}
