package com.nightfall.regalia.gametest;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.mantle.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NightfallRegalia.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OuterArmorGameTests {
    @GameTest(template="empty")
    public static void fifthSlot(GameTestHelper helper){
        Player p=helper.makeMockSurvivalPlayer();
        int slot=MantleEquipment.menuSlot(p);
        helper.assertTrue(slot==46,"vanilla 46 slots retained, outer slot appended");
        helper.assertTrue(p.inventoryMenu.slots.get(slot) instanceof MantleSlot,"actual outer Slot class");
        p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
        p.getInventory().setItem(9,new ItemStack(NightfallRegalia.MANTLE.get()));
        helper.assertTrue(!p.inventoryMenu.quickMoveStack(p,9).isEmpty(),"shift-click equipped mantle");
        helper.assertTrue(MantleEquipment.accepts(MantleEquipment.get(p)),"mantle in fifth slot");
        helper.assertTrue(p.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE),"chest armor retained");
        helper.assertTrue(p.getInventory().getItem(9).isEmpty(),"no duplicate source item");
        helper.assertTrue(!p.inventoryMenu.slots.get(slot).mayPlace(new ItemStack(Items.DIAMOND)),"invalid item rejected");
        helper.assertTrue(!p.inventoryMenu.slots.get(6).mayPlace(new ItemStack(NightfallRegalia.MANTLE.get())),"cannot equip mantle in vanilla chest slot");
        MantleEquipment.get(p).setDamageValue(17);
        CompoundTag saved=new CompoundTag();p.addAdditionalSaveData(saved);
        MantleEquipment.set(p,ItemStack.EMPTY);p.readAdditionalSaveData(saved);
        helper.assertTrue(MantleEquipment.get(p).getDamageValue()==17,"saved item and damage restored");
        MantleEquipment.get(p).enchant(Enchantments.BINDING_CURSE,1);
        helper.assertTrue(!p.inventoryMenu.slots.get(slot).mayPickup(p),"binding curse");
        helper.assertTrue(p.inventoryMenu.quickMoveStack(p,slot).isEmpty(),"binding blocks shift removal");
        MantleEquipment.set(p,new ItemStack(NightfallRegalia.MANTLE.get()));
        helper.assertTrue(!p.inventoryMenu.quickMoveStack(p,slot).isEmpty(),"shift-click removed mantle");
        helper.assertTrue(MantleEquipment.get(p).isEmpty(),"no duplicate equipped item");
        helper.succeed();
    }
    @GameTest(template="empty")
    public static void durabilityProtectionAndDrop(GameTestHelper helper) throws Exception{
        var level=helper.getLevel();
        var p=new net.minecraft.server.level.ServerPlayer(level.getServer(),level,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"mantle-test"));
        MantleEquipment.set(p,new ItemStack(NightfallRegalia.MANTLE.get()));
        MantleEvents.applyArmor(p);
        helper.assertTrue(Math.abs(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)-3)<.001,"outer armor attribute");
        ItemStack outer=MantleEquipment.get(p);
        outer.enchant(Enchantments.ALL_DAMAGE_PROTECTION,4);
        // Invoke the actual vanilla protection calculation on the transformed class.
        java.lang.reflect.Method protection=null;
        for(String name:new String[]{"getDamageAfterMagicAbsorb","m_6515_"})try{
            protection=net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod(name,net.minecraft.world.damagesource.DamageSource.class,float.class);break;
        }catch(NoSuchMethodException ignored){}
        if(protection==null)throw new IllegalStateException("Protection method missing");
        protection.setAccessible(true);
        float damage=(float)protection.invoke(p,p.damageSources().cactus(),10f);
        helper.assertTrue(Math.abs(damage-8.4f)<.01f,"Protection IV applied through vanilla aggregate");
        outer.enchant(Enchantments.MENDING,1);
        outer.setDamageValue(8);
        var orb=new net.minecraft.world.entity.ExperienceOrb(level,0,0,0,5);
        java.lang.reflect.Method mending=null;
        for(String name:new String[]{"repairPlayerItems","m_147092_"})try{
            mending=net.minecraft.world.entity.ExperienceOrb.class.getDeclaredMethod(name,Player.class,int.class);break;
        }catch(NoSuchMethodException ignored){}
        if(mending==null)throw new IllegalStateException("XP repair method missing");
        mending.setAccessible(true);
        int remaining=(int)mending.invoke(orb,p,5);
        helper.assertTrue(outer.getDamageValue()==0&&remaining==1,"Mending uses actual XP orb repair and consumes XP");
        var drops=new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        var event=new net.minecraftforge.event.entity.living.LivingDropsEvent(p,p.damageSources().cactus(),drops,0,true);
        MantleEvents.drops(event);
        helper.assertTrue(drops.size()==1&&MantleEquipment.accepts(drops.get(0).getItem())&&MantleEquipment.get(p).isEmpty(),"outer armor death drop exactly once");
        MantleEvents.applyArmor(p);
        helper.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)==0,"armor bonus removed");
        helper.succeed();
    }
    @GameTest(template="empty")
    public static void creativeSlotPosition(GameTestHelper helper){
        Player player=helper.makeMockSurvivalPlayer();
        var original=player.inventoryMenu.slots.get(MantleEquipment.menuSlot(player));
        // Creative's wrapper retains this container while supplying independent coordinates.
        var wrapper=new net.minecraft.world.inventory.Slot(original.container,46,27,112);
        helper.assertTrue(SlotPosition.move(wrapper,MantleSlotLayout.CREATIVE_X,MantleSlotLayout.CREATIVE_Y),"creative slot coordinates moved without a Mixin constructor hook");
        helper.assertTrue(wrapper.x==MantleSlotLayout.CREATIVE_X&&wrapper.y==MantleSlotLayout.CREATIVE_Y,"actual Slot coordinates reflect change");
        helper.assertTrue(original.x==MantleSlotLayout.SURVIVAL_X&&original.y==MantleSlotLayout.SURVIVAL_Y,"survival slot unaffected");
        helper.assertTrue(SlotPosition.move(wrapper,MantleSlotLayout.CREATIVE_X,MantleSlotLayout.CREATIVE_Y),"repeat frame does not move slot again");
        helper.succeed();
    }
    @GameTest(template="empty")
    public static void shroud(GameTestHelper helper){
        ShroudState s=new ShroudState();
        for(int i=0;i<19;i++)helper.assertTrue(!s.tick(true,7),"delayed onset");
        helper.assertTrue(s.tick(true,7),"activates at 20 dark ticks");
        helper.assertTrue(s.tick(true,8),"light-level hysteresis");
        helper.assertTrue(!s.tick(true,9),"bright light breaks");
        for(int i=0;i<59;i++)helper.assertTrue(!s.tick(true,0),"cooldown");
        for(int i=0;i<19;i++)helper.assertTrue(!s.tick(true,0),"second onset delay");
        helper.assertTrue(s.tick(true,0),"reactivates");
        s.breakShroud();helper.assertTrue(!s.active(),"attacking terminates shroud");
        helper.assertTrue(!s.tick(false,0),"unequipped");
        helper.succeed();
    }
}
