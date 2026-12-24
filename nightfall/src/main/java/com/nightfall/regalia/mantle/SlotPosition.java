package com.nightfall.regalia.mantle;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import net.minecraft.world.inventory.Slot;

/** Relocate an existing vanilla creative wrapper without modifying its constructor. */
public final class SlotPosition {
    private static Field xField, yField;
    private static boolean unavailable;
    private SlotPosition() {}

    private static Field resolve(String official, String srg) throws ReflectiveOperationException {
        Field result;
        try { result=Slot.class.getDeclaredField(official); }
        catch(NoSuchFieldException ignored) { result=Slot.class.getDeclaredField(srg); }
        result.setAccessible(true);
        return result;
    }

    public static boolean move(Slot slot, int x, int y) {
        if(slot.x==x && slot.y==y) return true;
        if(unavailable) return false;
        int oldX=slot.x, oldY=slot.y;
        try {
            if(xField==null) xField=resolve("x", "f_40220_");
            if(yField==null) yField=resolve("y", "f_40221_");
            xField.setInt(slot,x);
            yField.setInt(slot,y);
            return slot.x==x && slot.y==y;
        } catch(ReflectiveOperationException | RuntimeException failure) {
            unavailable=true;
            // Restore original coordinates if the second write fails.
            try {
                if(xField!=null) xField.setInt(slot,oldX);
                if(yField!=null) yField.setInt(slot,oldY);
            }catch(ReflectiveOperationException | RuntimeException ignored){}
            LogUtils.getLogger().warn("Nightfall: creative outer armor slot could not be moved; right-click equipment remains available.",failure);
            return false;
        }
    }
}
