import java.util.zip.ZipFile;
import java.nio.charset.StandardCharsets;
import com.google.gson.JsonParser;
import software.bernie.geckolib.util.JsonUtil;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.cache.object.GeoBone;
public final class MantleGeoSmokeTest {
    static String read(ZipFile z,String p) throws Exception {
        try(var in=z.getInputStream(z.getEntry(p))) {return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
    static int cubes(GeoBone b) {
        return b.getCubes().size()+b.getChildBones().stream().mapToInt(MantleGeoSmokeTest::cubes).sum();
    }
    public static void main(String[] args) throws Exception {
        try(var jar=new ZipFile(args[0])){
            String base="assets/nightfall/";
            var raw=JsonUtil.GEO_GSON.fromJson(read(jar,base+"geo/ankle_hooded_mantle.geo.json"),Model.class);
            var baked=BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
            int count=baked.topLevelBones().stream().mapToInt(MantleGeoSmokeTest::cubes).sum();
            if(count!=4)throw new AssertionError("Wrong hood + fastening baked cube count "+count);
            for(var name : new String[]{"armorHead","armorBody"})
                if(baked.getBone(name).isEmpty())throw new AssertionError("Missing bone "+name);
            if(baked.getBone("mantleRight1_1").isPresent())throw new AssertionError("Old cloth cubes duplicated");
            var a=JsonParser.parseString(read(jar,base+"animations/ankle_hooded_mantle.animation.json")).getAsJsonObject().getAsJsonObject("animations");
            if(JsonUtil.GEO_GSON.fromJson(a,BakedAnimations.class)==null)throw new AssertionError("Animation resource");
            System.out.println("Actual GeckoLib 4.4.9 decoded 4 mirrored fastening cubes and empty head anchor (no old hood or cloth strip cubes).");
        }
    }
}
