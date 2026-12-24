import com.nightfall.weapons.client.BloodMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;

public class BloodGripTest {
    static Matrix4f grip(ItemDisplayContext context, float f) {
        PoseStack stack = new PoseStack();
        stack.translate(-.5, -.5, -.5);
        BloodMesh.position(stack, context, f, 4*f*(1-f));
        return stack.last().pose();
    }
    public static void main(String[] args) throws Exception {
        int count = 0;
        for (var context : new ItemDisplayContext[]{
            ItemDisplayContext.FIRST_PERSON_LEFT_HAND, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
            ItemDisplayContext.THIRD_PERSON_LEFT_HAND, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND}) {
            Matrix4f start = grip(context, 0);
            if(context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND){
                int side=context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND?-1:1;
                var camera=new Matrix4f().translation(.56f*side,-.52f,-.72f).mul(start);
                for(float h:new float[]{.24f,1.65405f,2.9305f}){
                    var projected=camera.transformPosition(new org.joml.Vector3f(0,h,0));
                    if(Math.abs(projected.x/-projected.z-side*.60f/.74f)>.00001f)
                        throw new AssertionError("Blade axis not vertical at "+h);
                }
            }
            for (int i=0; i<=64; ++i) {
                if (!start.equals(grip(context, i/64f), 1e-6f))
                    throw new AssertionError("Grip changed at "+context+" "+i);
                count++;
            }
        }
        var extension = Class.forName("com.nightfall.weapons.BloodBlade$1",false,BloodGripTest.class.getClassLoader());
        for(var method:extension.getDeclaredMethods())
            if(method.getName().equals("applyForgeHandTransform"))throw new AssertionError("Custom swing hook");
        System.out.println("PASS "+count+" vertical idle axis, identical grips across form changes for both hands and views, no custom swing hook.");
    }
}
