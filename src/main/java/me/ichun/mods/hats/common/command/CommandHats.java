package me.ichun.mods.hats.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.entity.EntityHat;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.network.Payloads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.CompoundTagArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.stream.Collectors;

public class CommandHats
{
    public static void init()
    {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher)
    {
        dispatcher.register(Commands.literal("hats").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("setHat")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .then(Commands.literal("silent")
                                                .then(names()
                                                        .executes(context -> setHat(context.getSource(), EntityArgument.getEntities(context, "targets"), HatNames.getHatInfos(context, "names", true), true))
                                                )
                                                .then(Commands.argument("nbt", CompoundTagArgument.compoundTag())
                                                        .executes(context -> setHat(context.getSource(), EntityArgument.getEntities(context, "targets"), CompoundTagArgument.getCompoundTag(context, "nbt"), true))
                                                )
                                        )
                                        .then(names()
                                                .executes(context -> setHat(context.getSource(), EntityArgument.getEntities(context, "targets"), HatNames.getHatInfos(context, "names", true), false))
                                        )
                                        .then(Commands.argument("nbt", CompoundTagArgument.compoundTag())
                                                .executes(context -> setHat(context.getSource(), EntityArgument.getEntities(context, "targets"), CompoundTagArgument.getCompoundTag(context, "nbt"), false))
                                        )
                                )
                        )
                        .then(Commands.literal("getHat")
                                .then(Commands.argument("target", EntityArgument.entity())
                                        .executes(context -> getHat(context.getSource(), EntityArgument.getEntity(context, "target")))
                                )
                        )
                        .then(Commands.literal("addCount")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(names()
                                                .then(Commands.argument("count", IntegerArgumentType.integer(-999999999, 999999999))
                                                        .executes(context -> addCount(context.getSource(), EntityArgument.getPlayer(context, "player"), HatNames.getHatInfos(context, "names", false), IntegerArgumentType.getInteger(context, "count")))
                                                )
                                        )
                                )
                        )
                        .then(Commands.literal("remove")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(names()
                                                .executes(context -> remove(context.getSource(), EntityArgument.getPlayer(context, "player"), HatNames.getHatInfos(context, "names", false)))
                                        )
                                )
                        )
                        .then(Commands.literal("clear")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(context -> clear(context.getSource(), EntityArgument.getPlayer(context, "player"))))
                        )
                        .then(Commands.literal("reextract")
                                .then(Commands.literal("hats")
                                        .executes(context -> reextract(context.getSource()))
                                )
                        )
        );
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> names()
    {
        return Commands.argument("names", StringArgumentType.string()).suggests(HatNames.SUGGESTIONS);
    }

    private static int reextract(CommandSourceStack source)
    {
        try
        {
            int count = HatResourceHandler.extractHats();
            HatResourceHandler.loadAllHats();
            HatHandler.allocateHatPools();
            source.sendSuccess(() -> Component.translatable("commands.hats.reextract.success", count), true);
            return Command.SINGLE_SUCCESS;
        }
        catch(IOException e)
        {
            Hats.LOGGER.error("Error reextracting hats.", e);
            source.sendFailure(Component.translatable("commands.hats.reextract.failed"));
            return 0;
        }
    }

    private static HatsSavedData.HatPart getAsPart(ArrayList<HatInfo> hatInfos, int count)
    {
        ArrayList<String> names = new ArrayList<>();
        for(int i = 1; i < hatInfos.size(); i++)
        {
            names.add(hatInfos.get(i).name);
        }

        return hatInfos.get(0).getFromList(names, count);
    }

    private static int setHat(CommandSourceStack source, Collection<? extends Entity> targets, ArrayList<HatInfo> hatInfos, boolean silent)
    {
        return setHat(source, targets, getAsPart(hatInfos, 1), silent);
    }

    private static int setHat(CommandSourceStack source, Collection<? extends Entity> targets, CompoundTag nbt, boolean silent)
    {
        HatsSavedData.HatPart newPart = new HatsSavedData.HatPart();
        newPart.read(nbt);
        if(HatResourceHandler.HATS.containsKey(newPart.name))
        {
            newPart.count = 1;
            newPart.isShowing = true;
        }

        return setHat(source, targets, newPart, silent);
    }

    private static int setHat(CommandSourceStack source, Collection<? extends Entity> targets, HatsSavedData.HatPart newPart, boolean silent)
    {
        ArrayList<Entity> entities = targets.stream().filter(e -> e instanceof LivingEntity).collect(Collectors.toCollection(ArrayList::new));
        for(Entity entity : entities)
        {
            HatHandler.setHatPart(entity, newPart);

            if(!silent)
            {
                Payloads.sendRehatify((LivingEntity)entity);
            }
        }

        source.sendSuccess(() -> Component.translatable("commands.hats.setHat.success", entities.size()), true);

        return entities.size();
    }

    private static int getHat(CommandSourceStack source, Entity entity)
    {
        if(entity instanceof LivingEntity || entity instanceof EntityHat)
        {
            String nbt = HatHandler.getHatPart(entity).write(new CompoundTag()).toString();
            source.sendSuccess(() -> Component.translatable("commands.hats.getHat.value").append(Component.literal(nbt).withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(nbt)).withUnderlined(true))), true);
        }
        else
        {
            source.sendSuccess(() -> Component.translatable("commands.hats.getHat.fail"), true);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int addCount(CommandSourceStack source, ServerPlayer player, ArrayList<HatInfo> hatInfos, int count)
    {
        HatsSavedData.HatPart hatPart = getAsPart(hatInfos, count);
        if(hatInfos.size() > 1)
        {
            hatPart.count = 0;
        }

        HatHandler.addHat(player, hatPart);

        source.sendSuccess(() -> Component.translatable("commands.hats.addCount.success", hatInfos.get(hatInfos.size() - 1).name, player.getName()), true);

        return Command.SINGLE_SUCCESS;
    }

    private static int remove(CommandSourceStack source, ServerPlayer player, ArrayList<HatInfo> hatInfos)
    {
        boolean flag = false;

        HatsSavedData.HatPart hatPart = getAsPart(hatInfos, 0);
        ArrayList<HatsSavedData.HatPart> playerInventory = HatHandler.getPlayerInventory(player);
        if(hatInfos.size() > 1) //removing accessory
        {
            for(HatsSavedData.HatPart part : playerInventory)
            {
                if(part.remove(new HatsSavedData.HatPart(hatInfos.get(hatInfos.size() - 1).name)))
                {
                    flag = true;
                    break;
                }
            }
        }
        else
        {
            if(playerInventory.removeIf(part -> hatPart.name.equals(part.name)))
            {
                flag = true;
            }
        }

        if(flag)
        {
            HatHandler.markSaveDirty();
            source.sendSuccess(() -> Component.translatable("commands.hats.remove.success", hatInfos.get(hatInfos.size() - 1).name, player.getName()), true);
            Payloads.sendFullInventory(player);
        }
        else
        {
            source.sendSuccess(() -> Component.translatable("commands.hats.remove.fail", hatInfos.get(hatInfos.size() - 1).name, player.getName()), true);
        }

        return Command.SINGLE_SUCCESS;
    }

    private static int clear(CommandSourceStack source, ServerPlayer player)
    {
        ArrayList<HatsSavedData.HatPart> playerInventory = HatHandler.getPlayerInventory(player);
        playerInventory.clear();
        HatHandler.markSaveDirty();
        source.sendSuccess(() -> Component.translatable("commands.hats.clear.success",player.getName()), true);
        Payloads.sendFullInventory(player);
        return Command.SINGLE_SUCCESS;
    }
}
