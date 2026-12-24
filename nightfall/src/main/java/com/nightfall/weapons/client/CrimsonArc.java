package com.nightfall.weapons.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightfall.weapons.combat.BloodTrail;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import java.lang.reflect.Method;

/** Tint the native texture after its low-rank grey override. Keep the original
 * lifetime, UVs, alpha gradient, geometry and light passes. */
public final class CrimsonArc extends VertexConsumerWrapper {
    public CrimsonArc(VertexConsumer parent){super(parent);}
    private record Lookup(Method color,Method shooter){}
    private static final ClassValue<Lookup> ACCESS=new ClassValue<>(){
        protected Lookup computeValue(Class<?> type){
            try{return new Lookup(type.getMethod("getColor"),type.getMethod("getShooter"));}
            catch(ReflectiveOperationException e){return new Lookup(null,null);}
        }
    };
    public static boolean applies(Object slash){
        Lookup methods=ACCESS.get(slash.getClass());
        if(methods.color()==null)return false;
        try{
            int color=(Integer)methods.color().invoke(slash);
            if(color==BloodTrail.SLASH_MARKER)return true;
            return methods.shooter().invoke(slash) instanceof LivingEntity owner &&
                BloodTrail.crimson(owner.getMainHandItem());
        }catch(ReflectiveOperationException e){return false;}
    }
    public static MultiBufferSource wrap(MultiBufferSource source){
        return layer -> new CrimsonArc(source.getBuffer(layer));
    }
    @Override public VertexConsumer color(int r,int g,int b,int a){
        int light=Math.max(r,Math.max(g,b));
        int red=Math.min(225,100+light/2);
        parent.color(red,red/35,red/7,a);
        return this;
    }
}
