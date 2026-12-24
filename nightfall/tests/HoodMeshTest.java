import com.nightfall.regalia.client.HoodMesh;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;
/** Production-loader test: one connected, open-faced quad shell, finite positions/normals. */
public class HoodMeshTest {
 public static void main(String[] args)throws Exception{
  HoodMesh h;
  try(Reader r=Files.newBufferedReader(Path.of(args[0]))){h=HoodMesh.load(r);}
  if(h.vertexCount()!=93||h.emittedVertexCount()!=312)throw new AssertionError("Hood size");
  Map<Integer,Set<Integer>> adj=new HashMap<>();
  Map<Long,Integer> edges=new HashMap<>();
  for(int i=0;i<h.emittedVertexCount();i+=4){
   for(int j=0;j<4;j++){
    int a=h.index(i+j),b=h.index(i+(j+1)%4);
    if(a==b)throw new AssertionError("Degenerate edge");
    adj.computeIfAbsent(a,k->new HashSet<>()).add(b);
    adj.computeIfAbsent(b,k->new HashSet<>()).add(a);
    edges.merge(((long)Math.min(a,b)<<32)|Math.max(a,b),1,Integer::sum);
   }
  }
  Set<Integer> seen=new HashSet<>();ArrayDeque<Integer> q=new ArrayDeque<>();
  q.add(0);seen.add(0);
  while(!q.isEmpty())for(int b:adj.get(q.remove()))if(seen.add(b))q.add(b);
  if(seen.size()!=h.vertexCount()||edges.values().stream().anyMatch(n->n>2))
    throw new AssertionError("Hood not a connected manifold");
  int anchored=0,blend=0;
  for(int i=0;i<h.vertexCount();i++){
   if(h.headWeight(i)==0)anchored++;
   if(h.headWeight(i)>0&&h.headWeight(i)<1)blend++;
  }
  if(anchored!=9||blend!=9)throw new AssertionError("Missing seam skinning");
  // The middle vertices interpolate head movement; lower rim is exactly fixed
  // under yaw, pitch, and body-to-head offset (e.g. crouching). Test actual loader.
  for(int frame=0;frame<180;frame++){
   float yaw=(float)Math.toRadians(75*Math.sin(frame*.14));
   float pitch=(float)Math.toRadians(45*Math.cos(frame*.1));
   Matrix4f relative=new Matrix4f().translation(0,1.5f,0)
       .rotateY(yaw).rotateX(pitch).translate(0,-1.5f,0)
       .translate(0,(float)(.03*Math.sin(frame*.1)),0);
   h.update(relative);
   for(int i=0;i<h.vertexCount();i++){
    float w=h.headWeight(i);
    Vector3f rest=new Vector3f(h.restPosition(i,0),h.restPosition(i,1),h.restPosition(i,2));
    Vector3f expected=new Vector3f(rest).lerp(relative.transformPosition(new Vector3f(rest)),w);
    if(Math.abs(h.position(i,0)-expected.x)>1e-6||Math.abs(h.position(i,1)-expected.y)>1e-6||Math.abs(h.position(i,2)-expected.z)>1e-6)
     throw new AssertionError("Incorrect moving hood / fixed seam");
    if(w==0)for(int a=0;a<3;a++)if(h.position(i,a)!=h.restPosition(i,a))throw new AssertionError("Anchored seam detached");
    float n=0;
    for(int a=0;a<3;a++){if(!Float.isFinite(h.position(i,a)))throw new AssertionError("Nonfinite position");n+=h.normal(i,a)*h.normal(i,a);}
    if(Math.abs(n-1)>1e-3)throw new AssertionError("Bad animated normal");
   }
  }
  h.update(new Matrix4f());
  // Rear seam lower edge must tuck beneath the stationary upper mantle crest.
  for(int i=0;i<h.vertexCount();i++)if(h.headWeight(i)==0&&h.restPosition(i,2)>.175f){
    float y=h.restPosition(i,1)*16;
    if(y<22.7f||y>23.2f)throw new AssertionError("Rear collar not overlapped onto fixed mantle neckline");
  }
  for(int i=0;i<h.vertexCount();i++){
   float n=0;for(int a=0;a<3;a++){
    if(!Float.isFinite(h.position(i,a)))throw new AssertionError("Bad position");
    n+=h.normal(i,a)*h.normal(i,a);
   }
   if(Math.abs(n-1)>1e-3)throw new AssertionError("Bad normal");
  }
  System.out.println("PASS: hood 93 vertices, 78 quads; connected collar, 9 body anchors and 9 blended vertices; 180 animated neck poses, valid normals.");
 }
}
