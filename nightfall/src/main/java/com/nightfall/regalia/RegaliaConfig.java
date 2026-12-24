package com.nightfall.regalia;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client-only cloth motion and optional fixed debug loop from the previous release. */
public final class RegaliaConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.BooleanValue CLOTH_MOTION;
    public static final ForgeConfigSpec.DoubleValue CLOTH_STRENGTH;
    public static final ForgeConfigSpec.BooleanValue PREVIEW_COAT_ANIMATION;
    public static final ForgeConfigSpec.BooleanValue MANTLE_TUCK_ARMS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("cloth");
        CLOTH_MOTION = builder.comment("Enable motion-driven coat and ribbon joints; true by default.")
            .define("enabled", true);
        CLOTH_STRENGTH = builder.comment("Wind/flutter intensity. 0 = no motion; 1 = normal; 1.5 = stronger.")
            .defineInRange("strength", 1.0, 0.0, 1.5);
        MANTLE_TUCK_ARMS = builder.comment("Lock ordinary third-person arm rotations to the torso and hide the fully covered left arm when hands are empty; keep the visible right hand; preserve item use and attacks.")
            .define("mantleTuckArms", true);
        builder.pop();
        builder.push("debug");
        PREVIEW_COAT_ANIMATION = builder
            .comment("Play the old fixed 2.4-second test loop only when cloth.enabled is false.")
            .define("previewCoatAnimation", false);
        builder.pop();
        CLIENT_SPEC = builder.build();
    }
    private RegaliaConfig() {}
}
