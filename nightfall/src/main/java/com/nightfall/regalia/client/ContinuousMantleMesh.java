package com.nightfall.regalia.client;

import com.google.gson.Gson;
import java.io.Reader;
import java.util.Arrays;
import java.util.Map;

/**
 * Render one unbroken cloth sheet from the front edge around both sides and back.
 * No GeckoLib cube approximation: a single shared-index surface, updated and
 * normal-smoothed every frame. All geometry is in model pixel coordinates.
 */
public final class ContinuousMantleMesh {
    private static final String[] POSES = {"Rest","Walk","Sprint","WalkOpposite","SprintOpposite"};
    private final float[][] poses;
    private final int[] indices; // quads, mirrored winding for Gecko coordinates
    private final float[] uv;
    private final float[] position, normal;
    private final int count;
    private final float[] rear,hingeDepth;
    private final float hingeY,hingeZ;

    private static final class Raw {
        String format;
        int columns;
        float[] rows,rear,hingeDepth;
        float hingeY,hingeZ;
        float[][] vertices, uv;
        int[][] faces;
        Map<String,float[][]> poses;
    }

    public static ContinuousMantleMesh load(Reader input) {
        return new ContinuousMantleMesh(new Gson().fromJson(input, Raw.class));
    }

    private ContinuousMantleMesh(Raw data) {
        if(data==null || !"nightfall_cape_cloth_v4".equals(data.format) ||
                data.vertices==null||data.vertices.length<4||data.vertices.length>40000
                ||data.faces==null||data.faces.length<1||data.faces.length>40000
                ||data.uv==null||data.uv.length!=data.vertices.length||data.poses==null
                ||data.rear==null||data.rear.length!=data.vertices.length
                ||data.hingeDepth==null||data.hingeDepth.length!=data.vertices.length
                ||!Float.isFinite(data.hingeY)||!Float.isFinite(data.hingeZ)
                ||data.hingeY<15||data.hingeY>26||Math.abs(data.hingeZ)>12)
            throw new IllegalArgumentException("Invalid hinged mantle format");
        count=data.vertices.length;
        rear=data.rear.clone();hingeDepth=data.hingeDepth.clone();hingeY=data.hingeY;hingeZ=data.hingeZ;
        for(float z:hingeDepth)if(!Float.isFinite(z)||Math.abs(z)>12)throw new IllegalArgumentException("Invalid cloth hinge depth");
        for(float w:rear)if(!Float.isFinite(w)||w<0||w>1)throw new IllegalArgumentException("Invalid rear weight");
        poses=new float[POSES.length][count*3];
        for(int p=0;p<POSES.length;p++){
            float[][] src=p==0?data.vertices:data.poses.get(POSES[p]);
            if(src==null||src.length!=count)throw new IllegalArgumentException("Missing mantle pose "+POSES[p]);
            for(int i=0;i<count;i++){
                if(src[i]==null||src[i].length!=3)throw new IllegalArgumentException("Bad vertex");
                for(int j=0;j<3;j++){
                    float v=src[i][j];
                    if(!Float.isFinite(v)||Math.abs(v)>128)throw new IllegalArgumentException("Bad vertex value");
                    poses[p][i*3+j]=v;
                }
            }
        }
        uv=new float[count*2];
        for(int i=0;i<count;i++){
            if(data.uv[i]==null||data.uv[i].length!=2)throw new IllegalArgumentException("Bad UV");
            for(int j=0;j<2;j++){
                float v=data.uv[i][j];
                if(!Float.isFinite(v)||v<0||v>1)throw new IllegalArgumentException("Bad UV value");
                uv[i*2+j]=v;
            }
        }
        indices=new int[data.faces.length*4];
        for(int i=0;i<data.faces.length;i++){
            int[] q=data.faces[i];
            if(q==null||q.length!=4)throw new IllegalArgumentException("Non-quad mantle face");
            for(int j=0;j<4;j++){
                int ix=q[j];
                if(ix<0||ix>=count)throw new IllegalArgumentException("Bad face index");
            }
            // BakedModelFactory mirrors the X coordinate, so reverse face order.
            indices[i*4]=q[0];indices[i*4+1]=q[3];indices[i*4+2]=q[2];indices[i*4+3]=q[1];
        }
        position=new float[count*3];normal=new float[count*3];
        update(ContinuousMantleMotion.Frame.REST);
    }

    public void update(ContinuousMantleMotion.Frame frame) {
        float[] a=poses[frame.poseA()],b=poses[frame.poseB()];
        float w=frame.fraction();
        for(int i=0;i<count;i++){
            int k=i*3;
            float x=a[k]+(b[k]-a[k])*w;
            float y=a[k+1]+(b[k+1]-a[k+1])*w;
            float z=a[k+2]+(b[k+2]-a[k+2])*w;
            // Continuous side/back hinge field. Each column pivots around its own
            // shoulder depth; both old slit edges are shared vertices. The front
            // opening and neckline remain fixed, and side angles blend gradually.
            if(rear[i]>0 && y<hingeY){
                float t=Math.max(0,Math.min(1,(hingeY-y)/21.65f));
                float angle=rear[i]*(frame.pitch()*(.91f+.09f*t)
                        +frame.ripple()*t*t*(float)Math.sin(frame.phase()-t*3.8+x*.12f));
                double rad=Math.toRadians(angle);
                float co=(float)Math.cos(rad),si=(float)Math.sin(rad);
                float down=hingeY-y,pivotZ=hingeDepth[i],depth=z-pivotZ;
                y=Math.max(1.35f,hingeY-down*co+depth*si);
                z=pivotZ+down*si+depth*co;
                // Side-to-side movement is a coherent offset, without changing cape width.
                x+=frame.side()*rear[i]*t*t*.12f;
            }
            position[k]=-x/16f; position[k+1]=y/16f; position[k+2]=z/16f;
        }
        Arrays.fill(normal,0);
        for(int q=0;q<indices.length;q+=4){
            int a0=indices[q],b0=indices[q+1],c0=indices[q+2],d0=indices[q+3];
            triangle(a0,b0,c0);triangle(a0,c0,d0);
        }
        for(int k=0;k<normal.length;k+=3){
            float x=normal[k],y=normal[k+1],z=normal[k+2];
            float len=(float)Math.sqrt(x*x+y*y+z*z);
            if(len>1e-12f){normal[k]=x/len;normal[k+1]=y/len;normal[k+2]=z/len;}
            else{normal[k]=0;normal[k+1]=1;normal[k+2]=0;}
        }
    }
    private void triangle(int a,int b,int c){
        int i=a*3,j=b*3,k=c*3;
        float ux=position[j]-position[i],uy=position[j+1]-position[i+1],uz=position[j+2]-position[i+2];
        float vx=position[k]-position[i],vy=position[k+1]-position[i+1],vz=position[k+2]-position[i+2];
        float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
        normal[i]+=nx;normal[i+1]+=ny;normal[i+2]+=nz;
        normal[j]+=nx;normal[j+1]+=ny;normal[j+2]+=nz;
        normal[k]+=nx;normal[k+1]+=ny;normal[k+2]+=nz;
    }
    public int vertexCount(){return count;}
    public float rearWeight(int i){return rear[i];}
    public int quadCount(){return indices.length/4;}
    public int emittedVertexCount(){return indices.length;}
    public int index(int i){return indices[i];}
    public float position(int i,int axis){return position[i*3+axis];}
    public float normal(int i,int axis){return normal[i*3+axis];}
    public float uv(int i,int axis){return uv[i*2+axis];}
}
