import com.nightfall.regalia.client.MantleArmControl;
import net.minecraft.client.model.geom.ModelPart;
import java.util.*;
/** Uses actual Forge/Minecraft ModelPart objects, with no running client or window. */
public final class ArmLockTest {
    public static void main(String[]args)throws Exception{
        var arm=new ModelPart(List.of(),Map.of());
        var body=new ModelPart(List.of(),Map.of());
        var method=MantleArmControl.class.getDeclaredMethod("tuck",ModelPart.class,ModelPart.class);
        method.setAccessible(true);
        arm.x=5;arm.y=2;arm.z=-.3f;
        for(int i=0;i<200;i++){
            arm.xRot=(float)Math.sin(i*.17)*1.2f;arm.yRot=.3f;arm.zRot=-.2f;
            body.xRot=i<100?0:.5f;body.yRot=.02f;body.zRot=0;
            method.invoke(null,arm,body);
            if(arm.xRot!=body.xRot||arm.yRot!=body.yRot||arm.zRot!=body.zRot)
                throw new AssertionError("Arm rotation is not fixed to body");
            if(arm.x!=5||arm.y!=2||arm.z!=-.3f)
                throw new AssertionError("Shoulder pivot moved");
        }
        System.out.println("PASS: 200 stock ModelPart poses, all 3 arm rotations fixed to body; shoulder pivot preserved.");
    }
}
