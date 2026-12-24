package com.nightfall.regalia.commander;
import com.nightfall.regalia.NightfallRegalia;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.List;

@Mod.EventBusSubscriber(modid=NightfallRegalia.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CommanderCommands {
    private static void reply(CommandSourceStack source,String message){source.sendSuccess(()->Component.literal(message),false);}
    @SubscribeEvent public static void register(RegisterCommandsEvent e){
        LiteralArgumentBuilder<CommandSourceStack> root=Commands.literal("nightfall").then(Commands.literal("commander")
          .then(Commands.literal("status").executes(c->{
              var p=c.getSource().getPlayerOrException();var d=CommanderNet.snapshot(p);
              c.getSource().sendSuccess(()->Component.translatable("commander.command.status",CommanderProgress.rankName(d.getInt("Rank")),d.getInt("Kills"),d.getInt("Bosses"),d.getInt("Kinds"),d.getInt("Pieces")),false);
              CommanderNet.sync(p);return 1;
          }))
          .then(Commands.literal("test").requires(s->s.hasPermission(2))
            .then(Commands.literal("kit").executes(c->{
                var p=c.getSource().getPlayerOrException();
                var items=List.of(NightfallRegalia.COMMANDER_CAP.get(),NightfallRegalia.COMMANDER_JACKET.get(),
                    NightfallRegalia.COMMANDER_TROUSERS.get(),NightfallRegalia.COMMANDER_BOOTS.get());
                for(int i=0;i<4;i++){
                    var slot=CommanderProgress.SLOTS[i];var stack=new ItemStack(items.get(i));
                    if(p.getItemBySlot(slot).is(stack.getItem()))continue;
                    if(p.getItemBySlot(slot).isEmpty())p.setItemSlot(slot,stack);
                    else if(!p.getInventory().add(stack))p.drop(stack,false);
                }
                CommanderCombat.refresh(p);CommanderNet.sync(p);reply(c.getSource(),"Commander test kit supplied (existing armor preserved).");return 1;
            }))
            .then(Commands.literal("rank").then(Commands.argument("rank",IntegerArgumentType.integer(0,5)).executes(c->{
                var p=c.getSource().getPlayerOrException();CommanderProgress.testRank(p,IntegerArgumentType.getInteger(c,"rank"));
                p.setHealth(p.getMaxHealth());CommanderNet.sync(p);reply(c.getSource(),"Test rank set.");return 1;
            })))
            .then(Commands.literal("ready").executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(CommanderProgress.rank(p)>=5){reply(c.getSource(),"Already maximum rank.");return 0;}
                CommanderProgress.ready(p);CommanderNet.sync(p);reply(c.getSource(),"Next promotion requirements filled. Open the promotion screen (J).");return 1;
            }))
            .then(Commands.literal("cooldown").executes(c->{
                var p=c.getSource().getPlayerOrException();CommanderProgress.resetCooldowns(p);CommanderCombat.updateAuras(p.serverLevel().getServer());
                CommanderNet.sync(p);reply(c.getSource(),"Commander skill and revival cooldowns cleared.");return 1;
            }))
            .then(Commands.literal("legion").executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(!CommanderProgress.full(p)||CommanderProgress.rank(p)!=5){reply(c.getSource(),"Equip all four Commander armor pieces and set test rank 5 first.");return 0;}
                CommanderProgress.resetCooldowns(p);CommanderProgress.select(p,CommanderRules.Skill.LEGION.ordinal());
                boolean ok=CommanderCombat.activate(p);CommanderNet.sync(p);return ok?1:0;
            }))
            .then(Commands.literal("spirits").executes(c->{
                var p=c.getSource().getPlayerOrException();
                var list=p.serverLevel().getEntitiesOfClass(CommanderSpirit.class,p.getBoundingBox().inflate(80),s->s.serves(p));
                reply(c.getSource(),"Active spirits: "+list.size());
                for(var s:list)c.getSource().sendSuccess(()->s.getName().copy().append(String.format(java.util.Locale.ROOT,
                    " | HP %.1f/%.1f | ATK %.1f | Armor %.1f | Toughness %.1f",s.getHealth(),s.getMaxHealth(),
                    s.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE),
                    s.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR),
                    s.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS))),false);
                return list.size();
            }))
            .then(Commands.literal("reset").executes(c->{
                var p=c.getSource().getPlayerOrException();CommanderProgress.reset(p);CommanderCombat.updateAuras(p.serverLevel().getServer());
                CommanderNet.sync(p);reply(c.getSource(),"Commander rank, records and cooldowns reset.");return 1;
            }))
            .then(Commands.literal("boss").then(Commands.argument("entity",EntityArgument.entity()).executes(c->{
                var target=EntityArgument.getEntity(c,"entity");
                reply(c.getSource(),ForgeRegistries.ENTITY_TYPES.getKey(target.getType())+" : boss="+CommanderRules.isBoss(target.getType()));return 1;
            })))
          ));
        e.getDispatcher().register(root);
    }
}
