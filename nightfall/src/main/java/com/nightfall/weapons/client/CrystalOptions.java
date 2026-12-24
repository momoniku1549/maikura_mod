package com.nightfall.weapons.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** Pure config declarations, safe to load on a dedicated server. */
public final class CrystalOptions {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue QUALITY;
    public static final ForgeConfigSpec.BooleanValue SHAKE;
    static {
        var b=new ForgeConfigSpec.Builder();
        b.comment("0 disabled, 1 light, 2 standard, 3 dense. Visual only.").push("crystalEffects");
        QUALITY=b.defineInRange("quality",2,0,3);
        SHAKE=b.comment("Subtle camera shake for your own finishers; disable if uncomfortable.").define("cameraShake",true);
        b.pop();SPEC=b.build();
    }
    private CrystalOptions(){}
}
