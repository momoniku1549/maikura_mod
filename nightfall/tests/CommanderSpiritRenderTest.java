import com.nightfall.regalia.client.CommanderSpiritModel;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.nio.file.*;

public final class CommanderSpiritRenderTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static byte[] vertices(CommanderSpiritModel model)throws Exception{
        var bytes=new ByteArrayOutputStream();
        try(var d=new DataOutputStream(bytes)){
            model.renderToBuffer(new PoseStack(),new DrapedMantlePreview.Capture(d),15728880,0,1,1,1,1);
        }
        return bytes.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        for(int role=0;role<3;role++){
        var root=CommanderSpiritModel.layer(role).bakeRoot();
        for(String name:List.of("head","hat","body","right_arm","left_arm","right_leg","left_leg"))
            check(root.hasChild(name),"missing humanoid part "+name);
        check(root.getChild("head").hasChild("helm"),"helmet");
        check(root.getChild("body").hasChild("uniform_trim"),"trim");
        check(root.getChild("left_arm").hasChild("pauldron"),"shoulder");
        check(root.getChild("right_leg").hasChild("greave"),"boot");
        check(root.getChild("right_arm").hasChild("weapon"),"role weapon");
        if(role==2)check(root.getChild("left_arm").hasChild("shield"),"guard shield");
        if(role==1)check(root.getChild("body").hasChild("mantlet"),"archer cloth");
        var model=new CommanderSpiritModel(root);model.young=false;
        byte[] rest=vertices(model);int n=rest.length/36;
        check(n>=300&&n%24==0,"complete model cubes "+n);
        var f=ByteBuffer.wrap(rest).asFloatBuffer();
        float x0=100,x1=-100,y0=100,y1=-100;
        for(int i=0;i<n;i++){
            float x=f.get(),y=f.get(),z=f.get(),u=f.get(),v=f.get();
            check(Float.isFinite(x)&&Float.isFinite(y)&&Float.isFinite(z),"positions");
            check(u>=0&&u<=1&&v>=0&&v<=1,"valid UVs "+u+" "+v);
            x0=Math.min(x,x0);x1=Math.max(x,x1);y0=Math.min(y,y0);y1=Math.max(y,y1);
            for(int j=0;j<4;j++)check(Float.isFinite(f.get()),"normal");
        }
        check(y1-y0>1.8&&x1-x0>.8,"human dimensions");
        if(args.length>0){
            Path dir=Path.of(args[0]);Files.createDirectories(dir);
            Files.write(dir.resolve("role"+role+".bin"),rest);
            if(role==1){
                model.rightArm.xRot=-1.57f;model.leftArm.xRot=-1.57f;
                Files.write(dir.resolve("archer_aim.bin"),vertices(model));
            }
        }
        model.rightArm.xRot=.8f;model.leftArm.xRot=-.8f;model.leftLeg.xRot=.8f;model.rightLeg.xRot=-.8f;
        check(!Arrays.equals(rest,vertices(model)),"articulated walk");
        System.out.println("PASS: role "+role+", "+n+" vertices; finite geometry, atlas UVs, articulated limbs.");
        }
    }
}
