package com.nightfall.regalia.client;

import java.util.*;

/** Deform a shared thin cloth surface once, then place the lining inward
 * along the animated surface normals. Prevents independent shell layers
 * from crossing and saves repeated per-vertex collision calculations. */
public final class DrapedMantleSurface {
    private record Key(int x,int y,int z){}
    public record MapGroup(int[] ids,float[] depth){}
    private final IdentityHashMap<WearableMesh.Group,MapGroup> groups=new IdentityHashMap<>();
    private final float[] rest,positions,normals;
    // Model pixels (16 = one block). Just enough separation to prevent the
    // two skins fighting for the same depth-buffer samples when bent.
    private static final float OUTER_OFFSET=.065f, LINING_OFFSET=.165f;
    private static final float AUTHORED_DEPTH=.20f;
    private final int[] triangles;
    private final DrapedMantlePhysics.Topology topology;
    public DrapedMantleSurface(WearableMesh.Mesh mesh){
        Map<Key,Integer> ids=new HashMap<>();List<Float> points=new ArrayList<>();
        List<Integer> tris=new ArrayList<>();
        for(var g:mesh.groups()){
            if(g.cloth()==null)continue;
            float[] a=g.cloth();int[] indices=new int[a.length/4];float[] depths=new float[indices.length];
            for(int j=0;j<indices.length;j++){
                float x=a[j*4],y=a[j*4+1],z=a[j*4+2];depths[j]=a[j*4+3];
                Key key=new Key(Math.round(x*1000),Math.round(y*1000),Math.round(z*1000));
                Integer id=ids.get(key);
                if(id==null){id=points.size()/3;ids.put(key,id);points.add(x);points.add(y);points.add(z);}
                indices[j]=id;
            }
            groups.put(g,new MapGroup(indices,depths));
            for(int j=0;j<indices.length;j+=4){
                if(depths[j]>.0001f||depths[j+1]>.0001f||depths[j+2]>.0001f||depths[j+3]>.0001f)continue;
                tris.add(indices[j]);tris.add(indices[j+1]);tris.add(indices[j+2]);
                tris.add(indices[j]);tris.add(indices[j+2]);tris.add(indices[j+3]);
            }
        }
        rest=new float[points.size()];for(int i=0;i<rest.length;i++)rest[i]=points.get(i);
        positions=new float[rest.length];normals=new float[rest.length];
        triangles=tris.stream().mapToInt(Integer::intValue).toArray();
        topology=new DrapedMantlePhysics.Topology(rest,triangles,mesh.groups().stream().anyMatch(g->g.slot()==WearableMesh.OUTER));
    }
    public MapGroup group(WearableMesh.Group g){return groups.get(g);}
    public int pointCount(){return rest.length/3;}
    public DrapedMantlePhysics.Topology topology(){return topology;}
    public DrapedMantlePhysics.State newState(){return new DrapedMantlePhysics.State(topology);}
    public float[] copyPositions(){return positions.clone();}
    public void prepare(DrapedMantlePhysics.State state,DrapedMantlePhysics.Sample sample){
        state.sample(sample,positions);
        updateNormals();
    }
    // Standalone static-pose validation and fallback for callers without a
    // persistent animation clock. Actual Minecraft rendering uses State.
    public void prepare(DrapedMantleMotion.Pose pose){
        for(int i=0;i<rest.length;i+=3)pose.deform(rest[i],rest[i+1],rest[i+2],positions,i);
        updateNormals();
    }
    private void updateNormals(){
        Arrays.fill(normals,0);
        // Average oriented area normals from all connected outer triangles.
        // Rim and lining faces cannot contribute opposite normals.
        for(int i=0;i<triangles.length;i+=3){
            int a=triangles[i]*3,b=triangles[i+1]*3,c=triangles[i+2]*3;
            float ux=positions[b]-positions[a],uy=positions[b+1]-positions[a+1],uz=positions[b+2]-positions[a+2];
            float vx=positions[c]-positions[a],vy=positions[c+1]-positions[a+1],vz=positions[c+2]-positions[a+2];
            float nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
            normals[a]+=nx;normals[a+1]+=ny;normals[a+2]+=nz;
            normals[b]+=nx;normals[b+1]+=ny;normals[b+2]+=nz;
            normals[c]+=nx;normals[c+1]+=ny;normals[c+2]+=nz;
        }
        for(int i=0;i<normals.length;i+=3){
            float nx=normals[i],ny=normals[i+1],nz=normals[i+2];
            float len=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            if(len<1e-5f){nx=rest[i];ny=rest[i+1]<0?-2:0;nz=rest[i+2];len=Math.max(.001f,(float)Math.sqrt(nx*nx+ny*ny+nz*nz));}
            normals[i]=nx/len;normals[i+1]=ny/len;normals[i+2]=nz/len;
        }
    }
    public void normal(MapGroup g,int vertex,float[] out,int off){
        int i=g.ids()[vertex]*3;
        float x=normals[i],y=normals[i+1],z=normals[i+2];
        // Winding identifies the two skins at authoring time, not dynamically
        // by a dot product against one deformed triangle. Tangent triangles
        // used to flip the vertex normal by 180 degrees as the cloth moved.
        if(g.depth()[vertex]>AUTHORED_DEPTH*.5f){x=-x;y=-y;z=-z;}
        out[off]=x;out[off+1]=y;out[off+2]=z;
    }
    public boolean smoothFace(MapGroup g,int vertex){
        float a=g.depth()[vertex];
        for(int j=1;j<4;j++)if(Math.abs(g.depth()[vertex+j]-a)>.001f)return false;
        return true;
    }
    public void vertex(MapGroup g,int vertex,float[] out,int off){
        int i=g.ids()[vertex]*3;
        // Keep the original centerline and simulation untouched. All rims use
        // the same interpolation so their vertices meet both skins exactly.
        float d=(OUTER_OFFSET+LINING_OFFSET)*(g.depth()[vertex]/AUTHORED_DEPTH)-OUTER_OFFSET;
        out[off]=positions[i]-normals[i]*d;
        out[off+1]=positions[i+1]-normals[i+1]*d;
        out[off+2]=positions[i+2]-normals[i+2]*d;
    }
}
