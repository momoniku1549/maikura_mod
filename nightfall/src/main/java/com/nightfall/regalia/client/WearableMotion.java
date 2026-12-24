package com.nightfall.regalia.client;

/** Pure continuous cloth deformation; no physics entities or per-piece animation seams. */
public final class WearableMotion {
    public record Frame(float rightLeg,float leftLeg,float speed,float forward,float side,
                        float rise,float fall,float power,float phase,float yaw) {}
    private WearableMotion(){}
    private static float clamp(float v,float min,float max){return Math.max(min,Math.min(max,v));}
    private static float smooth(float t){return t*t*(3-2*t);}
    public static Frame frame(float rightLeg,float leftLeg,float forward,float side,float vertical,
                              boolean grounded,boolean sprint,float phase,float strength,float headYaw){
        rightLeg=clamp(rightLeg,-1.5f,1.5f);leftLeg=clamp(leftLeg,-1.5f,1.5f);
        float speed=clamp((float)Math.hypot(forward,side)/.32f,0,1);
        float wind=clamp(forward/.32f,0,1)*(sprint?1f:.78f);
        float rise=grounded?0:clamp(vertical/.42f,0,1);
        float fall=grounded?0:clamp(-vertical/.90f,0,1);
        return new Frame(rightLeg,leftLeg,speed,wind,clamp(side/.32f,-1,1),rise,fall,
                         clamp(strength,0,1.5f),phase,headYaw);
    }
    /** Output coordinates in Minecraft model pixels. Flags mirror NFW. */
    public static void deform(float x,float y,float z,int flags,boolean overcoat,Frame f,float[] out,int i){
        if((flags&4)!=0){
            // Flare high collar slightly while the square head turns. Anchor the base.
            float a=clamp((-.10f-y)/1.5f,0,1);
            float angle=Math.abs(f.yaw);
            float clearance=clamp((float)(Math.abs(Math.cos(angle))+Math.abs(Math.sin(angle))-1),0,.42f);
            float scale=1+a*clearance*.83f;
            x*=scale;z*=scale;
        }
        if((flags&2)!=0&&!overcoat&&f.power>0){
            // One rear cape, like a hinged Minecraft cloak. Its top stays at
            // the upper back; all vertices receive exactly the same rigid rotation.
            // Use the stride envelope (not individual leg phase) for clearance.
            float gait=Math.max(Math.abs(f.rightLeg),Math.abs(f.leftLeg));
            float degrees=7+f.power*(22*f.forward+7*f.speed+10*f.rise+18*f.fall+5*gait);
            degrees=clamp(degrees,7,52);
            double angle=Math.toRadians(degrees);
            float dy=y-.9f,dz=z-2.95f;
            y=.9f+(float)(dy*Math.cos(angle)-dz*Math.sin(angle));
            z=2.95f+(float)(dy*Math.sin(angle)+dz*Math.cos(angle));
        }
        if((flags&1)!=0){
            float start=overcoat?10.28f:1.30f;
            float t=clamp((y-start)/(23f-start),0,1),s=smooth(t);
            if(f.power>0&&t>0){
                // Forward travel, takeoff and falling lift the fabric progressively.
                float lift=f.power*(.32f*f.speed+1.25f*f.rise+.86f*f.fall)*s;
                float wind=f.power*(2.1f*f.forward+.70f*f.rise+.9f*f.fall)*s;
                float ripple=f.power*(.10f+.31f*f.speed+.14f*f.rise)*
                    (float)Math.sin(f.phase-y*.32f+x*.13f)*s;
                float backWeight=clamp((z+1.3f)/3.8f,0,1);
                z+=wind*backWeight+ripple;
                x+=f.power*f.side*.45f*s;
                y-=lift;
                // The two knees move in opposing directions; maintain continuity by
                // calculating the same continuous offset for every shared position.
                float legY=Math.max(0,y-12f);
                float rz=(float)Math.sin(f.rightLeg)*legY, lz=(float)Math.sin(f.leftLeg)*legY;
                float gate=1-smooth(clamp((Math.abs(x)-4.1f)/2.0f,0,1));
                float strength=.87f*Math.min(1,f.power)*gate*smooth(clamp(legY/3f,0,1));
                if(z>0.8f)z+=Math.max(0,Math.max(rz,lz)+3.25f-z)*strength;
                if(overcoat&&z<-.8f){
                    // Opening spreads in front during a stride instead of showing knees.
                    float near=x<=0?rz:lz;
                    z-=Math.max(0,z-(near-3.25f))*strength;
                    x+=Math.copySign(.76f*clamp(Math.abs(f.rightLeg-f.leftLeg),0,1)*strength,x);
                }
            }
        }
        if((flags&8)!=0&&f.power>0){
            // Short coat tails follow the near leg modestly without pulling the belt.
            float t=clamp((y-10.6f)/3.3f,0,1);
            float leg=x<0?f.rightLeg:f.leftLeg;
            z+=(float)Math.sin(leg)*t*.60f*f.power;
        }
        out[i]=x;out[i+1]=y;out[i+2]=z;
    }
}
