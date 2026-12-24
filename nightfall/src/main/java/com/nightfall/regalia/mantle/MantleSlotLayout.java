package com.nightfall.regalia.mantle;

/** Unobstructed slot origins (the item area, excluding the one-pixel frame). */
public final class MantleSlotLayout {
    public static final int SURVIVAL_X=77, SURVIVAL_Y=44;
    // Align vertically with chestplate (54,33); leave the offhand (35,20)
    // and first inventory row (y=54) completely untouched.
    public static final int CREATIVE_X=16, CREATIVE_Y=33;
    private MantleSlotLayout(){}
}
