package com.nightfall.regalia.client;

/**
 * Per-wearer, frame-rate-independent cloth approximation.
 * Angles are stored in degrees in Gecko's baked coordinate convention
 * (+Y up, +Z toward the back of the armor, +X on the right-hand coat panel).
 * The panel is not a deformable mesh: four short thin segments act as a flexible hinge chain.
 */
public final class CoatMotion {
    private static final int PER_SIDE = 15;
    private static final int BACK = 0, SIDE = 4, FRONT = 8, BOW = 12;
    private static final String[] JOINTS = jointNames();
    public static final int JOINT_COUNT = JOINTS.length;
    private static String[] jointNames() {
        String[] names = new String[2 * PER_SIDE];
        for (int side=0; side<2; side++) {
            String lr = side==0 ? "Right" : "Left";
            int i=side*PER_SIDE;
            for (String panel : new String[]{"Back","Side","Front"})
                for (String suffix : new String[]{"Upper","Middle","Lower","Tip"})
                    names[i++] = "coat"+panel+lr+suffix;
            for (String suffix : new String[]{"Upper","Middle","Lower"})
                names[i++] = "bowTail"+lr+suffix;
        }
        return names;
    }
    private static final int AXES = 3;
    private final double[] angles = new double[JOINT_COUNT * AXES];
    private final double[] velocities = new double[JOINT_COUNT * AXES];
    private final double[] targets = new double[JOINT_COUNT * AXES];
    private final double[] drawAngles = new double[JOINT_COUNT * AXES];
    private double lastTick = Double.NaN;

    /** World tick plus partial tick; velocities in blocks/tick; walking/body rotations in degrees. */
    public record Input(double tick, double forward, double strafe, double vertical,
                        double yawChange, double rightLeg, double leftLeg, double bodyPitch,
                        boolean sprint, boolean crouch, boolean ground, boolean gliding,
                        boolean swimming, boolean sleeping, double phaseOffset, double strength) {}

    public static String jointName(int index) { return JOINTS[index]; }
    public static int jointIndex(String name) {
        for (int i = 0; i < JOINTS.length; i++) {
            if (JOINTS[i].equals(name)) return i;
        }
        return -1;
    }

    public float radians(int index, int axis) {
        return (float)Math.toRadians(drawAngles[index * AXES + axis]);
    }
    public double degrees(int index, int axis) { return drawAngles[index * AXES + axis]; }

