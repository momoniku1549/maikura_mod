package com.nightfall.regalia.gametest;

import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.enchantment.MantleEnchantments;
import com.nightfall.regalia.mantle.*;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NightfallRegalia.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MantleEnchantmentGameTests {
    @GameTest(template="empty")
    public static void registryAndAnvil(GameTestHelper h){
        var mantle=new ItemStack(NightfallRegalia.MANTLE.get());
        var chest=new ItemStack(Items.IRON_CHESTPLATE);
        var sword=new ItemStack(Items.IRON_SWORD);
        var enchants=List.of(MantleEnchantments.SHADOWSTEP.get(),MantleEnchantments.AFTERIMAGE.get(),MantleEnchantments.PHANTOM.get(),MantleEnchantments.AMBUSH.get());
        for(var e:enchants){
            h.assertTrue(e.getMaxLevel()==3&&e.canEnchant(mantle)&&e.canApplyAtEnchantingTable(mantle),"mantle-only levels/table");
            h.assertTrue(!e.canEnchant(chest)&&!e.canEnchant(sword),"reject other gear");
            h.assertTrue(e.isCompatibleWith(Enchantments.MENDING)&&e.isCompatibleWith(Enchantments.ALL_DAMAGE_PROTECTION),"compatible vanilla enchants");
            for(var other:enchants)if(other!=e)h.assertTrue(e.isCompatibleWith(other),"all four compatible");
            h.assertTrue(EnchantmentHelper.getAvailableEnchantmentResults(30,mantle,false).stream().anyMatch(v->v.enchantment==e),"real enchanting table list includes enchant");
            h.assertTrue(EnchantmentHelper.getAvailableEnchantmentResults(30,chest,false).stream().noneMatch(v->v.enchantment==e),"normal armor table excludes enchant");
            var p=h.makeMockSurvivalPlayer();
            var book=EnchantedBookItem.createForEnchantment(new EnchantmentInstance(e,3));
            var anvil=new AnvilMenu(0,p.getInventory());
            anvil.getSlot(0).set(mantle.copy());anvil.getSlot(1).set(book.copy());anvil.createResult();
            h.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(e,anvil.getSlot(2).getItem())==3,"real anvil applies book");
            anvil.getSlot(0).set(chest.copy());anvil.createResult();
            h.assertTrue(anvil.getSlot(2).getItem().isEmpty(),"real anvil rejects normal armor");
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void afterimageAndPhantomState(GameTestHelper h){
        for(int level=1;level<=3;level++){
            var s=new ShroudState();
            for(int i=0;i<20;i++)s.tick(true,7,level);
            h.assertTrue(s.active(),"shroud active");
            for(int i=0;i<40*level;i++)h.assertTrue(s.tick(true,9,level),"exact afterimage duration");
            h.assertTrue(!s.tick(true,9,level),"expires in bright light");
            s=new ShroudState();
            for(int i=0;i<20;i++)s.tick(true,0,level);
            h.assertTrue(s.tryPhantom(level)&&s.active(),"first projectile negated without breaking shroud");
            h.assertTrue(!s.tryPhantom(level),"cooldown");
            int duration=20*(13-3*level);
            for(int i=0;i<duration-1;i++)s.tick(true,0,level);
            h.assertTrue(!s.tryPhantom(level),"cannot trigger before exact cooldown");
            s.tick(true,0,level);
            h.assertTrue(s.tryPhantom(level),"cooldown expired");
            s.breakShroud();h.assertTrue(!s.tryPhantom(level),"no immunity outside shroud");
        }
        h.succeed();
    }
    private static FakePlayer player(GameTestHelper h,int level){
        var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"nightfall-test"));
        var item=new ItemStack(NightfallRegalia.MANTLE.get());
        for(var e:List.of(MantleEnchantments.SHADOWSTEP.get(),MantleEnchantments.AFTERIMAGE.get(),MantleEnchantments.PHANTOM.get(),MantleEnchantments.AMBUSH.get()))item.enchant(e,level);
        MantleEquipment.set(p,item);
        for(int i=0;i<20;i++)MantleEvents.state(p).tick(true,0,level);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,8,0,true,false,true));
        return p;
    }
    @GameTest(template="empty")
    public static void combatAndSpeed(GameTestHelper h){
        var level=h.getLevel();
        var primary=EntityType.ZOMBIE.create(level);
        var second=EntityType.ZOMBIE.create(level);
        for(int rank=1;rank<=3;rank++){
            var p=player(h,rank);
            double base=p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            MantleEvents.applyShadowstep(p);
            h.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)/base-(1+.1*rank))<.0001,"shadowstep exact multiplier");
            var arrow=new Arrow(level,primary);
            var arrowDamage=level.damageSources().arrow(arrow,primary);
            var phantom=new LivingAttackEvent(p,arrowDamage,6);
            MinecraftForge.EVENT_BUS.post(phantom);
            h.assertTrue(phantom.isCanceled()&&MantleEvents.state(p).active(),"arrow canceled while shrouded");
            var secondArrow=new LivingAttackEvent(p,arrowDamage,6);
            MinecraftForge.EVENT_BUS.post(secondArrow);
            h.assertTrue(!secondArrow.isCanceled(),"phantom cooldown permits second arrow");
            var melee=new LivingAttackEvent(p,level.damageSources().mobAttack(primary),6);
            MinecraftForge.EVENT_BUS.post(melee);
            h.assertTrue(!melee.isCanceled(),"no melee immunity");
            // The real Forge event order: pre-attack before LivingHurtEvent.
            MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(p,primary));
            h.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)-base)<.0001,"speed removed at attack");
            h.assertTrue(!MantleEvents.state(p).active(),"melee attack disrupts shroud");
            var hit=new LivingHurtEvent(primary,level.damageSources().playerAttack(p),10);
            MinecraftForge.EVENT_BUS.post(hit);
            h.assertTrue(Math.abs(hit.getAmount()-(10*(1+(5+15*rank)/100f)))<.001,"first hit receives exact bonus");
            var sweep=new LivingHurtEvent(second,level.damageSources().playerAttack(p),10);
            MinecraftForge.EVENT_BUS.post(sweep);
            h.assertTrue(sweep.getAmount()==10,"sweep and subsequent hits have no bonus");
            var repeat=new LivingHurtEvent(primary,level.damageSources().playerAttack(p),10);
            MinecraftForge.EVENT_BUS.post(repeat);
            h.assertTrue(repeat.getAmount()==10,"token consumed");
            // A potion by itself does not re-enable the opening strike.
            MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(p,primary));
            var potionOnly=new LivingHurtEvent(primary,level.damageSources().playerAttack(p),10);
            MinecraftForge.EVENT_BUS.post(potionOnly);
            h.assertTrue(potionOnly.getAmount()==10,"unrelated invisibility not enough");
            var ranged=player(h,rank);
            var ownArrow=new Arrow(level,ranged);
            var rangedHit=new LivingHurtEvent(primary,level.damageSources().arrow(ownArrow,ranged),10);
            MinecraftForge.EVENT_BUS.post(rangedHit);
            h.assertTrue(Math.abs(rangedHit.getAmount()-(10*(1+(5+15*rank)/100f)))<.001,"projectile opening hit");
            var rangedAgain=new LivingHurtEvent(primary,level.damageSources().arrow(ownArrow,ranged),10);
            MinecraftForge.EVENT_BUS.post(rangedAgain);
            h.assertTrue(rangedAgain.getAmount()==10,"projectile combo cannot repeat");
        }
        h.succeed();
    }
}
