package com.nightfall.weapons.client;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Static resource, pre-expanded into native quad streams. No parsing in render(). */
public final class CatalystMesh {
    public static final int CORE=0, HOUSING=1, SEAL=2, SHARD_START=3, SHARD_COUNT=6, RUNES=9, GROUP_COUNT=10;
    private static final String RESOURCE="/assets/nightfall_weapons_test/meshes/catalyst.nfm";
    private static final int STRIDE=8;
    private final float[][] streams;

    private CatalystMesh(float[][] streams) { this.streams=streams; }
    private static final class Holder {
        static final CatalystMesh INSTANCE=load(RESOURCE,GROUP_COUNT);
    }
    public static CatalystMesh get() { return Holder.INSTANCE; }

    static CatalystMesh load(String resourcePath,int groupCount) {
        try(InputStream resource=CatalystMesh.class.getResourceAsStream(resourcePath)) {
            if(resource==null) throw new IOException("Missing "+resourcePath);
            try(DataInputStream in=new DataInputStream(new BufferedInputStream(resource))) {
                if(in.readInt()!=0x4e464d31 || in.readInt()!=groupCount) throw new IOException("Invalid Nightfall mesh");
                float[][] parts=new float[groupCount][];
                for(int group=0;group<parts.length;group++) {
                    int count=in.readInt();
                    if(count<=0 || count>18000 || count%4!=0) throw new IOException("Invalid vertex count");
                    float[] stream=new float[count*STRIDE];
                    for(int i=0;i<stream.length;i++) {
                        float v=in.readFloat();
                        if(!Float.isFinite(v)) throw new IOException("Invalid vertex");
                        stream[i]=v;
                    }
                    parts[group]=stream;
                }
                if(in.read()!=-1) throw new IOException("Unexpected trailing mesh data");
                return new CatalystMesh(parts);
            }
        } catch(IOException ex) {
            throw new IllegalStateException("Nightfall mesh failed validation: "+resourcePath,ex);
        }
    }
    public int vertices(int group){return streams[group].length/STRIDE;}
    /** All primitive information is cached. No per-vertex allocations. */
    public void emit(int group, PoseStack.Pose pose, VertexConsumer out, int light, int overlay) {
        emit(group,pose,out,light,overlay,1F,1F,1F);
    }
    public void emit(int group, PoseStack.Pose pose, VertexConsumer out, int light, int overlay,float red,float green,float blue) {
        float[] v=streams[group];
        Matrix4f m=pose.pose();
        Matrix3f n=pose.normal();
        // Cache matrix coefficients so a render does not create temporary vectors.
        final float m00=m.m00(), m01=m.m01(),m02=m.m02(),m10=m.m10(),m11=m.m11(),m12=m.m12(),
            m20=m.m20(),m21=m.m21(),m22=m.m22(),m30=m.m30(),m31=m.m31(),m32=m.m32();
        final float n00=n.m00(),n01=n.m01(),n02=n.m02(),n10=n.m10(),n11=n.m11(),n12=n.m12(),n20=n.m20(),n21=n.m21(),n22=n.m22();
        for(int i=0;i<v.length;i+=STRIDE) {
            final float x=v[i],y=v[i+1],z=v[i+2],nx=v[i+5],ny=v[i+6],nz=v[i+7];
            out.vertex(m00*x+m10*y+m20*z+m30,m01*x+m11*y+m21*z+m31,m02*x+m12*y+m22*z+m32,
                red,green,blue,1,v[i+3],v[i+4],overlay,light,
                n00*nx+n10*ny+n20*nz,n01*nx+n11*ny+n21*nz,n02*nx+n12*ny+n22*nz);
        }
    }
}
