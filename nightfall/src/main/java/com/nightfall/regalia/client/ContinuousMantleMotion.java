package com.nightfall.regalia.client;

/** Per-wearer shoulder-pivot cape motion. Front gait clearance is independent. */
public final class ContinuousMantleMotion {
    public record Input(double tick,double forward,double sideways,double vertical,
                        double rightLeg,double leftLeg,boolean sprint,boolean crouch,
                        boolean grounded,boolean swimming,boolean gliding,boolean sleeping,
                        double phaseOffset,double strength,boolean enabled){}
    public record Frame(int poseA,int poseB,float fraction,float pitch,float side,float ripple,float phase){
        public static final Frame REST=new Frame(0,0,0,0,0,0,0);
    }
    private double tick=Double.NaN, pitch,velocity,side;
    private double takeoff,landing,prevVertical;
    private boolean wasGrounded=true,wasSpecial;
    public Frame update(Input in){
        double t=finite(in.tick,0),power=clamp(finite(in.strength,1),0,1.5);
        if(!in.enabled||in.sleeping){tick=t;pitch=velocity=side=takeoff=landing=0;wasGrounded=in.grounded;wasSpecial=true;prevVertical=0;return Frame.REST;}
        double gait=clamp((finite(in.leftLeg,0)-finite(in.rightLeg,0))*.5,-50,50);
        if(in.swimming||in.gliding)gait=0;
        double mag=Math.abs(gait);
        int walk=gait>=0?1:3,run=gait>=0?2:4;
        int a=mag<=32?0:walk,b=mag<=32?walk:run;
        float blend=(float)(mag<=32?mag/32:(mag-32)/18);
        double f=clamp(finite(in.forward,0),-1,1),s=clamp(finite(in.sideways,0),-1,1);
        double speed=clamp(Math.hypot(f,s)/.35,0,1);
        double vert=clamp(finite(in.vertical,0),-3,1.5);
        double dt=(t-tick)/20;
        boolean reset=!Double.isFinite(tick)||dt<-.05||dt>.65;
        boolean special=in.swimming||in.gliding;
        if(reset||special||wasSpecial){takeoff=landing=0;}
        else{
            if(!in.grounded&&wasGrounded)takeoff=1;
            if(in.grounded&&!wasGrounded){landing=clamp(.24+Math.max(0,-prevVertical)*.35,0,.85);takeoff=0;}
            if(dt>0){takeoff*=Math.exp(-5.0*dt);landing*=Math.exp(-8*dt);}
        }
        double rise=clamp(vert/.42,0,1),fall=clamp(-vert/1.2,0,1);
        // Mostly a flap angle: a 20-pixel cape rotates, not a balloon expanding.
        double movement=4*speed+24*clamp(Math.max(0,f)/.30,0,1)+(in.sprint&&speed>.1?8:0);
        // A small gait dependent minimum keeps the rear cloth behind the moving legs.
        movement=Math.max(movement,mag*.50);
        double air=in.grounded?5*landing:(6+11*rise+17*Math.sqrt(fall)+6*takeoff);
        // A seamless wrap cannot swing as far as a detached cape without stretching
        // the side cloth. Keep normal sprint near 28 degrees and bound extremes.
        double target=clamp(.79*power*(special?(in.gliding?52:24):movement+air+(in.crouch?7:0)),0,43);
        double targetSide=power*clamp(s/.35,-1,1)*4.2;
        if(power==0){pitch=velocity=side=takeoff=landing=0;}
        else if(reset||wasSpecial){pitch=target;velocity=0;side=targetSide;}
        else if(dt>0){
            // Analytical damped spring, preserving cape inertia and avoiding frame rate dependence.
            double omega=13,zeta=.83,decay=zeta*omega,w=omega*Math.sqrt(1-zeta*zeta);
            double x=pitch-target,beta=(velocity+decay*x)/w,co=Math.cos(w*dt),si=Math.sin(w*dt),e=Math.exp(-decay*dt);
            double shape=x*co+beta*si,next=target+e*shape;
            velocity=e*((-x*w*si+beta*w*co)-decay*shape);
            pitch=clamp(next,0,43);
            if(next!=pitch)velocity=0;
            side+=(targetSide-side)*(1-Math.exp(-10*dt));
        }
        if(dt>=0||reset)tick=t;
        prevVertical=vert;wasGrounded=in.grounded;wasSpecial=special;
        float phase=(float)Math.IEEEremainder(t*.34+finite(in.phaseOffset,0),Math.PI*2);
        // Small bend only, no widening or side inflation.
        float ripple=(float)(power*(.12+speed*.8+(in.grounded?0:.45))*Math.min(1,pitch/8));
        return new Frame(a,b,blend,(float)pitch,(float)side,ripple,phase);
    }
    private static double clamp(double a,double lo,double hi){return Math.max(lo,Math.min(hi,a));}
    private static double finite(double a,double backup){return Double.isFinite(a)?a:backup;}
}
