package com.nightfall.regalia.client;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Compact, validated original geometry; parsed once rather than per entity or frame. */
@Mod.EventBusSubscriber(modid="nightfall",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class WearableMesh {
    public static final int HEAD=0,CHEST=1,LEGS=2,FEET=3,OUTER=4;
    public static final int BODY=0,HEAD_BONE=1,RIGHT_ARM=2,LEFT_ARM=3,RIGHT_LEG=4,LEFT_LEG=5;
    public static final int DRAPE=1,CAPE=2,COLLAR=4,SHORT_TAIL=8,MANTLE_CLOTH=16,MANTLE_TRIM=32;
    public record Group(String name,int limb,int slot,int flags,float[] vertices,float[] cloth) {}
    public record Mesh(List<Group> groups) {}
    public static final ResourceLocation COMMANDER_TEXTURE=new ResourceLocation("nightfall","textures/armor/commander.png");
    public static final ResourceLocation OVERCOAT_TEXTURE=new ResourceLocation("nightfall","textures/armor/dusk_overcoat.png");
    private static final Mesh EMPTY=new Mesh(List.of());
    private static volatile Mesh commander,coat;
    private WearableMesh(){}
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent e){
        e.registerReloadListener((ResourceManagerReloadListener)manager->{commander=null;coat=null;});
    }
    public static Mesh get(boolean overcoat){
        Mesh mesh=overcoat?coat:commander;
        if(mesh!=null)return mesh;
        String path=overcoat?"dusk_overcoat":"commander";
        try(InputStream in=Minecraft.getInstance().getResourceManager().getResource(new ResourceLocation("nightfall","mesh/"+path+".nfw")).orElseThrow().open()){
            mesh=load(in);
        }catch(Exception ex){
            LogUtils.getLogger().error("Nightfall: failed loading wearable mesh {}",path,ex);
            mesh=EMPTY;
        }
        if(overcoat)coat=mesh;else commander=mesh;
        return mesh;
    }
    /** Also used by the standalone validation test. Input positions in vanilla model pixels. */
    public static Mesh load(InputStream stream) throws IOException{
        DataInputStream in=new DataInputStream(new BufferedInputStream(stream));
        int magic=in.readInt();
        boolean version2=magic==0x4e465732;
        if(magic!=0x4e465731&&!version2)throw new IOException("Unexpected NFW version");
        int count=in.readInt();
        if(count<1||count>128)throw new IOException("Invalid group count");
        var result=new ArrayList<Group>(count);
        int total=0;
        for(int i=0;i<count;i++){
            int len=in.readUnsignedShort();
            if(len<1||len>128)throw new IOException("Invalid name");
            byte[] name=in.readNBytes(len);
            if(name.length!=len)throw new EOFException();
            int limb=in.readUnsignedByte(),slot=in.readUnsignedByte(),flags=in.readUnsignedByte(),quads=in.readInt();
            if(limb>LEFT_LEG||slot>OUTER||(flags&~63)!=0||quads<1||quads>4096||(total+=quads)>10000)
                throw new IOException("Invalid wearable group");
            float[] v=new float[quads*20];
            float[] cloth=version2&&(flags&MANTLE_CLOTH)!=0?new float[quads*16]:null;
            if((flags&MANTLE_CLOTH)!=0&&cloth==null)throw new IOException("missing cloth anchors");
            for(int j=0,c=0;j<v.length;){
                for(int k=0;k<5;k++,j++){
                    v[j]=in.readFloat();
                    if(!Float.isFinite(v[j])||(k>=3?(v[j]<0||v[j]>1):Math.abs(v[j])>64))
                        throw new IOException("Invalid wearable vertex");
                }
                if(cloth!=null)for(int k=0;k<4;k++,c++){
                    cloth[c]=in.readFloat();
                    if(!Float.isFinite(cloth[c])||Math.abs(cloth[c])>64||(k==3&&(cloth[c]<0||cloth[c]>.6f)))
                        throw new IOException("Invalid cloth anchor");
                }
            }
            result.add(new Group(new String(name,StandardCharsets.US_ASCII),limb,slot,flags,v,cloth));
        }
        if(in.read()!=-1)throw new IOException("Trailing wearable data");
        return new Mesh(List.copyOf(result));
    }
}
