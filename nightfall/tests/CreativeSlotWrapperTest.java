import com.nightfall.regalia.mantle.SlotPosition;
import static com.nightfall.regalia.mantle.MantleSlotLayout.*;
import net.minecraft.world.inventory.Slot;
import java.lang.reflect.Field;

/** Real Minecraft creative SlotWrapper in both official and SRG jars, without a window. */
public final class CreativeSlotWrapperTest {
    private static Field field(String official,String srg)throws Exception{
        try{return Slot.class.getField(official);}
        catch(NoSuchFieldException ignored){return Slot.class.getField(srg);}
    }
    public static void main(String[]args)throws Exception{
        Slot original=new Slot(null,0,77,44);
        var ctor=Class.forName("net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen$SlotWrapper")
            .getDeclaredConstructor(Slot.class,int.class,int.class,int.class);
        ctor.setAccessible(true);
        Slot wrapper=(Slot)ctor.newInstance(original,46,27,112);
        Field x=field("x","f_40220_"),y=field("y","f_40221_");
        if(!SlotPosition.move(wrapper,CREATIVE_X,CREATIVE_Y)||x.getInt(wrapper)!=CREATIVE_X||y.getInt(wrapper)!=CREATIVE_Y)
            throw new AssertionError("Creative wrapper coordinates failed");
        if(x.getInt(original)!=77||y.getInt(original)!=44)
            throw new AssertionError("Original survival slot was modified");
        if(!SlotPosition.move(wrapper,CREATIVE_X,CREATIVE_Y))throw new AssertionError("Repeat position failed");
        // Check frame rectangles against actual vanilla creative coordinates.
        for(int[] p:new int[][]{{35,20},{54,6},{54,33},{108,6},{108,33},{9,54},{27,54}}){
            if(Math.abs(CREATIVE_X-p[0])<18&&Math.abs(CREATIVE_Y-p[1])<18)
                throw new AssertionError("Creative slot frame overlaps another slot");
        }
        System.out.println("PASS: actual Minecraft creative SlotWrapper moved without changing its survival target ("+x.getName()+", "+y.getName()+").");
    }
}
