import com.nightfall.regalia.client.CoatMotion;

public class CoatMotionTest {
    static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    static CoatMotion.Input input(double tick, double forward, double vertical, double right, double left,
                                    boolean sprint, boolean ground, double strength) {
        return new CoatMotion.Input(tick, forward, 0, vertical, 0, right, left, 0,
            sprint, false, ground, false, false, false, 0, strength);
    }
    static double rear(CoatMotion motion) { return motion.degrees(0, 0); }
    static void finite(CoatMotion motion) {
        for (int j=0;j<CoatMotion.JOINT_COUNT;j++) for (int a=0;a<3;a++)
            require(Double.isFinite(motion.degrees(j,a)) && Math.abs(motion.degrees(j,a)) <= 72,
                "invalid joint angle");
    }
    public static void main(String[] args) {
        CoatMotion motion = new CoatMotion();
        motion.update(input(0, 0, 0, 0, 0, false, true, 1));
        double idle = rear(motion);
        for (int i=1;i<=120;i++) motion.update(input(i/3., .22,0,0,0,false,true,1));
        double walk = rear(motion);
        for (int i=121;i<=240;i++) motion.update(input(i/3., .35,0,0,0,true,true,1));
        double sprint = rear(motion);
        require(Math.abs(motion.degrees(CoatMotion.jointIndex("coatBackRightTip"),0)) > .2, "hem tip does not bend");
        require(walk < idle-10, "coat does not trail walking");
        require(sprint < walk-10, "sprint does not increase trailing");
        require(motion.degrees(CoatMotion.jointIndex("bowTailRightUpper"),0) < -15, "ribbon not animated");
        motion.update(input(81,.22,0,45,-45,false,true,1));
        require(rear(motion) <= -46, "rear misses backward thigh");
        require(motion.degrees(CoatMotion.jointIndex("coatFrontLeftUpper"),0) >= 46, "front misses forward thigh");
        for (int i=244;i<=360;i++) motion.update(input(i/3.,0,-.9,0,0,false,false,1));
        double fall = rear(motion);
        require(fall < -20, "fall does not lift cloth");
        for (int i=361;i<=600;i++) motion.update(input(i/3.,0,0,0,0,false,true,1));
        double stopped = rear(motion);
        require(Math.abs(stopped) < 6, "coat fails to settle after stopping");
        CoatMotion other = new CoatMotion();
        other.update(input(200,0,0,0,0,false,true,1));
        require(Math.abs(rear(other)) < 6, "independent wearer pose");
        for (int i=601;i<=720;i++) motion.update(input(i/3.,.35,0,45,-45,true,true,0));
        for (int j=0;j<CoatMotion.JOINT_COUNT;j++) for (int a=0;a<3;a++)
            require(Math.abs(motion.degrees(j,a)) < .1, "motion strength zero failed");
        motion.update(input(1000,Double.NaN,Double.POSITIVE_INFINITY,0,0,false,false,1));
        finite(motion);
        require(CoatMotion.JOINT_COUNT == 30 && CoatMotion.jointIndex("bowTailLeftLower") == 29,
            "joint lookup");
        System.out.printf("PASS: idle %.1f°, walk %.1f°, sprint %.1f°, fall %.1f°, stopped %.1f°; 30 joints, leg envelope, independent state, strength and finite angles%n",
            idle,walk,sprint,fall,stopped);
    }
}
