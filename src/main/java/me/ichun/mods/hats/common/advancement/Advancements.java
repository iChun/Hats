package me.ichun.mods.hats.common.advancement;

import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public class Advancements
{
    public static final Identifier ALL_VARIANTS = Hats.id("hats/variants_100");

    public static final ValueAtOrAboveTrigger HATS_UNLOCKED = register("hats_unlocked", new ValueAtOrAboveTrigger());
    public static final ValueAtOrAboveTrigger ACC_UNLOCKED = register("acc_unlocked", new ValueAtOrAboveTrigger());
    public static final ValueAtOrAboveTrigger VARIANTS = register("variants", new ValueAtOrAboveTrigger());
    public static final ValueAtOrAboveTrigger HAT_COUNT = register("hat_count", new ValueAtOrAboveTrigger());

    public static final PlayerTrigger KILL_BOSS_WITH_HAT = register("kill_boss_with_hat", new PlayerTrigger());
    public static final PlayerTrigger CHANGE_MOB_HAT = register("change_mob_hat", new PlayerTrigger());
    public static final PlayerTrigger ROGUE_HAT = register("rogue_hat", new PlayerTrigger());
    public static final PlayerTrigger PIG_CHUN_HAT = register("pig_chun_hat", new PlayerTrigger());
    public static final PlayerTrigger WEAR_HAT = register("wear_hat", new PlayerTrigger());
    public static final PlayerTrigger WEAR_HAT_WITH_ACCESSORY = register("wear_hat_with_accessory", new PlayerTrigger());
    public static final PlayerTrigger COLOURISE_HAT = register("colourise_hat", new PlayerTrigger());
    public static final PlayerTrigger HAT_WITH_THREE_OR_MORE_ACCESSORIES = register("hat_with_three_or_more_accessories", new PlayerTrigger());
    public static final PlayerTrigger ACCESSORY_IN_ACCESSORY = register("accessory_in_accessory", new PlayerTrigger());
    public static final PlayerTrigger NON_VANILLA_HAT = register("non_vanilla_hat", new PlayerTrigger());

    private static <T extends CriterionTrigger<?>> T register(String name, T trigger)
    {
        return Registry.register(BuiltInRegistries.TRIGGER_TYPES, Hats.id(name), trigger);
    }

    public static void init(){} //do nothing. This is just so we can classload and register all the Triggers.

    public static void triggerHatCount(ServerPlayer player, int count)
    {
        HAT_COUNT.trigger(player, count);
    }

    public static boolean hasAllVariants(ServerPlayer player)
    {
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(ALL_VARIANTS);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    public static void checkHatsAndAccessoriesUnlocked(ServerPlayer player)
    {
        if(HatHandler.useInventory(player))
        {
            List<HatsSavedData.HatPart> playerInventory = withoutContributors(HatHandler.getPlayerInventory(player));
            int hatCount = playerInventory.size();
            int accessoriesCount = playerInventory.stream().mapToInt(HatsSavedData.HatPart::accessoriesUnlocked).sum();

            HATS_UNLOCKED.trigger(player, hatCount);
            ACC_UNLOCKED.trigger(player, accessoriesCount);

            List<HatsSavedData.HatPart> hatPartSource = withoutContributors(HatResourceHandler.HAT_PARTS);
            int variantCount = hatPartSource.size() + hatPartSource.stream().mapToInt(HatsSavedData.HatPart::accessoriesUnlocked).sum();
            if(variantCount > 0)
            {
                VARIANTS.trigger(player, (int)Math.floor((hatCount + accessoriesCount) / (float)variantCount * 100));
            }
        }
    }

    private static List<HatsSavedData.HatPart> withoutContributors(List<HatsSavedData.HatPart> hatParts)
    {
        return hatParts.stream().filter(hatPart -> {
            HatInfo info = HatResourceHandler.getInfo(hatPart);
            return info == null || info.contributorUUID == null;
        }).toList();
    }
}
