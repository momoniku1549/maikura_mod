package com.nightfall.regalia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.RegaliaConfig;
import com.nightfall.regalia.mantle.MantleEquipment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.WeakHashMap;
import java.util.Map;

/** Renders original atlas UVs on the vanilla biped's already evaluated part poses.
 * No custom entity, shader, framebuffer or extra per-piece buffers. */
public final class WearableArmorModel extends Model {
    private final boolean overcoat;
    private HumanoidModel<?> base;
    private HumanoidArm stowedArm;
    private int slot;
    private boolean slim, hideCommanderChest, hideCommanderCape, chestClearance, helmetClearance,special;
    private DrapedMantleMotion.Pose mantlePose;
    private WearableMesh.Mesh surfaceMesh;
    private DrapedMantleSurface surface;
    private final Map<LivingEntity,DrapedMantlePhysics.State> clothStates=new WeakHashMap<>();
    private DrapedMantlePhysics.State localState;
    private LivingEntity owner;
    public record Clock(double time,double x,double y,double z,float yaw){}
    private Clock clothClock;
    private final float[] vertexNormal=new float[3];
    private WearableMotion.Frame frame;
    private final float[] posed=new float[12];
    public WearableArmorModel(boolean overcoat){
        super(RenderType::armorCutoutNoCull);
        this.overcoat=overcoat;
    }
    public WearableArmorModel prepare(LivingEntity entity,EquipmentSlot equipment,HumanoidModel<?> model,float partialTick){
        base=model;owner=entity;
        slot=overcoat?WearableMesh.OUTER:switch(equipment){
            case HEAD->WearableMesh.HEAD;case CHEST->WearableMesh.CHEST;
            case LEGS->WearableMesh.LEGS;case FEET->WearableMesh.FEET;
            default->-1;
        };
        stowedArm=equipment==EquipmentSlot.CHEST&&!overcoat&&entity instanceof Player p&&MantleArmControl.stowing(p)
                ?p.getMainArm().getOpposite():null;
        slim=entity instanceof AbstractClientPlayer p&&"slim".equals(p.getModelName());
        hideCommanderChest=false;
        hideCommanderCape=!overcoat&&slot==WearableMesh.CHEST&&entity instanceof Player p
                &&!MantleEquipment.hidden(p)&&MantleEquipment.get(p).is(NightfallRegalia.MANTLE.get());
        chestClearance=overcoat&&!entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
             &&!entity.getItemBySlot(EquipmentSlot.CHEST).is(NightfallRegalia.COMMANDER_JACKET.get());
        helmetClearance=overcoat&&!entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
             &&!entity.getItemBySlot(EquipmentSlot.HEAD).is(NightfallRegalia.COMMANDER_CAP.get());
        Vec3 delta=entity.getDeltaMovement();
        double dx=entity.getX()-entity.xo,dz=entity.getZ()-entity.zo,dy=entity.getY()-entity.yo;
        if(!Double.isFinite(dx)||!Double.isFinite(dz)||Math.hypot(dx,dz)>1.5||Math.hypot(dx,dz)<.0001){dx=delta.x;dz=delta.z;}
        if(!Double.isFinite(dy)||Math.abs(dy)>1.5||Math.abs(dy)<.0001)dy=delta.y;
        double yaw=Math.toRadians(Mth.rotLerp(partialTick,entity.yBodyRotO,entity.yBodyRot));
        float forward=(float)(-dx*Math.sin(yaw)+dz*Math.cos(yaw)),side=(float)(dx*Math.cos(yaw)+dz*Math.sin(yaw));
        special=entity.isSwimming()||entity.isVisuallySwimming()||entity.isFallFlying()||entity.isSleeping();
        float strength=RegaliaConfig.CLOTH_MOTION.get()&&!special?RegaliaConfig.CLOTH_STRENGTH.get().floatValue():0;
        frame=WearableMotion.frame(model.rightLeg.xRot,model.leftLeg.xRot,forward,side,(float)dy,
               entity.onGround(),entity.isSprinting(),(entity.tickCount+partialTick)*.28f+entity.getId()*.19f,
               strength,model.head.yRot);
        if(overcoat||slot==WearableMesh.CHEST){
            clothClock=new Clock(entity.tickCount+partialTick,
                    Mth.lerp((double)partialTick,entity.xo,entity.getX()),
                    Mth.lerp((double)partialTick,entity.yo,entity.getY()),
                    Mth.lerp((double)partialTick,entity.zo,entity.getZ()),
                    Mth.rotLerp(partialTick,entity.yBodyRotO,entity.yBodyRot));
            if(hideCommanderChest||hideCommanderCape)clothStates.remove(entity);
        }
        return this;
    }
    public WearableArmorModel prepare(LivingEntity entity,EquipmentSlot slot,HumanoidModel<?> model){
        return prepare(entity,slot,model,Minecraft.getInstance().getFrameTime());
    }
    private ModelPart part(int limb){
        return switch(limb){
            case WearableMesh.HEAD_BONE->base.head;
            case WearableMesh.RIGHT_ARM->base.rightArm;case WearableMesh.LEFT_ARM->base.leftArm;
            case WearableMesh.RIGHT_LEG->base.rightLeg;case WearableMesh.LEFT_LEG->base.leftLeg;
            default->base.body;
        };
    }
    private static Matrix4f matrix(ModelPart part){
        PoseStack s=new PoseStack();part.translateAndRotate(s);return new Matrix4f(s.last().pose());
    }
    private static DrapedMantleMotion.Bone bone(Matrix4f inv,ModelPart p,float minX,float minY,float minZ,float maxX,float maxY,float maxZ){
        return new DrapedMantleMotion.Bone(new Matrix4f(inv).mul(matrix(p)),minX,minY,minZ,maxX,maxY,maxZ);
    }
    /** Built once per chest render; exact model-part rotations, including crouch, aiming and crossbow poses. */
    private DrapedMantleMotion.Pose makeMantlePose(){
        Matrix4f inv=matrix(base.body).invert();
        float outer=slim?2.80f:3.94f,inner=slim?1.79f:2.00f;
        return new DrapedMantleMotion.Pose(
            bone(inv,base.rightArm,-outer,-2.40f,-2.88f,inner,10.31f,2.88f),
            bone(inv,base.leftArm,-inner,-2.40f,-2.88f,outer,10.31f,2.88f),
            bone(inv,base.rightLeg,-2.75f,-.65f,-3.46f,2.75f,12.16f,2.95f),
            bone(inv,base.leftLeg,-2.75f,-.65f,-3.46f,2.75f,12.16f,2.95f),
            bone(inv,base.head,-4.49f,-8.25f,-4.49f,4.49f,.18f,4.49f),
            new DrapedMantleMotion.Bone(new Matrix4f(),-4.79f,-.08f,-2.98f,4.79f,12.5f,2.98f),
            slim,special,frame,overcoat,chestClearance);
    }
    @Override public void renderToBuffer(PoseStack stack,VertexConsumer out,int light,int overlay,float red,float green,float blue,float alpha){
        if(base==null||frame==null||slot<0||hideCommanderChest)return;
        WearableMesh.Mesh mesh=WearableMesh.get(overcoat);
        mantlePose=(overcoat||slot==WearableMesh.CHEST&&!hideCommanderCape)?makeMantlePose():null;
        if(mantlePose!=null){
            if(surfaceMesh!=mesh){
                surfaceMesh=mesh;surface=new DrapedMantleSurface(mesh);
                clothStates.clear();localState=null;
            }
            if(clothClock!=null){
                DrapedMantlePhysics.State state;
                if(owner!=null)state=clothStates.computeIfAbsent(owner,e->surface.newState());
                else{if(localState==null)localState=surface.newState();state=localState;}
                Clock c=clothClock;
                float strength=frame.power();
                if(owner!=null){
                    var camera=Minecraft.getInstance().getCameraEntity();
                    if(camera!=null&&camera.distanceToSqr(owner)>40*40)strength=0;
                }
                surface.prepare(state,new DrapedMantlePhysics.Sample(c.time,c.x,c.y,c.z,c.yaw,
                        matrix(base.body),mantlePose,strength));
            }else surface.prepare(mantlePose);
        }
        // Ageable vanilla models use differently scaled head and body. Normal player
        // models are adult; preserve sane sizing on other humanoid armor wearers.
        for(WearableMesh.Group group:mesh.groups()){
            if(group.slot()!=slot)continue;
            if(stowedArm==HumanoidArm.LEFT&&group.limb()==WearableMesh.LEFT_ARM
                ||stowedArm==HumanoidArm.RIGHT&&group.limb()==WearableMesh.RIGHT_ARM)continue;
            if(hideCommanderCape&&((group.flags()&WearableMesh.CAPE)!=0||group.name().startsWith("Body_Cape_Fastener")))continue;
            ModelPart part=part(group.limb());
            stack.pushPose();
            try{
                if(base.young){
                    if(group.limb()==WearableMesh.HEAD_BONE){
                        stack.scale(.75f,.75f,.75f);stack.translate(0,1,0);
                    }else{stack.scale(.5f,.5f,.5f);stack.translate(0,1.5,0);}
                }
                part.translateAndRotate(stack);
                emit(group,stack.last(),out,light,overlay,red,green,blue,alpha);
            }finally{stack.popPose();}
        }
    }
    private void emit(WearableMesh.Group group,PoseStack.Pose pose,VertexConsumer out,int light,int overlay,
                      float red,float green,float blue,float alpha){
        float[] v=group.vertices();
        int limb=group.limb(),flags=group.flags();
        DrapedMantleSurface.MapGroup cloth=mantlePose!=null&&surface!=null?surface.group(group):null;
        float px=0,py=0;
        // Source left/right in the preview are viewer-facing; negative x = vanilla right.
        if(limb==WearableMesh.RIGHT_ARM){px=-5;py=2;}
        else if(limb==WearableMesh.LEFT_ARM){px=5;py=2;}
        else if(limb==WearableMesh.RIGHT_LEG){px=-2;py=12;}
        else if(limb==WearableMesh.LEFT_LEG){px=2;py=12;}
        for(int off=0;off<v.length;off+=20){
            for(int k=0;k<4;k++){
                int j=off+5*k;
                float x=v[j],y=v[j+1],z=v[j+2];
                // Widen the original 3px Alex sleeve about its inner seam for Steve.
                if(!slim&&(limb==WearableMesh.RIGHT_ARM||limb==WearableMesh.LEFT_ARM)){
                    float inner=limb==WearableMesh.RIGHT_ARM?-4:4;
                    x=inner+(x-inner)*4f/3f;
                }
                // Armor is frequently 0.5–1 model pixel thicker than the bare skin.
                // Grow only the occupied chest/shoulder region; keep original long hem.
                if(chestClearance){
                    if(limb==WearableMesh.RIGHT_ARM||limb==WearableMesh.LEFT_ARM){
                        float center=limb==WearableMesh.RIGHT_ARM?(slim?-5.5f:-6f):(slim?5.5f:6f);
                        x=center+(x-center)*(slim?1.35f:1.15f);z*=1.24f;
                    }else{
                        float fade=1-Mth.clamp((y-10.2f)/7f,0,1);
                        x*=1+.15f*fade;z*=1+.19f*fade;
                    }
                }
                if(helmetClearance&&(flags&WearableMesh.COLLAR)!=0){
                    float fade=Mth.clamp((.1f-y)/.7f,0,1);x*=1+.20f*fade;z*=1+.20f*fade;
                }
                if(cloth!=null){
                    surface.vertex(cloth,j/5,posed,k*3);
                }else if((flags&WearableMesh.MANTLE_TRIM)!=0){
                    posed[k*3]=x;posed[k*3+1]=y;posed[k*3+2]=z;
                }else{
                    WearableMotion.deform(x,y,z,flags,overcoat,frame,posed,k*3);
                }
                posed[k*3]=(posed[k*3]-px)/16f;
                posed[k*3+1]=(posed[k*3+1]-py)/16f;
                posed[k*3+2]/=16f;
            }
            float ax=posed[3]-posed[0],ay=posed[4]-posed[1],az=posed[5]-posed[2];
            float bx=posed[6]-posed[0],by=posed[7]-posed[1],bz=posed[8]-posed[2];
            float nx=ay*bz-az*by,ny=az*bx-ax*bz,nz=ax*by-ay*bx;
            boolean smooth=cloth!=null&&surface.smoothFace(cloth,off/5);
            if(cloth!=null&&!smooth){
                // Narrow binding strips can become nonplanar; shade the whole
                // strip rather than deriving its normal from only one triangle.
                float cx=posed[9]-posed[0],cy=posed[10]-posed[1],cz=posed[11]-posed[2];
                nx+=by*cz-bz*cy;ny+=bz*cx-bx*cz;nz+=bx*cy-by*cx;
            }
            float len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            if(len<1e-9f){
                // A deformed quad can have one nearly collinear triangle. Preserve
                // the remaining triangle; if both fold flat, use the rest normal.
                ax=posed[6]-posed[0];ay=posed[7]-posed[1];az=posed[8]-posed[2];
                bx=posed[9]-posed[0];by=posed[10]-posed[1];bz=posed[11]-posed[2];
                nx=ay*bz-az*by;ny=az*bx-ax*bz;nz=ax*by-ay*bx;
                len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
                if(len<1e-9f){
                    ax=v[off+5]-v[off];ay=v[off+6]-v[off+1];az=v[off+7]-v[off+2];
                    bx=v[off+10]-v[off];by=v[off+11]-v[off+1];bz=v[off+12]-v[off+2];
                    nx=ay*bz-az*by;ny=az*bx-ax*bz;nz=ax*by-ay*bx;
                    len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
                    if(len<1e-9f)continue; // malformed source face only
                }
            }
            nx/=len;ny/=len;nz/=len;
            for(int k=0;k<4;k++){
                int j=off+k*5,p=k*3;
                float snx=nx,sny=ny,snz=nz;
                if(smooth){
                    surface.normal(cloth,j/5,vertexNormal,0);
                    snx=vertexNormal[0];sny=vertexNormal[1];snz=vertexNormal[2];
                }
                out.vertex(pose.pose(),posed[p],posed[p+1],posed[p+2]).color(red,green,blue,alpha)
                    .uv(v[j+3],v[j+4]).overlayCoords(overlay).uv2(light)
                    .normal(pose.normal(),snx,sny,snz).endVertex();
            }
        }
    }
}
