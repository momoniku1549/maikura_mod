package com.nightfall.weapons.gametest;

import com.nightfall.weapons.NightfallWeaponsTest;
import com.nightfall.weapons.combat.*;
import com.nightfall.weapons.light.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.*;

@GameTestHolder(NightfallWeaponsTest.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CatalystVisionGameTests {
    @GameTest(template="empty",batch="isolated_catalyst_vision",timeoutTicks=160)
    public static void visionWithoutLight(GameTestHelper h){
        var l=h.getLevel();var p=WeaponGameTests.player(h);
        for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<7;z++)
            h.setBlock(new BlockPos(x,y,z),x==0||x==4||y==0||y==4||z==0||z==6?Blocks.STONE:Blocks.AIR);
        var cat=new ItemStack(NightfallWeaponsTest.CATALYST.get());
        WeaponState.put(cat,WeaponState.CHARGE,3);
        WeaponState.put(cat,WeaponState.LAMP,14); // v0.25 stored data
        p.setItemInHand(InteractionHand.OFF_HAND,cat);
        Vec3 a=h.absoluteVec(new Vec3(2.5,1,2.5));
        p.setPos(a.x,a.y,a.z);
        var eye=BlockPos.containing(p.getX(),p.getEyeY(),p.getZ());
        var legacy=h.absolutePos(new BlockPos(1,1,1));
        h.runAfterDelay(25,()->{
            CatalystVision.update(p);
            var effect=p.getEffect(MobEffects.NIGHT_VISION);
            h.assertTrue(effect!=null&&effect.getDuration()>200&&!effect.isVisible(),"standard Night Vision without flashing particles");
            h.assertTrue(l.getBrightness(LightLayer.BLOCK,eye)==0,"the player does not emit block light");
            h.assertTrue(l.getBlockState(eye).isAir(),"no hidden lamp is placed");
            h.assertTrue(WeaponState.charge(cat)==3&&WeaponState.get(cat,WeaponState.LAMP)==0,"no charge consumption or stale lamp");
            var old=NightfallWeaponsTest.CATALYST_LIGHT.get().defaultBlockState().setValue(CatalystLightBlock.CAVE_AIR,true).setValue(CatalystLightBlock.LEVEL,14);
            l.setBlockAndUpdate(legacy,old);
            h.assertTrue(old.getLightEmission(l,legacy)==0,"legacy state emits zero light");
        });
        h.runAfterDelay(55,()->{
            h.assertTrue(l.getBlockState(legacy).is(Blocks.CAVE_AIR),"legacy block cleans itself");
            h.assertTrue(l.getBrightness(LightLayer.BLOCK,eye)==0,"still dark in world lightmap");
            var effect=p.getEffect(MobEffects.NIGHT_VISION);
            h.assertTrue(effect!=null,"vision still active");
            for(int i=0;i<80;i++)effect.tick(p,()->{});
            CatalystVision.update(p);
            h.assertTrue(p.getEffect(MobEffects.NIGHT_VISION).getDuration()>230,"refreshed before vanilla warning flicker");
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);CatalystVision.update(p);
            h.assertTrue(!p.hasEffect(MobEffects.NIGHT_VISION),"remove own vision when unequipped");
        });
        h.runAfterDelay(65,()->{
            // Existing potion remains intact even if held then unequipped.
            var potion=new MobEffectInstance(MobEffects.NIGHT_VISION,1200);
            p.addEffect(potion);p.setItemInHand(InteractionHand.OFF_HAND,cat);CatalystVision.update(p);
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);CatalystVision.update(p);
            h.assertTrue(p.getEffect(MobEffects.NIGHT_VISION)==potion&&potion.getDuration()>1000,"preserve existing potion");
            p.removeEffect(MobEffects.NIGHT_VISION);
            // A potion applied after the catalyst's effect must also survive.
            p.setItemInHand(InteractionHand.OFF_HAND,cat);CatalystVision.update(p);
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,900));
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);CatalystVision.update(p);
            h.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION)&&p.getEffect(MobEffects.NIGHT_VISION).getDuration()>800,"preserve external merged potion");
            p.removeEffect(MobEffects.NIGHT_VISION);
            p.setItemInHand(InteractionHand.OFF_HAND,cat);CatalystVision.update(p);
            WeaponState.putTime(cat,WeaponState.BROKEN_END,CombatLogic.now(p)+400);
            CatalystVision.update(p);
            h.assertTrue(!p.hasEffect(MobEffects.NIGHT_VISION),"broken device no longer grants vision");
            WeaponState.putTime(cat,WeaponState.BROKEN_END,0);
            WeaponState.putTime(cat,WeaponState.ULT_END,CombatLogic.now(p)+400);
            WeaponState.put(cat,WeaponState.FIN_PHASE,WeaponState.FIN_READY);
            h.assertTrue(!CatalystVision.eligible(cat,CombatLogic.now(p)),"condensed dagger is not vision source");
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);CatalystVision.update(p);
            WeaponState.putTime(cat,WeaponState.ULT_END,0);
            WeaponState.put(cat,WeaponState.FIN_PHASE,0);
            p.setItemInHand(InteractionHand.OFF_HAND,cat);CatalystVision.update(p);
            h.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION),"darkness reactivates vision after repair");
            // A vanilla light block is only a brightness input for this test, not a mod source.
            l.setBlockAndUpdate(eye,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,9));
        });
        h.runAfterDelay(78,()->{
            h.assertTrue(l.getMaxLocalRawBrightness(eye)==9,"actual raw brightness 9");
            CatalystVision.update(p);
            h.assertTrue(!p.hasEffect(MobEffects.NIGHT_VISION),"bright surroundings end the mod vision while still held");
            l.setBlockAndUpdate(eye,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,8));
        });
        h.runAfterDelay(91,()->{
            h.assertTrue(l.getMaxLocalRawBrightness(eye)==8,"actual raw brightness 8");
            CatalystVision.update(p);
            h.assertTrue(!p.hasEffect(MobEffects.NIGHT_VISION),"level 8 retains inactive state");
            l.setBlockAndUpdate(eye,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,7));
        });
        h.runAfterDelay(104,()->{
            h.assertTrue(l.getMaxLocalRawBrightness(eye)==7,"actual raw brightness 7");
            CatalystVision.update(p);
            h.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION),"level 7 activates night vision");
            l.setBlockAndUpdate(eye,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,8));
        });
        h.runAfterDelay(117,()->{
            h.assertTrue(l.getMaxLocalRawBrightness(eye)==8,"actual raw brightness 8 again");
            CatalystVision.update(p);
            h.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION),"level 8 retains active state");
            l.setBlockAndUpdate(eye,Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,9));
        });
        h.runAfterDelay(130,()->{
            CatalystVision.update(p);
            h.assertTrue(!p.hasEffect(MobEffects.NIGHT_VISION),"level 9 deactivates again");
            var independent=new MobEffectInstance(MobEffects.NIGHT_VISION,1200);
            p.addEffect(independent);CatalystVision.update(p);
            h.assertTrue(p.getEffect(MobEffects.NIGHT_VISION)==independent,"bright surroundings do not remove a real potion");
            h.assertTrue(WeaponState.charge(cat)==3,"brightness switching never consumes charge");
            p.removeEffect(MobEffects.NIGHT_VISION);
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);CatalystVision.update(p);
            l.setBlockAndUpdate(eye,Blocks.AIR.defaultBlockState());
            h.succeed();
        });
    }
}
