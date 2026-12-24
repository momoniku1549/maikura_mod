import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;
import com.google.gson.JsonParser;
import software.bernie.geckolib.util.JsonUtil;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.cache.object.GeoBone;
public class GeoSmokeTest {
    static String read(ZipFile z,String p) throws Exception {
        try(var in=z.getInputStream(z.getEntry(p))) { return new String(in.readAllBytes(),StandardCharsets.UTF_8); }
    }
    static int cubes(GeoBone b) {
        return b.getCubes().size()+b.getChildBones().stream().mapToInt(GeoSmokeTest::cubes).sum();
    }
    public static void main(String[] args) throws Exception {
        try(var jar=new ZipFile(args[0])) {
            String base="assets/nightfall/";
            var raw=JsonUtil.GEO_GSON.fromJson(read(jar,base+"geo/nightfall_regalia.geo.json"),Model.class);
            var baked=BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
            int count=baked.topLevelBones().stream().mapToInt(GeoSmokeTest::cubes).sum();
            if(count!=118)throw new AssertionError("Wrong baked cube count "+count);
            for(var name:new String[]{"armorHead","armorBody","armorRightArm","armorLeftArm","armorRightLeg","armorLeftLeg","armorRightBoot","armorLeftBoot","coatBackRightUpper","bowTailLeftLower"})
                if(baked.getBone(name).isEmpty())throw new AssertionError("Missing bone "+name);
            for (String side : new String[]{"Right","Left"}) {
                if(baked.getBone("sleeveFit"+side).isEmpty())throw new AssertionError("Fit bone missing");
                for (String panel : new String[]{"Back","Side","Front"})
                    for (String suffix : new String[]{"Upper","Middle","Lower","Tip"})
                        if(baked.getBone("coat"+panel+side+suffix).isEmpty())throw new AssertionError("Missing panel "+panel+side+suffix);
                for (String suffix : new String[]{"Upper","Middle","Lower"})
                    if(baked.getBone("bowTail"+side+suffix).isEmpty())throw new AssertionError("Missing bow tail");
            }
            var a=JsonParser.parseString(read(jar,base+"animations/nightfall_regalia.animation.json")).getAsJsonObject().getAsJsonObject("animations");
            var anim=JsonUtil.GEO_GSON.fromJson(a,BakedAnimations.class);
            var clip=anim.getAnimation("animation.nightfall_regalia.coat_sway_test");
            if(clip==null)throw new AssertionError("Animation missing");
            System.out.println("Actual GeckoLib 4.4.9 geometry/animation decoding passed: "+count+" baked cubes; test animation resolved.");
        }
    }
}
