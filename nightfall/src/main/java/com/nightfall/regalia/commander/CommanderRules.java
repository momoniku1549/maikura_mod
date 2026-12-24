package com.nightfall.regalia.commander;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.registries.ForgeRegistries;

/** Server-only configurable promotion economy; combat balance is shared with the GUI. */
public final class CommanderRules {
    public static final int MAX_RANK=5;
    public static final int[][] DEFENSE={
        {1,3,2,1},{2,6,5,2},{3,7,5,3},{3,8,6,3},{3,8,6,3},{4,9,7,4}
    }; // helmet, chest, legs, boots
    public static final int[] TOUGHNESS={0,0,1,2,3,4};
    public static final String[] RANKS={"cadet","lieutenant","captain","major","colonel","marshal"};
    public enum Skill {
        COMMAND(30,120), DOMAIN(20,90), FORTRESS(15,120), LEGION(60,180);
        public final int seconds,cooldown;
        Skill(int seconds,int cooldown){this.seconds=seconds;this.cooldown=cooldown;}
        public String key(){return "commander.skill."+name().toLowerCase(Locale.ROOT);}
        public static Skill from(int id){return values()[Math.max(0,Math.min(3,id))];}
    }
    public static final ForgeConfigSpec SPEC;
    private static final List<ForgeConfigSpec.IntValue> KILLS=new ArrayList<>(), BOSSES=new ArrayList<>(), KINDS=new ArrayList<>();
    private static final List<ForgeConfigSpec.ConfigValue<List<? extends String>>> MATERIALS=new ArrayList<>();
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXTRA_BOSSES;
    private static final ForgeConfigSpec.BooleanValue CLAMP_KINDS;
    @SuppressWarnings("unchecked")
    private static final TagKey<EntityType<?>>[] BOSS_TAGS=new TagKey[]{
        TagKey.create(Registries.ENTITY_TYPE,new ResourceLocation("nightfall","commander_bosses")),
        TagKey.create(Registries.ENTITY_TYPE,new ResourceLocation("forge","bosses")),
        TagKey.create(Registries.ENTITY_TYPE,new ResourceLocation("c","bosses"))
    };
    public static final List<String> DEFAULT_BOSSES=List.of(
        "minecraft:wither","minecraft:ender_dragon",
        "cataclysm:ignis","cataclysm:the_leviathan","cataclysm:ender_guardian","cataclysm:netherite_monstrosity",
        "cataclysm:ancient_remnant","cataclysm:the_harbinger","cataclysm:maledictus",
        "twilightforest:naga","twilightforest:lich","twilightforest:hydra","twilightforest:ur_ghast",
        "twilightforest:knight_phantom","twilightforest:snow_queen","twilightforest:alpha_yeti","twilightforest:minoshroom",
        "mowziesmobs:ferrous_wroughtnaut","mowziesmobs:frostmaw","mowziesmobs:umvuthi",
        "iceandfire:fire_dragon","iceandfire:ice_dragon","iceandfire:lightning_dragon","iceandfire:hydra",
        "aether:slider","aether:valkyrie_queen","aether:sun_spirit","alexscaves:luxtructosaurus");
    static {
        var b=new ForgeConfigSpec.Builder();
        b.push("bosses");
        EXTRA_BOSSES=b.comment("Additional exact entity registry IDs. Uninstalled IDs are ignored. Also accepts entity-type tags nightfall:commander_bosses, forge:bosses and c:bosses.")
            .defineListAllowEmpty("ids",DEFAULT_BOSSES,v->v instanceof String s&&ResourceLocation.tryParse(s)!=null);
        CLAMP_KINDS=b.comment("Limit the required number of unique bosses to installed/registered boss types, allowing vanilla-only progression.").define("clampRequiredKinds",true);
        b.pop();
        int[] kill={100,500,1000,2000,3000},boss={0,1,3,5,10},kinds={0,1,2,3,5};
        List<List<String>> materials=List.of(
            List.of("minecraft:iron_ingot=16","minecraft:gold_ingot=8","minecraft:lapis_lazuli=16"),
            List.of("minecraft:diamond=8","minecraft:ender_pearl=16","minecraft:blaze_rod=8"),
            List.of("minecraft:netherite_ingot=2","minecraft:echo_shard=8","minecraft:diamond=16"),
            List.of("minecraft:netherite_ingot=4","minecraft:nether_star=2","minecraft:dragon_breath=16"),
            List.of("minecraft:netherite_ingot=8","minecraft:nether_star=4","minecraft:end_crystal=4","minecraft:enchanted_golden_apple=2"));
        for(int i=0;i<5;i++){
            b.push("rank"+(i+1));
            KILLS.add(b.defineInRange("hostileKills",kill[i],0,10000000));
            BOSSES.add(b.defineInRange("bossKills",boss[i],0,1000000));
            KINDS.add(b.defineInRange("uniqueBossTypes",kinds[i],0,10000));
            MATERIALS.add(b.comment("item_registry_id=count. Duplicate IDs are combined. Unknown item IDs block promotion rather than silently bypassing payment.")
                .defineListAllowEmpty("materials",materials.get(i),CommanderRules::validMaterial));
            b.pop();
        }
        SPEC=b.build();
    }
    public record Material(String id,int count){}
    public record Requirement(int kills,int bosses,int kinds,List<Material> materials){}
    static boolean validMaterial(Object v){
        if(!(v instanceof String s))return false;
        int eq=s.lastIndexOf('=');
        if(eq<1||ResourceLocation.tryParse(s.substring(0,eq))==null)return false;
        try{int n=Integer.parseInt(s.substring(eq+1));return n>0&&n<=4096;}catch(NumberFormatException ex){return false;}
    }
    public static int rank(int i){return Math.max(0,Math.min(MAX_RANK,i));}
    public static int attackSpeed(int rank){return 5+5*rank(rank);}
    public static int reduction(int rank){return 5+4*rank(rank);}
    public static int speed(int rank){return 5+6*rank(rank);}
    public static int fall(int rank){return 20+16*rank(rank);}
    public static int health(int rank){return rank(rank)*4;}
    public static double knockback(int rank,int pieces){return rank(rank)*.2*(pieces==4?1:pieces>=2?.5:0);}
    public static double setAttack(int rank,int pieces){return rank(rank)*.06*(pieces==4?1:pieces>=2?.5:0);}
    public static Set<String> installedBossIds(){
        var set=new LinkedHashSet<String>();
        for(EntityType<?> type:ForgeRegistries.ENTITY_TYPES.getValues()){
            if(isBoss(type)){var id=ForgeRegistries.ENTITY_TYPES.getKey(type);if(id!=null)set.add(id.toString());}
        }
        return set;
    }
    public static boolean isBoss(EntityType<?> type){
        if(type==EntityType.WITHER||type==EntityType.ENDER_DRAGON)return true;
        for(var tag:BOSS_TAGS)if(type.is(tag))return true;
        var id=ForgeRegistries.ENTITY_TYPES.getKey(type);
        return id!=null&&EXTRA_BOSSES.get().contains(id.toString());
    }
    public static boolean hostile(LivingEntity e){return !(e instanceof CommanderSpirit)&& (e instanceof Enemy||isBoss(e.getType()));}
    public static Requirement requirement(int next){
        if(next<=0||next>MAX_RANK)return new Requirement(0,0,0,List.of());
        int idx=next-1,kinds=KINDS.get(idx).get();
        if(kinds>0&&CLAMP_KINDS.get())kinds=Math.min(kinds,installedBossIds().size());
        var counts=new LinkedHashMap<String,Integer>();
        for(String s:MATERIALS.get(idx).get()){
            int eq=s.lastIndexOf('=');
            counts.merge(s.substring(0,eq),Integer.parseInt(s.substring(eq+1)),(a,b)->Math.min(100000,a+b));
        }
        var mats=counts.entrySet().stream().map(e->new Material(e.getKey(),e.getValue())).toList();
        return new Requirement(KILLS.get(idx).get(),BOSSES.get(idx).get(),kinds,mats);
    }
    public static Item item(String id){
        var key=ResourceLocation.tryParse(id);
        return key!=null&&ForgeRegistries.ITEMS.containsKey(key)?ForgeRegistries.ITEMS.getValue(key):null;
    }
    private CommanderRules(){}
}
