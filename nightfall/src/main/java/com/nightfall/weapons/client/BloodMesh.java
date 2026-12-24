package com.nightfall.weapons.client;
import java.io.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
public final class BloodMesh {
 private final float[] coords;
 private final int[] colors;
 private final boolean[] crystal,handle;
 public BloodMesh(){
  try(var in=new DataInputStream(new BufferedInputStream(BloodMesh.class.getResourceAsStream("/assets/nightfall_weapons_test/meshes/bloodcrystal.nfb")))){
   if(in.readInt()!=0x42435231)throw new IOException("bad mesh header");
   int n=in.readInt();if(n<=0||n>6000)throw new IOException("bad mesh count");
   coords=new float[n*24];colors=new int[n*6];crystal=new boolean[n];handle=new boolean[n];
   for(int i=0;i<n;i++){
    crystal[i]=in.readUnsignedByte()==1;
    for(int j=0;j<6;j++)colors[i*6+j]=in.readUnsignedByte();
    for(int j=0;j<24;j++)coords[i*24+j]=in.readFloat();
    // Grip and pommel below the guard collar. Classify once, for both morph endpoints.
    handle[i]=true;
    for(int j=1;j<24;j+=3)if(coords[i*24+j]>.094f)handle[i]=false;
   }
   if(in.read()!=-1)throw new IOException("trailing mesh data");
  }catch(IOException ex){throw new IllegalStateException(ex);}
 }
 public static void position(PoseStack s,ItemDisplayContext ctx,float f,float pulse){
  s.translate(.5,.5,.5);
  float dir=ctx==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||ctx==ItemDisplayContext.THIRD_PERSON_LEFT_HAND?-1:1;
  float scale;
  switch(ctx){
   case FIRST_PERSON_LEFT_HAND,FIRST_PERSON_RIGHT_HAND -> {
    // Match the rapier's 20 degree depth tilt. Keep x/-z constant along
    // the blade axis at the resting vanilla hand origin, even in perspective.
    s.translate(dir*.04f,-.05f,-.02f);
    s.mulPose(Axis.YP.rotationDegrees(-dir*39.03551f)); // atan(.60/.74)
    s.mulPose(Axis.XP.rotationDegrees(-20));
    s.mulPose(Axis.YP.rotationDegrees(dir*39.03551f));
    s.mulPose(Axis.YP.rotationDegrees(-90));scale=.67f;
   }
   case THIRD_PERSON_LEFT_HAND,THIRD_PERSON_RIGHT_HAND -> {
    // Cancel the vanilla forward offset so the leather is centered inside the fist.
    s.translate(0,-2f/16f,2f/16f);
    s.mulPose(Axis.XP.rotationDegrees(8));s.mulPose(Axis.YP.rotationDegrees(-90));scale=1.06f;
   }
   default -> {
    boolean ground=ctx==ItemDisplayContext.GROUND;
    if(ground)s.translate(0,.055,0);
    s.mulPose(Axis.ZP.rotationDegrees(ground?-72:-43));
    s.mulPose(Axis.YP.rotationDegrees(159));
    float tip=mix(1.65405f,2.9305f,f);
    scale=(ground?1.02f:1.19f)/(tip+.183f);
    s.scale(scale,scale,scale);s.translate(0,-(tip-.183f)*.5f,0);return;
   }
  }
  s.scale(scale,scale,scale);
 }
 private static float mix(float a,float b,float t){return a+(b-a)*t;}
 public void draw(PoseStack.Pose pose,VertexConsumer v,int light,int overlay,float f,ItemDisplayContext ctx){
  boolean first=ctx==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||ctx==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
  var m=pose.pose();var n=pose.normal();
  float cf=Math.min(1,f*1.6f);
  for(int i=0;i<crystal.length;i++){
   if(first&&handle[i])continue;
   int k=i*24,q=i*6;
   float x=mix(coords[k],coords[k+12],f),y=mix(coords[k+1],coords[k+13],f),z=mix(coords[k+2],coords[k+14],f);
   float a=mix(coords[k+3],coords[k+15],f)-x,b=mix(coords[k+4],coords[k+16],f)-y,c=mix(coords[k+5],coords[k+17],f)-z;
   float d=mix(coords[k+6],coords[k+18],f)-x,e=mix(coords[k+7],coords[k+19],f)-y,g=mix(coords[k+8],coords[k+20],f)-z;
   float nx=b*g-c*e,ny=c*d-a*g,nz=a*e-b*d;
   float len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);if(len<1e-11f)continue;
   nx/=len;ny/=len;nz/=len;
   float rx=n.m00()*nx+n.m10()*ny+n.m20()*nz,ry=n.m01()*nx+n.m11()*ny+n.m21()*nz,rz=n.m02()*nx+n.m12()*ny+n.m22()*nz;
   float r=mix(colors[q],colors[q+3],cf)/255f,green=mix(colors[q+1],colors[q+4],cf)/255f,blue=mix(colors[q+2],colors[q+5],cf)/255f;
   for(int j=k;j<k+12;j+=3){
    x=mix(coords[j],coords[j+12],f);y=mix(coords[j+1],coords[j+13],f);z=mix(coords[j+2],coords[j+14],f);
    v.vertex(m.m00()*x+m.m10()*y+m.m20()*z+m.m30(),m.m01()*x+m.m11()*y+m.m21()*z+m.m31(),
     m.m02()*x+m.m12()*y+m.m22()*z+m.m32(),r,green,blue,1,.5f,.5f,overlay,crystal[i]?15728880:light,rx,ry,rz);
   }
  }
 }
}
