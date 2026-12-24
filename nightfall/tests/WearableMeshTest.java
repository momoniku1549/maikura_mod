import com.nightfall.regalia.client.WearableMesh;
import java.io.*;
import java.util.*;
import java.util.zip.ZipFile;
public final class WearableMeshTest{
    static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
    public static void main(String[] args)throws Exception{
        try(var jar=new ZipFile(args[0])){
            for(String name:List.of("commander")){
                var entry=jar.getEntry("assets/nightfall/mesh/"+name+".nfw");
                check(entry!=null,"mesh in jar");
                var mesh=WearableMesh.load(jar.getInputStream(entry));
                int quads=0;Set<Integer> slots=new HashSet<>();Set<Integer> limbs=new HashSet<>();Set<String> names=new HashSet<>();
                for(var g:mesh.groups()){
                    check(names.add(g.name()),"unique groups");
                    check(!g.name().startsWith("Mannequin_"),"no mannequin geometry");
                    slots.add(g.slot());limbs.add(g.limb());quads+=g.vertices().length/20;
                }
                if(name.equals("commander")){
                    check(slots.equals(Set.of(0,1,2,3))&&limbs.equals(Set.of(0,1,2,3,4,5)),"all four armor slots and bones");
                    check(mesh.groups().size()==73&&quads==2438,"revised commander mesh");
                    var capes=mesh.groups().stream().filter(g->(g.flags()&WearableMesh.CAPE)!=0).toList();
                    var cloth=capes.stream().filter(g->(g.flags()&WearableMesh.MANTLE_CLOTH)!=0).toList();
                    check(capes.size()==7&&cloth.size()==2,"new draped mantle and fixed clasps");
                    check(cloth.stream().mapToInt(g->g.vertices().length/20).sum()==728,"subdivided connected cloth");
                    check(capes.stream().allMatch(g->g.name().startsWith("DrapedMantle_")&&g.slot()==1&&g.limb()==0),"body mounted mantle");
                    check(mesh.groups().stream().noneMatch(g->g.name().equals("Cape_Back_Panel")),"old flat cape removed");
                }
                System.out.println("PASS: "+name+" groups="+mesh.groups().size()+" quads="+quads+" slots="+slots);
            }
        }
    }
}
