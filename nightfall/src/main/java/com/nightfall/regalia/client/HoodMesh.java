package com.nightfall.regalia.client;

import com.google.gson.Gson;
import java.io.Reader;
import java.util.Arrays;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Continuous hood and a skinned collar spanning the head and body bone spaces. */
public final class HoodMesh {
    private static final class Raw {
        String format; float[][] vertices,uv; int[][] faces; float[] headWeights;
    }
    private final float[][] rest, vertices, uv, normals;
    private final float[] headWeights;
    private final int[] indices;
    public static HoodMesh load(Reader in) {
        return new HoodMesh(new Gson().fromJson(in,Raw.class));
    }
    private HoodMesh(Raw r) {
        if(r==null||! ("nightfall_hood_v1".equals(r.format)||"nightfall_hood_v2".equals(r.format))||r.vertices==null||r.vertices.length<4
                ||r.vertices.length>8000||r.uv==null||r.uv.length!=r.vertices.length
                ||r.faces==null||r.faces.length<1||r.faces.length>8000)
            throw new IllegalArgumentException("Invalid hood mesh");
        rest=new float[r.vertices.length][3];vertices=new float[r.vertices.length][3]; normals=new float[r.vertices.length][3];
        if("nightfall_hood_v2".equals(r.format)&&(r.headWeights==null||r.headWeights.length!=r.vertices.length))
            throw new IllegalArgumentException("Missing collar weights");
        headWeights=r.headWeights==null?new float[vertices.length]:r.headWeights.clone();
        if(r.headWeights==null)Arrays.fill(headWeights,1);
        if(headWeights.length!=vertices.length)throw new IllegalArgumentException("Bad collar weights");
        for(float w:headWeights)if(!Float.isFinite(w)||w<0||w>1)throw new IllegalArgumentException("Bad collar weight");
        uv=new float[r.vertices.length][2];
        for(int i=0;i<vertices.length;i++){
            if(r.vertices[i]==null||r.vertices[i].length!=3||r.uv[i]==null||r.uv[i].length!=2)
                throw new IllegalArgumentException("Invalid hood vertex");
            for(int a=0;a<3;a++){
                float f=r.vertices[i][a];
                if(!Float.isFinite(f)||Math.abs(f)>64)throw new IllegalArgumentException("Invalid hood coordinate");
                rest[i][a]=f/16*(a==0?-1:1); // same Gecko coordinate conversion as mantle
            }
            for(int a=0;a<2;a++){
                float f=r.uv[i][a];
                if(!Float.isFinite(f)||f<0||f>1)throw new IllegalArgumentException("Invalid hood UV");
                uv[i][a]=f;
            }
        }
        indices=new int[r.faces.length*4];
        for(int i=0;i<r.faces.length;i++){
            int[] q=r.faces[i];
            if(q==null||q.length!=4)throw new IllegalArgumentException("Invalid hood quad");
            for(int v:q)if(v<0||v>=vertices.length)throw new IllegalArgumentException("Invalid hood index");
            indices[4*i]=q[0];indices[4*i+1]=q[3];indices[4*i+2]=q[2];indices[4*i+3]=q[1];
        }
        update(new Matrix4f());
    }
    /** The head-to-body transform is obtained from the exact Gecko bone matrices. */
    public void update(Matrix4f headToBody){
        Vector3f transformed=new Vector3f();
        for(int i=0;i<vertices.length;i++){
            float[] v=rest[i],p=vertices[i];float w=headWeights[i];
            transformed.set(v[0],v[1],v[2]);headToBody.transformPosition(transformed);
            p[0]=v[0]+(transformed.x-v[0])*w;p[1]=v[1]+(transformed.y-v[1])*w;p[2]=v[2]+(transformed.z-v[2])*w;
            Arrays.fill(normals[i],0);
        }
        for(int j=0;j<indices.length;j+=4){
            triangle(indices[j],indices[j+1],indices[j+2]);
            triangle(indices[j],indices[j+2],indices[j+3]);
        }
        for(float[] n:normals){
            float len=(float)Math.sqrt(n[0]*n[0]+n[1]*n[1]+n[2]*n[2]);
            if(!(len>1e-8f)){n[0]=0;n[1]=1;n[2]=0;continue;}
            for(int a=0;a<3;a++)n[a]/=len;
        }
    }
    private void triangle(int i,int j,int k){
        float[] a=vertices[i],b=vertices[j],c=vertices[k];
        float x=b[0]-a[0],y=b[1]-a[1],z=b[2]-a[2];
        float xx=c[0]-a[0],yy=c[1]-a[1],zz=c[2]-a[2];
        float nx=y*zz-z*yy,ny=z*xx-x*zz,nz=x*yy-y*xx;
        for(int v:new int[]{i,j,k}){normals[v][0]+=nx;normals[v][1]+=ny;normals[v][2]+=nz;}
    }
    public int vertexCount(){return vertices.length;}
    public float headWeight(int v){return headWeights[v];}
    public float restPosition(int v,int axis){return rest[v][axis];}
    public int emittedVertexCount(){return indices.length;}
    public int index(int i){return indices[i];}
    public float position(int v,int a){return vertices[v][a];}
    public float normal(int v,int a){return normals[v][a];}
    public float uv(int v,int a){return uv[v][a];}
}
