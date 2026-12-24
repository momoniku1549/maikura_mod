import com.nightfall.regalia.client.WearableMotion;
public class WearableMotionTest{
    static void check(boolean x,String msg){if(!x)throw new AssertionError(msg);}
    public static void main(String[] args){
        float[] a=new float[3],b=new float[3];
        var rest=WearableMotion.frame(0,0,0,0,0,true,false,0,0,0);
        WearableMotion.deform(3,20,3,1,true,rest,a,0);
        check(a[0]==3&&a[1]==20&&a[2]==3,"disabled identity");
        var run=WearableMotion.frame(1,-1,.35f,.02f,.4f,false,true,1,1,0);
        WearableMotion.deform(0,10.28f,2.7f,1,true,run,a,0);
        check(Math.abs(a[1]-10.28f)<1e-6&&Math.abs(a[2]-2.7f)<1e-6,"waist anchor");
        WearableMotion.deform(3,22,3,1,true,run,a,0);
        check(a[1]<22&&a[2]>3,"jump lifts hem and runs back");
        WearableMotion.deform(3,22,3,1,true,run,b,0);
        for(int i=0;i<3;i++)check(a[i]==b[i]&&Float.isFinite(a[i]),"shared point deforms identically");
        WearableMotion.deform(-3,22,-3,1,true,run,a,0);
        WearableMotion.deform(-3,22,-3,1,true,run,b,0);
        check(a[0]==b[0]&&a[1]==b[1]&&a[2]==b[2],"front shell continuity");
        // Single cape hinge, no leg-follow distortion or stretched cloth.
        WearableMotion.deform(0,.9f,2.95f,2,false,run,a,0);
        check(Math.abs(a[1]-.9f)<1e-6&&Math.abs(a[2]-2.95f)<1e-6,"cape pivot fixed");
        WearableMotion.deform(0,16.9f,2.95f,2,false,run,b,0);
        check(b[1]<16.9f&&b[2]>2.95f,"cape lifts backward during run/jump");
        check(Math.abs(Math.hypot(b[1]-a[1],b[2]-a[2])-16)<.0001,"cape keeps sixteen-pixel length");
        WearableMotion.deform(5,16.9f,2.95f,2,false,run,a,0);
        check(a[0]==5&&a[1]==b[1]&&a[2]==b[2],"cape stays one rectangular cloth");
        WearableMotion.deform(0,16.9f,2.95f,2,false,rest,a,0);
        check(a[1]==16.9f&&a[2]==2.95f,"cape motion disabled identity");
        System.out.println("PASS: wearable cloth anchor, identical shared point offsets, jump lift, disabled identity.");
    }
}
