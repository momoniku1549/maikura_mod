package com.nightfall.regalia.mantle;
import net.minecraft.world.SimpleContainer;
/** Independent one-item player equipment inventory, attached by PlayerMantleMixin. */
public interface MantleAccess {
    SimpleContainer nightfall$mantleInventory();
    boolean nightfall$hidden();
    void nightfall$hidden(boolean hidden);
}