    public void update(Input raw) {
        final double tick = finite(raw.tick, 0);
        double forward = clamp(finite(raw.forward, 0), -1.1, 1.1);
        double strafe = clamp(finite(raw.strafe, 0), -1.1, 1.1);
        double vertical = clamp(finite(raw.vertical, 0), -1.4, 1.4);
        double speed = Math.hypot(forward, strafe);
        double move = clamp(speed / .29, 0, 1.45);
        double airFall = raw.ground ? 0 : clamp(-vertical, 0, 1.1);
        double rise = raw.ground ? 0 : clamp(vertical, 0, .55);
        double phase = tick * .25 + finite(raw.phaseOffset, 0);
        double flutter = Math.sin(phase);
        double flutterB = Math.sin(phase * 1.73 + .7);
        double drift = clamp(strafe * 35 + finite(raw.yawChange, 0) * .22, -15, 15);
        double power = clamp(finite(raw.strength, 1), 0, 1.5);

        // A moderate constant bend on the back cloth increases sharply with movement.
        // Forward motion trails the coat backward; stepping backward is handled separately.
        double wind = 2.2 + 54 * Math.max(0, forward)
            + 28 * Math.abs(strafe) + 9 * move
            + ((raw.sprint && speed > .015) ? 12 : 0)
            + 31 * airFall + 7 * rise;
        wind *= power;
        if (raw.gliding) wind = Math.max(wind, 53 * power);
        if (raw.swimming) wind = Math.max(wind, 28 * power);
        if (raw.crouch) wind += 8 * power;

        double reverse = power * (Math.max(0, -forward) * 32 + move * 1.3);
        double body = clamp(finite(raw.bodyPitch, 0), -45, 45);
        double legRight = clamp(finite(raw.rightLeg, 0) - body, -80, 80);
        double legLeft = clamp(finite(raw.leftLeg, 0) - body, -80, 80);
        double sway = power * (1.0 + 3.4 * move + 2.1 * airFall);
        double bowWind = wind * .87 + 3 * move * power;

        for (int side = 0; side < 2; side++) {
            final int b = side * PER_SIDE;
            double outward = side == 0 ? 1 : -1;
            double leg = side == 0 ? legRight : legLeft;
            double localWave = Math.sin(phase + side * 1.6);
            double back = Math.max(wind + sway * localWave, Math.max(0, leg) * .89 + 2.5);
            double front = Math.max(reverse + 1.5 + sway * .40 * flutter,
                                   Math.max(0, -leg) * .91 + 1.5);
            double sidePitch = -leg * .38 - wind * .17 + reverse * .15;
            // Gentle rest flare is already in the geometry. Add only a little extra roll.
            double flare = 1.4 + move * 2.6 + airFall * 1.5 + (raw.crouch ? 2.8 : 0);
            set(b+BACK, -clamp(back*.87, 0, 61), drift*.12, outward*flare*.46);
            set(b+SIDE, clamp(sidePitch, -48, 42), drift*.15, outward*flare*.65);
            set(b+FRONT, clamp(front*.90,0,63), drift*.08, outward*flare*.25);
            for (int j=1;j<4;j++) {
                // Traveling waves and progressively slower springs soften the bend at the hems.
                double wave = Math.sin(phase * 1.53 + side*.95 - j*.64);
                double fraction = j==1 ? .12 : j==2 ? .085 : .06;
                set(b+BACK+j,-clamp(wind*fraction+sway*wave*.68,-5,14),
                    drift*.035,outward*flare*.16+wave*sway*.20);
                set(b+SIDE+j,clamp(-wind*fraction*.56+sway*wave*.78,-12,9),
                    drift*.045,outward*flare*.20+wave*sway*.22);
                set(b+FRONT+j,clamp(reverse*fraction+sway*wave*.50,-4,12),
                    drift*.035,outward*flare*.10+wave*sway*.20);
            }
            set(b+BOW,-clamp(Math.max(bowWind,back*.88)+sway*.75*localWave,0,62),
                drift*.15,outward*(.7+move*1.0)+drift*.24+sway*.45*flutter);
            for (int j=1;j<3;j++) {
                double ribbonWave = Math.sin(phase*1.73-j*.86+side);
                set(b+BOW+j,-clamp(wind*(j==1?.19:.14)+sway*ribbonWave*.92,-6,19),
                    drift*.10,drift*.15+sway*ribbonWave*.93);
            }
        }
        if (raw.sleeping || power == 0) {
            java.util.Arrays.fill(targets, 0);
        }
        double dt = (tick - lastTick) / 20.0;
        if (!Double.isFinite(lastTick) || dt < -.05 || dt > .65 || raw.sleeping) {
            System.arraycopy(targets, 0, angles, 0, targets.length);
            java.util.Arrays.fill(velocities, 0);
            lastTick = tick;
        } else if (dt > 0) {
            // Closed-form critically damped spring: stable even at low or high FPS.
            for (int i = 0; i < angles.length; i++) {
                int joint = i / AXES % PER_SIDE;
                double omega = joint >= BOW ? 8.8 - 1.25*(joint-BOW) : 14.0 - 1.9*(joint%4);
                double y = angles[i] - targets[i];
                double c = velocities[i] + omega * y;
                double decay = Math.exp(-omega * dt);
                angles[i] = targets[i] + (y + c * dt) * decay;
                velocities[i] = (velocities[i] - omega * c * dt) * decay;
            }
            lastTick = tick;
        }
        System.arraycopy(angles, 0, drawAngles, 0, angles.length);

        if (!raw.sleeping && power > 0 && !raw.gliding && !raw.swimming) {
            // The leg-clearance envelope is applied directly, not delayed by the spring.
            // Left/right panels react independently, reducing (not eliminating) crossings.
            clearance(0, legRight);
            clearance(PER_SIDE, legLeft);
        }
        for (int i = 0; i < drawAngles.length; i++)
            drawAngles[i] = clamp(finite(drawAngles[i], 0), -72, 72);
    }

    private void clearance(int base, double leg) {
        // Keep the front flap ahead of a forward-moving thigh; rear behind a backward-moving thigh.
        if (leg > 5) {
            double minRear = Math.min(65, leg * .98 + 2.2);
            drawAngles[base * AXES] = Math.min(drawAngles[base * AXES], -minRear);
            drawAngles[(base+BOW) * AXES] = Math.min(drawAngles[(base+BOW) * AXES], -minRear * .88);
        }
        if (leg < -5) {
            double minFront = Math.min(65, -leg * .98 + 2);
            drawAngles[(base+FRONT) * AXES] = Math.max(drawAngles[(base+FRONT) * AXES], minFront);
        }
    }

    private void set(int joint, double x, double y, double z) {
        targets[joint * AXES] = x;
        targets[joint * AXES + 1] = y;
        targets[joint * AXES + 2] = z;
    }
    private static double clamp(double value, double low, double high) {
        return Math.max(low, Math.min(high, value));
    }
    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }
}
