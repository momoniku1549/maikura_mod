import com.nightfall.regalia.client.*;
import com.nightfall.weapons.client.CatalystMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
/** Real player model and original catalyst geometry, independent of an OpenGL window. */
public final class MantleStowRenderTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[]args)throws Exception{
        var hide=MantleArmControl.class.getDeclaredMethod("hideOffhand",PlayerModel.class,HumanoidArm.class);
        hide.setAccessible(true);
        for(boolean slim:new boolean[]{false,true}){
            var p=new PlayerModel<LivingEntity>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE,slim),64,64).bakeRoot(),slim);
            for(var main:HumanoidArm.values()){
                for(var arm:HumanoidArm.values()){
                    check(MantleArmControl.shouldStow(true,main,arm)==(main!=arm),"offhand only");
                    check(!MantleArmControl.shouldStow(false,main,arm),"hidden/no mantle");
                }
                p.setAllVisible(true);
                hide.invoke(null,p,main.getOpposite());
                check(p.leftArm.visible==(main==HumanoidArm.LEFT),"left arm");
                check(p.rightArm.visible==(main==HumanoidArm.RIGHT),"right arm");
                check(p.leftSleeve.visible==p.leftArm.visible&&p.rightSleeve.visible==p.rightArm.visible,"sleeves match");
            }
        }
        var mesh=CatalystMesh.get();
        var f=CatalystMesh.class.getDeclaredField("streams");f.setAccessible(true);
        var streams=(float[][])f.get(mesh);
        var pose=new PoseStack();CatalystWaistPose.anchor(pose);
        float minY=99,maxY=-99,minX=99,maxX=-99,minZ=99,maxZ=-99;
        for(var stream:streams)for(int i=0;i<stream.length;i+=8){
            var v=pose.last().pose().transformPosition(new Vector3f(stream[i],stream[i+1],stream[i+2])).mul(16);
            minY=Math.min(minY,v.y);maxY=Math.max(maxY,v.y);minX=Math.min(minX,v.x);maxX=Math.max(maxX,v.x);
            minZ=Math.min(minZ,v.z);maxZ=Math.max(maxZ,v.z);
        }
        check(minY>=11.0f&&minY<=12.1f,"clasp at belt: "+minY);
        check(maxY<17f && maxY-minY>4f && maxY-minY<5.5f,"compact lamp");
        check(minX>-5.0f&&maxX<-1f,"diagonal front opening");
        check(maxZ<-3.45f&&minZ>-5.1f,"outside torso");
        var body=new net.minecraft.client.model.geom.ModelPart(java.util.List.of(),java.util.Map.of());
        body.xRot=.5f;body.y=3.2f;
        var moved=new PoseStack();body.translateAndRotate(moved);
        var expected=moved.last().pose().transformPosition(new Vector3f(CatalystWaistPose.X/16,CatalystWaistPose.Y/16,CatalystWaistPose.Z/16));
        CatalystWaistPose.anchor(moved);
        check(moved.last().pose().transformPosition(new Vector3f()).distance(expected)<1e-6f,"body-relative crouch mount");
        System.out.printf("PASS: both handedness and skin types; belt lamp x=%.2f..%.2f y=%.2f..%.2f z=%.2f..%.2f px, follows torso.%n",minX,maxX,minY,maxY,minZ,maxZ);
    }
}
