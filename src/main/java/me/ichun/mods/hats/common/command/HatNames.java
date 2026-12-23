package me.ichun.mods.hats.common.command;

import com.google.common.base.Splitter;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads hats from a string argument: Sombrero, "Top Hat", "Pistontop:Extended Piston", "Top Hat:Suspicious Hat:Open Top Hat"
 */
public class HatNames
{
    private static final DynamicCommandExceptionType UNKNOWN_HAT = new DynamicCommandExceptionType(name -> Component.translatable("commands.hats.unknownHat", name));

    public static final SuggestionProvider<CommandSourceStack> SUGGESTIONS = (context, builder) -> {
        ArrayList<String> names = new ArrayList<>();
        for(HatInfo hat : HatResourceHandler.HATS.values())
        {
            names.add(hat.name);
            for(HatInfo accessory : hat.accessories)
            {
                accessory.addNameWithOrigin(names, hat.name);
            }
        }
        return SharedSuggestionProvider.suggest(names.stream().map(StringArgumentType::escapeIfRequired), builder);
    };

    /**
     * @return the hat, followed by its accessories
     */
    public static ArrayList<HatInfo> getHatInfos(CommandContext<CommandSourceStack> context, String argument, boolean multi) throws CommandSyntaxException
    {
        String name = StringArgumentType.getString(context, argument);

        Splitter splitter = Splitter.on(":").trimResults().omitEmptyStrings();
        List<String> names = (multi ? splitter : splitter.limit(2)).splitToList(name);

        HatInfo hatInfo = names.isEmpty() ? null : HatResourceHandler.HATS.get(names.getFirst());
        if(hatInfo == null)
        {
            throw UNKNOWN_HAT.create(name);
        }

        ArrayList<HatInfo> infos = new ArrayList<>();
        infos.add(hatInfo);
        for(int i = 1; i < names.size(); i++)
        {
            HatInfo accInfo = hatInfo.getInfoFor(names.get(i));
            if(accInfo == null)
            {
                throw UNKNOWN_HAT.create(names.get(i));
            }
            infos.add(accInfo);
        }
        return infos;
    }
}
