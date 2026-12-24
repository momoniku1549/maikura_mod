import com.nightfall.regalia.client.*;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.file.*;
import java.util.*;
/** Exact shape morphs, one connected mesh, continuous side/back deformation and finite normals. */
public final class ContinuousMantleMeshTest{
 static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static ContinuousMantleMotion.Input in(double t,double leg,double speed,boolean sprint,boolean enabled){
  return new ContinuousMantleMotion.Input(t,speed,0,0,-leg,leg,sprint,false,true,false,false,false,0,1,enabled);
 }
 static int find(int[]p,int a){while(p[a]!=a){p[a]=p[p[a]];a=p[a];}return a;}
 public static void main(String[]args)throws Exception{
  var p=Path.of(args[0]);ContinuousMantleMesh mesh;
  try(Reader r=Files.newBufferedReader(p)){mesh=ContinuousMantleMesh.load(r);}
  var root=JsonParser.parseString(Files.readString(p)).getAsJsonObject();var poses=root.getAsJsonObject("poses");
  String[] names={"Rest","Walk","Sprint","WalkOpposite","SprintOpposite"};
  check(mesh.vertexCount()==1243&&mesh.quadCount()==1166,"new low-poly mesh counts");
  for(int s=0;s<5;s++){
   mesh.update(new ContinuousMantleMotion.Frame(s,s,0,0,0,0,0));
   var vs=poses.getAsJsonArray(names[s]);
   for(int v=0;v<mesh.vertexCount();v++)for(int a=0;a<3;a++){
    double expect=vs.get(v).getAsJsonArray().get(a).getAsDouble()/16*(a==0?-1:1);
    check(Math.abs(mesh.position(v,a)-expect)<1e-6,"exact morph");
   }
  }
  Map<Long,Integer> edges=new HashMap<>();
  int[] parent=new int[mesh.vertexCount()];for(int i=0;i<parent.length;i++)parent[i]=i;
  for(int q=0;q<mesh.emittedVertexCount();q+=4)for(int k=0;k<4;k++){
   int a=mesh.index(q+k),b=mesh.index(q+(k+1)%4);
   check(a!=b,"no degenerate edge");
   edges.merge(((long)Math.min(a,b)<<32)|Math.max(a,b),1,Integer::sum);
   parent[find(parent,a)]=find(parent,b);
  }
  check(edges.values().stream().allMatch(n->n==1||n==2),"manifold");
  for(int i=1;i<parent.length;i++)check(find(parent,i)==find(parent,0),"one continuous cloth");
  int rows=root.getAsJsonArray("rows").size(),cols=root.get("columns").getAsInt();
  var joins=root.getAsJsonArray("side_join_columns");
  // Every vertical edge between front edges is internal, including the two former side slits.
  for(int r=0;r<rows-1;r++)for(int c=1;c<cols-1;c++){
   int a=r*cols+c,b=a+cols;
   check(edges.getOrDefault(((long)a<<32)|b,0)==2,"unbroken circumference");
  }
  // One connected boundary loop (neck/front/hem), no cut or hole inside the cloth.
  Map<Integer,Set<Integer>> perimeter=new HashMap<>();
  for(var e:edges.entrySet())if(e.getValue()==1){
   int a=(int)(e.getKey()>>>32),b=(int)(long)e.getKey();
   perimeter.computeIfAbsent(a,k->new HashSet<>()).add(b);
   perimeter.computeIfAbsent(b,k->new HashSet<>()).add(a);
  }
  check(perimeter.values().stream().allMatch(s->s.size()==2),"one closed perimeter with no branches");
  Set<Integer> seen=new HashSet<>();ArrayDeque<Integer> queue=new ArrayDeque<>();
  int start=perimeter.keySet().iterator().next();seen.add(start);queue.add(start);
  while(!queue.isEmpty())for(int v:perimeter.get(queue.remove()))if(seen.add(v))queue.add(v);
  check(seen.size()==perimeter.size(),"only one perimeter loop");
  for(int r=0;r<rows;r++){
   check(mesh.rearWeight(r*cols)==0&&mesh.rearWeight(r*cols+cols-1)==0,"front opening preserved");
  }
  for(int j=0;j<joins.size();j++){
   int side=(rows-1)*cols+joins.get(j).getAsInt();
   check(mesh.rearWeight(side)>.5&&mesh.rearWeight(side)<1,"weighted side/back join");
  }
  var motion=new ContinuousMantleMotion();
  float[] base=new float[mesh.vertexCount()*3];
  mesh.update(ContinuousMantleMotion.Frame.REST);
  int rear=0;
  for(int v=0;v<mesh.vertexCount();v++){
   if(mesh.rearWeight(v)>0)rear++;
   for(int a=0;a<3;a++)base[v*3+a]=mesh.position(v,a);
  }
  check(rear==780,"rear vertices");
  mesh.update(new ContinuousMantleMotion.Frame(0,0,0,42,2,1,1));
  double rearZ=0,rearY=0;
  for(int v=0;v<mesh.vertexCount();v++){
   if(mesh.rearWeight(v)==0)for(int a=0;a<3;a++)check(mesh.position(v,a)==base[v*3+a],"front and shoulders fixed");
   else{rearZ=Math.max(rearZ,(mesh.position(v,2)-base[v*3+2])*16);
        rearY=Math.max(rearY,(mesh.position(v,1)-base[v*3+1])*16);}
  }
  check(rearZ>10&&rearY>3,"rear cloth visibly moves");
  for(int j=0;j<joins.size();j++){
   int v=(rows-1)*cols+joins.get(j).getAsInt();
   check((mesh.position(v,2)-base[v*3+2])*16>8,"both side/back joins follow the cape");
  }
  for(int k=0;k<500;k++){
   var f=motion.update(in(k*.15,50*Math.sin(k*.043),.38,true,true));mesh.update(f);
   for(int v=0;v<mesh.vertexCount();v++){double n=0;for(int a=0;a<3;a++){
    check(Float.isFinite(mesh.position(v,a)),"finite vertex");n+=mesh.normal(v,a)*mesh.normal(v,a);
   }check(Math.abs(n-1)<1e-3,"unit normals");}
  }
  check(motion.update(in(80,30,.3,false,false)).equals(ContinuousMantleMotion.Frame.REST),"disabled rest");
  System.out.printf(Locale.ROOT,"PASS: %d vertices, %d connected quads, %d weighted vertices; one boundary loop, no side slits; fixed front opening and shoulders; rear hem %.2f px back / %.2f px up; 500 valid frames.%n",mesh.vertexCount(),mesh.quadCount(),rear,rearZ,rearY);
 }
}
