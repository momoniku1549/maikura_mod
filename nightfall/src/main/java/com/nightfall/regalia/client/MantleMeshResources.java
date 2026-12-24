package com.nightfall.regalia.client;

import com.mojang.logging.LogUtils;
import com.nightfall.regalia.NightfallRegalia;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod.EventBusSubscriber(modid=NightfallRegalia.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class MantleMeshResources {
    private static final Logger LOGGER=LogUtils.getLogger();
    private static final ResourceLocation ID=new ResourceLocation(NightfallRegalia.MOD_ID,"mesh/continuous_hooded_mantle.json");
    private static final ResourceLocation HOOD_ID=new ResourceLocation(NightfallRegalia.MOD_ID,"mesh/hood_mesh.json");
    private static volatile HoodMesh hood;
    private static volatile boolean hoodFailed;
    private static volatile ContinuousMantleMesh mesh;
    private static volatile boolean failed;
    private MantleMeshResources(){}
    @SubscribeEvent
    public static void registerReload(RegisterClientReloadListenersEvent e){
        e.registerReloadListener((ResourceManagerReloadListener) manager -> {mesh=null;failed=false;hood=null;hoodFailed=false;});
    }
    public static HoodMesh getHood(){
        if(hood!=null||hoodFailed)return hood;
        try(Reader reader=Minecraft.getInstance().getResourceManager().getResource(HOOD_ID).orElseThrow().openAsReader()){
            hood=HoodMesh.load(reader);
        }catch(Exception invalid){
            LOGGER.warn("Nightfall hood mesh override could not be loaded; trying bundled model",invalid);
            try(InputStream stream=MantleMeshResources.class.getResourceAsStream("/assets/nightfall/mesh/hood_mesh.json")){
                if(stream==null)throw new IllegalStateException("Bundled hood missing");
                hood=HoodMesh.load(new InputStreamReader(stream,StandardCharsets.UTF_8));
            }catch(Exception missing){
                hoodFailed=true;LOGGER.error("Nightfall hood missing or invalid",missing);
            }
        }
        return hood;
    }
    public static ContinuousMantleMesh get(){
        if(mesh!=null||failed)return mesh;
        try(Reader reader=Minecraft.getInstance().getResourceManager().getResource(ID).orElseThrow().openAsReader()){
            mesh=ContinuousMantleMesh.load(reader);
        }catch(Exception invalid){
            LOGGER.warn("Nightfall mantle mesh override could not be loaded; trying bundled model",invalid);
            try(InputStream stream=MantleMeshResources.class.getResourceAsStream("/assets/nightfall/mesh/continuous_hooded_mantle.json")){
                if(stream==null)throw new IllegalStateException("Bundled model missing");
                mesh=ContinuousMantleMesh.load(new InputStreamReader(stream,StandardCharsets.UTF_8));
            }catch(Exception missing){
                failed=true;LOGGER.error("Nightfall mantle mesh missing or invalid",missing);
            }
        }
        return mesh;
    }
}
