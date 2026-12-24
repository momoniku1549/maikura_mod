import com.nightfall.weapons.client.CatalystMesh;
import com.nightfall.weapons.client.CatalystPose;
import com.nightfall.weapons.client.CatalystHandPose;
import org.joml.Vector3f;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import java.nio.file.*;
import java.util.*;

public final class CatalystMeshSmokeTest {
    static class Counter implements VertexConsumer {
        float projectedBottom=Float.POSITIVE_INFINITY;
        int count; float minX=Float.POSITIVE_INFINITY,minY=minX,minZ=minX;
        float maxX=-minX,maxY=maxX,maxZ=maxX;
        double sumX,sumY,sumZ, weighted;
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz) {
            if(!Float.isFinite(x+y+z+u+v+nx+ny+nz)||u<0||u>1||v<0||v>1) throw new AssertionError("invalid vertex");
            if(Math.abs(nx*nx+ny*ny+nz*nz-1)>0.01) throw new AssertionError("invalid normal");
            if(z<-.01F)projectedBottom=Math.min(projectedBottom,y/-z);
            count++; sumX+=x;sumY+=y;sumZ+=z;weighted+=x*(count%13+1)+y*(count%7+1)+z*(count%3+1);
            minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);minZ=Math.min(minZ,z);maxZ=Math.max(maxZ,z);
        }
        @Override public VertexConsumer vertex(double x,double y,double z){throw new AssertionError();}
        @Override public VertexConsumer color(int r,int g,int b,int a){throw new AssertionError();}
        @Override public VertexConsumer uv(float u,float v){throw new AssertionError();}
        @Override public VertexConsumer overlayCoords(int u,int v){throw new AssertionError();}
        @Override public VertexConsumer uv2(int u,int v){throw new AssertionError();}
        @Override public VertexConsumer normal(float x,float y,float z){throw new AssertionError();}
        @Override public void endVertex(){throw new AssertionError();}
        @Override public void defaultColor(int r,int g,int b,int a){}
        @Override public void unsetDefaultColor(){}
    }
    static Counter render(CatalystMesh mesh,PoseStack pose,float phase) {
        Counter out=new Counter();pose.pushPose();CatalystPose.root(pose,phase);
        mesh.emit(CatalystMesh.HOUSING,pose.last(),out,0,0);
        mesh.emit(CatalystMesh.SEAL,pose.last(),out,15728880,0);
        mesh.emit(CatalystMesh.CORE,pose.last(),out,15728880,0);
        for(int i=0;i<CatalystMesh.SHARD_COUNT;i++){pose.pushPose();CatalystPose.shard(pose,i,phase);mesh.emit(CatalystMesh.SHARD_START+i,pose.last(),out,15728880,0);pose.popPose();}
        mesh.emit(CatalystMesh.RUNES,pose.last(),out,15728880,0);pose.popPose();
        return out;
    }
    public static void main(String[] args)throws Exception{
        var mesh=CatalystMesh.get();
        int[] expected={112,3800,96,40,40,40,40,40,40,48};
        for(int i=0;i<expected.length;i++)if(mesh.vertices(i)!=expected[i])throw new AssertionError("mesh vertex counts");
        var model=BlockModel.fromString(Files.readString(Path.of(args[0],"nightfall_weapons_test/models/item/catalyst.json")));
        for(var c:List.of(ItemDisplayContext.GUI,ItemDisplayContext.GROUND,ItemDisplayContext.FIXED,ItemDisplayContext.FIRST_PERSON_LEFT_HAND,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,ItemDisplayContext.THIRD_PERSON_LEFT_HAND,ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)){
            var t=model.getTransforms().getTransform(c);
            PoseStack p=new PoseStack();
            boolean left=c==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||c==ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            if(c==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||c==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND){
                p.mulPose(Axis.XP.rotationDegrees(-90));p.mulPose(Axis.YP.rotationDegrees(180));
                p.translate((left?-1F:1F)/16,2F/16,-10F/16);
            }
            t.apply(left,p);p.translate(-.5,-.5,-.5);
            var r=render(mesh,p,0);
            if(r.count!=4296)throw new AssertionError("wrong vertex count "+r.count);
            if(c==ItemDisplayContext.GUI||c==ItemDisplayContext.FIXED){
                if(Math.max(Math.max(Math.abs(r.minX),Math.abs(r.maxX)),Math.max(Math.abs(r.minY),Math.abs(r.maxY)))>.50)
                    throw new AssertionError("clipped "+c);
            }
            if(c==ItemDisplayContext.GROUND){
                double floor=r.minY+.25*t.scale.y;
                if(floor<.015||floor>.065)throw new AssertionError("ground clearance "+floor);
            }
            System.out.printf("%s: %d vertices, x %.3f..%.3f y %.3f..%.3f z %.3f..%.3f%n",c,r.count,r.minX,r.maxX,r.minY,r.maxY,r.minZ,r.maxZ);
        }
        // Project arm corners and all animated mesh vertices from the same
        // view-space anchor to prove the wrist remains visibly below the gem.
        for(boolean left:new boolean[]{false,true}) {
            float side=left?-1F:1F;
            var c=left?ItemDisplayContext.FIRST_PERSON_LEFT_HAND:ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            float worstGap=Float.POSITIVE_INFINITY;
            for(int i=0;i<80;i++) {
                float phase=(float)(i*2*Math.PI/80);
                var arm=new PoseStack(); CatalystHandPose.anchor(arm,left,0,0); CatalystHandPose.arm(arm,left);
                float top=Float.NEGATIVE_INFINITY;
                for(float x:new float[]{-side*6F/16F-.145F,-side*6F/16F+.145F})
                    for(float y:new float[]{0F,.76F})for(float z:new float[]{-.145F,.145F}) {
                        var v=arm.last().pose().transformPosition(new Vector3f(x,y,z));
                        if(v.z<-.01F)top=Math.max(top,v.y/-v.z);
                    }
                var item=new PoseStack(); CatalystHandPose.anchor(item,left,0,0);
                model.getTransforms().getTransform(c).apply(left,item);item.translate(-.5,-.5,-.5);
                var gem=render(mesh,item,phase);
                worstGap=Math.min(worstGap,gem.projectedBottom-top);
            }
            System.out.printf("First-person %s projected clearance: %.4f%n",left?"left":"right",worstGap);
            if(worstGap<.025F)throw new AssertionError("hand and catalyst overlap in projection");
        }
        // True vanilla ItemInHandLayer transform, from the posed arm. Check both skin widths,
        // both hands, and an entire orbital bob cycle. No independent torso anchor exists.
        for(boolean left:new boolean[]{false,true})for(boolean slim:new boolean[]{false,true}){
            float side=left?1F:-1F;
            float minGap=Float.POSITIVE_INFINITY,maxGap=Float.NEGATIVE_INFINITY;
            float maxLateral=0;
            PlayerModel<LivingEntity> playerModel=new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE,slim),64,64).bakeRoot(),slim);
            HumanoidArm hand=left?HumanoidArm.LEFT:HumanoidArm.RIGHT;
            var actualArm=left?playerModel.leftArm:playerModel.rightArm;
            for(int i=0;i<80;i++){
                // Include vanilla idle arm motion in the clearance envelope.
                double phase=i*Math.PI*2/80;
                actualArm.xRot=(float)(-Math.PI/3+.05*Math.sin(phase));
                actualArm.yRot=0;
                actualArm.zRot=-side*.045F+(float)(side*.04*Math.cos(phase));
                PoseStack tp=new PoseStack();
                actualArm.translateAndRotate(tp);
                float centerX=side*(slim?.5F:1F)/16F;
                float half=(slim?1.5F:2F)/16F;
                float palmTop=Float.POSITIVE_INFINITY;
                Vector3f palm=tp.last().pose().transformPosition(new Vector3f(centerX,9F/16F,0));
                for(float x:new float[]{centerX-half,centerX+half})
                    for(float y:new float[]{7F/16F,10F/16F})
                        for(float z:new float[]{-2F/16F,2F/16F})
                            palmTop=Math.min(palmTop,tp.last().pose().transformPosition(new Vector3f(x,y,z)).y);
                // Call the actual vanilla/Forge model's wrist transformation, including slim arms.
                tp=new PoseStack();
                playerModel.translateToHand(hand,tp);
                tp.mulPose(Axis.XP.rotationDegrees(-90));tp.mulPose(Axis.YP.rotationDegrees(180));
                tp.translate((left?-1F:1F)/16F,2F/16F,-10F/16F);
                var context=left?ItemDisplayContext.THIRD_PERSON_LEFT_HAND:ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                model.getTransforms().getTransform(context).apply(left,tp);tp.translate(-.5,-.5,-.5);
                var r=render(mesh,tp,(float)(i*Math.PI*2/80));
                if(r.count!=4296)throw new AssertionError("third person vertices");
                float gap=palmTop-r.maxY;
                minGap=Math.min(minGap,gap);maxGap=Math.max(maxGap,gap);
                maxLateral=Math.max(maxLateral,Math.abs((r.minX+r.maxX)*.5F-palm.x));
                if(r.maxZ>-.26F)throw new AssertionError("device behind the held hand");
            }
            System.out.printf("Third-person %s %s hand: gap %.4f..%.4f, lateral %.4f blocks%n",left?"left":"right",slim?"slim":"normal",minGap,maxGap,maxLateral);
            if(minGap<-.035F||maxGap>.14F||maxLateral>.07F)
                throw new AssertionError("catalyst not closely aligned to actual wrist");
        }
        for(int i=0;i<CatalystMesh.SHARD_COUNT;i++){
            var a0=new PoseStack();CatalystPose.shard(a0,i,0);
            var a1=new PoseStack();CatalystPose.shard(a1,i,(float)Math.PI/2);
            var a2=new PoseStack();CatalystPose.shard(a2,i,(float)(Math.PI*2));
            var start=a0.last().pose().getTranslation(new Vector3f());
            var motion=a1.last().pose().getTranslation(new Vector3f());
            var end=a2.last().pose().getTranslation(new Vector3f());
            if(start.distance(motion)<.005F||start.distance(end)>.0001F)throw new AssertionError("chip motion "+i);
        }
        PoseStack p=new PoseStack();p.translate(-.5,-.5,-.5);
        var a=render(mesh,p,0);var b=render(mesh,p,(float)Math.PI/2);var loop=render(mesh,p,(float)(Math.PI*2));
        if(Math.abs(a.weighted-b.weighted)<.01||Math.abs(a.weighted-loop.weighted)>.005)throw new AssertionError("motion/loop");
        System.out.println("PASS: all transforms, optimized mesh, normal/UV, loop and ground clearance.");
    }
}
