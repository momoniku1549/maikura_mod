package com.nightfall.regalia.gametest;
import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.enchantment.MantleEnchantments;
import com.nightfall.regalia.item.MantleArmorItem;
import com.nightfall.regalia.mantle.*;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
@GameTestHolder(NightfallRegalia.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WearableGameTests{
    @GameTest(template="empty")
    public static void commanderSlots(GameTestHelper h){
        var p=h.makeMockSurvivalPlayer();
        var items=List.of(NightfallRegalia.COMMANDER_CAP.get(),NightfallRegalia.COMMANDER_JACKET.get(),
                NightfallRegalia.COMMANDER_TROUSERS.get(),NightfallRegalia.COMMANDER_BOOTS.get());
        var slots=List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET);
        int[] defense={1,3,2,1};
        for(int i=0;i<items.size();i++){
            var stack=new ItemStack(items.get(i));var slot=slots.get(i);
            h.assertTrue(items.get(i) instanceof ArmorItem a&&a.getEquipmentSlot()==slot&&a.getDefense()==defense[i],"commander armor slot and trial stats");
            h.assertTrue(!MantleEquipment.accepts(stack),"commander not accepted by outer slot");
            p.getInventory().setItem(9+i,stack);
            h.assertTrue(!p.inventoryMenu.quickMoveStack(p,9+i).isEmpty(),"shift equip commander");
            h.assertTrue(p.getItemBySlot(slot).is(items.get(i)),"correct vanilla slot");
        }
        h.assertTrue(MantleEquipment.get(p).isEmpty(),"outer slot remains independent");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void retiredCoatMigration(GameTestHelper h){
        var player=h.makeMockSurvivalPlayer();
        var old=new CompoundTag();
        old.putString("id","nightfall:dusk_overcoat");old.putByte("Count",(byte)1);
        old.put("tag",new CompoundTag());
        old.getCompound("tag").putInt("NightfallCoatUpgrade",5);
        var data=new CompoundTag();
        player.addAdditionalSaveData(data);
        data.put(MantleEquipment.SAVE_KEY,old);
        player.readAdditionalSaveData(data);
        h.assertTrue(MantleEquipment.get(player).isEmpty(),"retired equipped coat discarded");
        for(var id:List.of("dusk_overcoat","coat_upgrade_1","coat_upgrade_2","coat_upgrade_3","coat_upgrade_4","coat_upgrade_5")){
            var key=new net.minecraft.resources.ResourceLocation("nightfall",id);
            h.assertTrue(RetiredCoatMappings.retired(key),"migration filter recognizes exact retired ID");
            h.assertTrue(!net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(key),"no registered retired item");
            h.assertTrue(h.getLevel().getRecipeManager().byKey(key).isEmpty(),"no retired recipe");
        }
        h.assertTrue(!RetiredCoatMappings.retired(new net.minecraft.resources.ResourceLocation("nightfall","regalia_coat"))
            &&!RetiredCoatMappings.retired(new net.minecraft.resources.ResourceLocation("othermod","dusk_overcoat")),"no unrelated ID suppression");
        var mantle=new ItemStack(NightfallRegalia.MANTLE.get());
        player.setItemSlot(EquipmentSlot.CHEST,new ItemStack(NightfallRegalia.COMMANDER_JACKET.get()));
        MantleEquipment.set(player,mantle);MantleEquipment.hidden(player,true);
        h.assertTrue(MantleEquipment.get(player).is(NightfallRegalia.MANTLE.get())&&MantleEquipment.hidden(player),"mantle equip and visibility unchanged");
        h.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(NightfallRegalia.COMMANDER_JACKET.get()),"commander unaffected");
        h.succeed();
    }
}
