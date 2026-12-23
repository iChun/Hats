package me.ichun.mods.hats.common.hats;

import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.advancement.Advancements;
import me.ichun.mods.hats.common.head.MobHeads;
import me.ichun.mods.hats.common.item.ItemHatLauncher;
import me.ichun.mods.hats.common.network.Payloads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

public class HatHandler //Handles most of the server-related things.
{
    public static final EnumMap<EnumRarity, ArrayList<HatPool>> HAT_POOLS = new EnumMap<>(EnumRarity.class);
    public static HatsSavedData.PlayerHatData clientInventory; //client only, the hats of the player
    public static boolean clientServerHasMod; //client only, does the server we're on have Hats?
    public static boolean clientHasAllVariants; //client only, server decides

    private static HatsSavedData saveData;

    public static synchronized void allocateHatPools() //Server and client shares the same pools
    {
        HAT_POOLS.clear();
        HatResourceHandler.HATS.values().forEach(HatInfo::resetRarity);

        HashMap<String, HatPool> poolsByName = new HashMap<>();

        for(Map.Entry<String, HatInfo> entry : HatResourceHandler.HATS.entrySet())
        {
            String hatName = entry.getKey();
            HatInfo hatInfo = entry.getValue();

            HatPool pool;
            if(hatInfo.forcedPool != null)
            {
                pool = poolsByName.computeIfAbsent(hatInfo.forcedPool, k -> new HatPool());
            }
            else
            {
                pool = poolsByName.computeIfAbsent(hatName, k -> new HatPool());
            }

            pool.addHatToPool(hatInfo);

            if(hatInfo.forcedRarity != null)
            {
                pool.forcedRarity = hatInfo.forcedRarity;
            }
        }

        for(Map.Entry<String, HatPool> entry : poolsByName.entrySet())
        {
            HatPool pool = entry.getValue();
            if(pool.forcedRarity != null)
            {
                ArrayList<HatPool> hats = HAT_POOLS.computeIfAbsent(pool.forcedRarity, k -> new ArrayList<>());
                hats.add(pool);
                continue;
            }

            Random rand = new Random(Math.abs((Hats.configServer.randSeed + entry.getKey()).hashCode()) * 154041013L); //Chat contributed random

            EnumRarity rarity = getRarityForChance(rand.nextDouble());
            ArrayList<HatPool> hats = HAT_POOLS.computeIfAbsent(rarity, k -> new ArrayList<>());
            for(HatInfo hatInfo : pool.hatsInPool)
            {
                hatInfo.setRarity(rarity);
            }
            hats.add(pool);
        }

        //fill the pool if they're absent
        for(EnumRarity value : EnumRarity.values())
        {
            HAT_POOLS.computeIfAbsent(value, k -> new ArrayList<>());
        }

        Hats.LOGGER.info("Allocated Hat Pools.");
    }

    public static EnumRarity getRarityForChance(double chance)
    {
        EnumRarity[] rarities = EnumRarity.values();
        for(int i = 0; i < Hats.configServer.rarityMeasure.size(); i++)
        {
            if(chance < Hats.configServer.rarityMeasure.get(i))
            {
                return rarities[i];
            }
        }
        return EnumRarity.COMMON;
    }

    public static double getHatChance(LivingEntity ent)
    {
        if(Hats.configServer.entityOverrideChanceParsed.containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(ent.getType())))
        {
            return Hats.configServer.entityOverrideChanceParsed.get(BuiltInRegistries.ENTITY_TYPE.getKey(ent.getType())) / 100F;
        }

        double chance = Hats.configServer.hatChance;
        if(MobHeads.get(ent.getType()).boss())
        {
            chance += Hats.configServer.bossHatChanceBonus;
        }
        return chance;
    }

    public static boolean canWearHat(LivingEntity ent)
    {
        return !MobHeads.get(ent.getType()).disabled() && !Hats.configServer.disabledMobs.contains(BuiltInRegistries.ENTITY_TYPE.getKey(ent.getType()).toString());
    }

    /**
     * What the entity is wearing. Treat this as read only, use {@link #setHatPart} to change (and sync) it.
     */
    public static HatsSavedData.HatPart getHatPart(Entity ent)
    {
        HatsSavedData.HatPart part = ent.getAttached(Hats.HAT_ATTACHMENT);
        return part != null ? part : new HatsSavedData.HatPart();
    }

    public static void setHatPart(Entity ent, HatsSavedData.HatPart part)
    {
        ent.setAttached(Hats.HAT_ATTACHMENT, part.createCopy());
    }

    public static void checkValidity(LivingEntity ent)
    {
        HatsSavedData.HatPart part = getHatPart(ent);
        if(!part.name.isEmpty() && !HatResourceHandler.HATS.containsKey(part.name)) // we don't have the hat on the server somehow.
        {
            setHatPart(ent, new HatsSavedData.HatPart());
        }
    }

    public static boolean hasBeenRandomlyAllocated(LivingEntity ent)
    {
        return getHatPart(ent).count >= 0;
    }

    public static void assignHat(LivingEntity ent)
    {
        Random rand = new Random(Math.abs((Hats.configServer.randSeed + ent.getUUID()).hashCode()) * 425480085L); //Chat contributed random

        MobHeads.Entry heads = MobHeads.get(ent.getType());
        double chance = rand.nextDouble();
        if(heads.boss())
        {
            chance += Hats.configServer.bossRarityBonus;
        }

        ArrayList<HatPool> hatPools = getPoolsFor(getRarityForChance(chance));
        if(hatPools.isEmpty()) //no hats at all
        {
            assignNoHat(ent);
            return;
        }

        HatInfo hatInfo = hatPools.get(rand.nextInt(hatPools.size())).getRandomHat();

        HatsSavedData.HatPart hatPart = new HatsSavedData.HatPart(hatInfo.name);
        hatPart.count = heads.spots().size();
        hatPart.isShowing = true;

        hatInfo.assignAccessoriesToPart(hatPart, ent);

        setHatPart(ent, hatPart);
    }

    //if there are no hats of that rarity, go for the next best thing.
    private static ArrayList<HatPool> getPoolsFor(EnumRarity rarity)
    {
        EnumRarity[] rarities = EnumRarity.values();
        for(int i = 0; i < rarities.length; i++)
        {
            ArrayList<HatPool> pools = HAT_POOLS.get(rarities[Math.floorMod(rarity.ordinal() - i, rarities.length)]);
            if(pools != null && !pools.isEmpty())
            {
                return pools;
            }
        }
        return new ArrayList<>();
    }

    public static void assignNoHat(LivingEntity ent)
    {
        HatsSavedData.HatPart none = new HatsSavedData.HatPart();
        none.count = 0;
        setHatPart(ent, none);
    }

    public static HatsSavedData.PlayerHatData getPlayerData(Player player) //server only
    {
        return saveData.playerHats.computeIfAbsent(player.getUUID(), HatsSavedData.PlayerHatData::new);
    }

    public static void setSaveData(HatsSavedData data)
    {
        saveData = data;
    }

    private static void addNamesOfLackingParts(ArrayList<String> names, HatsSavedData.@Nullable HatPart source, HatsSavedData.HatPart target)
    {
        //ONLY USE THIS FOR WHEN WE ADD A NEW HAT!! WE MARK AS NEW!
        //We do it for this level's children first
        ArrayList<String> parts = new ArrayList<>();
        for(HatsSavedData.HatPart hatPart : target.hatParts)
        {
            parts.add(hatPart.name);
        }
        if(source != null)
        {
            for(HatsSavedData.HatPart part : source.hatParts)
            {
                parts.remove(part.name);
            }
        }
        names.addAll(parts);

        //look for the next level's pairs to compare.
        for(HatsSavedData.HatPart nextTarget : target.hatParts)
        {
            HatsSavedData.HatPart nextSource = null;
            if(source != null)
            {
                for(HatsSavedData.HatPart part : source.hatParts)
                {
                    if(part.name.equals(nextTarget.name))
                    {
                        nextSource = part;
                    }
                }
            }
            addNamesOfLackingParts(names, nextSource, nextTarget);
        }
    }

    public static void markSaveDirty()
    {
        saveData.setDirty();
    }

    public static void addHat(ServerPlayer player, HatsSavedData.HatPart hatToAdd)
    {
        HatInfo info = HatResourceHandler.HATS.get(hatToAdd.name);
        if(info != null) //it's a valid hat
        {
            //hide all the children but show itself
            HatsSavedData.HatPart mobHat = hatToAdd.createCopy();
            hatToAdd = hatToAdd.createCopy(); //it's still on someone's head

            hatToAdd.hideAll();
            hatToAdd.isShowing = true;

            boolean foundBase = false; //if stays false, this is a new hat.

            //We're looking if this hat has been unlocked before.
            HatsSavedData.HatPart inventoryHat = null;
            HatsSavedData.PlayerHatData playerHatData = getPlayerData(player);
            for(HatsSavedData.HatPart hatPart : playerHatData.hatParts)
            {
                if(hatToAdd.name.equals(hatPart.name))
                {
                    inventoryHat = hatPart;
                    foundBase = true;
                    break;
                }
            }

            //We can't find the hat, it has not been unlocked before.
            if(inventoryHat == null)
            {
                playerHatData.hatParts.add(inventoryHat = new HatsSavedData.HatPart(hatToAdd.name).setNew());
                inventoryHat.count = 0; //we are adding the added hat at the end.
            }

            ArrayList<String> names = new ArrayList<>();
            names.add(info.getDisplayName());

            ArrayList<String> accessoryNames = new ArrayList<>();
            addNamesOfLackingParts(accessoryNames, inventoryHat, hatToAdd);

            inventoryHat.add(hatToAdd);

            Advancements.triggerHatCount(player, inventoryHat.count);

            if(!accessoryNames.isEmpty())
            {
                for(String accessoryName : accessoryNames)
                {
                    HatInfo accessoryInfo = info.getInfoFor(accessoryName);
                    if(accessoryInfo != null)
                    {
                        String dispName = accessoryInfo.getDisplayName();
                        names.add("- " + dispName);

                        if(accessoryInfo.accessoryParent != null)
                        {
                            Advancements.ACCESSORY_IN_ACCESSORY.trigger(player);
                        }
                    }
                }
            }

            if(!foundBase || !accessoryNames.isEmpty()) //there's something new
            {
                inventoryHat.setNew(); //copying the personalisation may have reset it.

                Advancements.checkHatsAndAccessoriesUnlocked(player);

                if(inventoryHat.hatParts.size() >= 3)
                {
                    Advancements.HAT_WITH_THREE_OR_MORE_ACCESSORIES.trigger(player);
                }

                if(Hats.configServer.sendNewHatToastPrompt)
                {
                    Payloads.send(player, new Payloads.NewHatPart(!foundBase, mobHat, names));
                }
            }

            Payloads.sendHatUpdate(player, inventoryHat);

            markSaveDirty();
        }
    }

    public static ArrayList<HatsSavedData.HatPart> getHatSource(Player player)
    {
        ArrayList<HatsSavedData.HatPart> source = new ArrayList<>();
        if(HatHandler.useInventory(player))
        {
            //Mark all the hats as a 0 count and 0 brightness
            ArrayList<HatsSavedData.HatPart> allHats = HatResourceHandler.getAllHatsAsHatParts(0);
            for(HatsSavedData.HatPart hat : allHats)
            {
                hat.setBrightnessZero();
                source.add(hat); //not necessary to create a copy, getting all hats as parts already creates a copy.
            }
        }
        else
        {
            //we're not using the inventory, get ALL the hats
            for(HatsSavedData.HatPart hatPart : HatResourceHandler.HAT_PARTS)
            {
                source.add(hatPart.createCopy());
            }
        }
        //combine all the hats with our personalisation
        HatResourceHandler.combineLists(source, getPlayerInventory(player));
        return source;
    }

    public static ArrayList<HatsSavedData.HatPart> getPlayerInventory(Player player)
    {
        if(player.level().isClientSide())
        {
            if(clientInventory == null)
            {
                clientInventory = new HatsSavedData.PlayerHatData(player.getUUID());
            }
            return clientInventory.hatParts;
        }
        else
        {
            return getPlayerData(player).hatParts;
        }
    }

    public static ArrayList<HatsSavedData.HatPart> getPlayerInventoryCopy(Player player)
    {
        ArrayList<HatsSavedData.HatPart> copy = new ArrayList<>();

        ArrayList<HatsSavedData.HatPart> playerInventory = getPlayerInventory(player);

        for(HatsSavedData.HatPart hatPart : playerInventory)
        {
            copy.add(hatPart.createCopy());
        }

        return copy;
    }

    public static void setPlayerHatCustomisation(ServerPlayer player, ArrayList<HatsSavedData.HatPart> customisedHats, HatsSavedData.@Nullable HatPart hatChange)
    {
        if(hatChange != null)
        {
            setPlayerHat(player, hatChange);
        }

        if(!customisedHats.isEmpty())
        {
            HatsSavedData.PlayerHatData playerHatData = getPlayerData(player);
            for(HatsSavedData.HatPart hatPart : playerHatData.hatParts)
            {
                for(int i = customisedHats.size() - 1; i >= 0; i--)
                {
                    HatsSavedData.HatPart customisedHat = customisedHats.get(i);
                    if(hatPart.copyPersonalisation(customisedHat))
                    {
                        customisedHats.remove(i);
                    }
                }
            }
            for(HatsSavedData.HatPart customisedHat : customisedHats) //these are hats we don't own.
            {
                if(!HatResourceHandler.HATS.containsKey(customisedHat.name))
                {
                    continue;
                }
                customisedHat.setCountOfAllTo(0);
                playerHatData.hatParts.add(customisedHat);
            }
            markSaveDirty();
        }
    }

    public static void setPlayerHat(ServerPlayer player, HatsSavedData.HatPart part)
    {
        setHatPart(player, part);

        if(part.isAHat())
        {
            Advancements.WEAR_HAT.trigger(player);

            boolean colourised = isColourised(part);

            for(HatsSavedData.HatPart hatPart : part.hatParts)
            {
                if(hatPart.isShowing)
                {
                    Advancements.WEAR_HAT_WITH_ACCESSORY.trigger(player);
                    colourised |= isColourised(hatPart);
                }
            }

            if(colourised)
            {
                Advancements.COLOURISE_HAT.trigger(player);
            }
        }
    }

    private static boolean isColourised(HatsSavedData.HatPart part)
    {
        for(float v : part.hsbiser)
        {
            if(v != 0F)
            {
                return true;
            }
        }
        for(float v : part.colouriser)
        {
            if(v != 0F)
            {
                return true;
            }
        }
        return false;
    }

    public static HatsSavedData.PlayerHatData getOrCreatePlayerData(ServerPlayer player) //contributors start with their hat
    {
        HatsSavedData.PlayerHatData playerHatData = saveData.playerHats.get(player.getUUID());

        if(playerHatData == null)
        {
            playerHatData = new HatsSavedData.PlayerHatData(player.getUUID());

            ArrayList<HatPool> hatPools = HAT_POOLS.get(EnumRarity.LEGENDARY);
            for(HatPool hatPool : hatPools)
            {
                if(hatPool.forcedRarity == EnumRarity.LEGENDARY) //likely our contributors.
                {
                    for(HatInfo hatInfo : hatPool.hatsInPool)
                    {
                        if(hatInfo.contributorUUID != null && hatInfo.contributorUUID.equals(player.getUUID())) //AMAGA WE FOUND A CONTRIBUTOR
                        {
                            HatsSavedData.HatPart part = new HatsSavedData.HatPart(hatInfo.name);
                            part.isShowing = true;
                            playerHatData.hatParts.add(part);//this already sets the count to 1.
                        }
                    }
                }
            }

            saveData.playerHats.put(player.getUUID(), playerHatData);
            markSaveDirty();
        }

        return playerHatData;
    }

    public static boolean useInventory(Player player)
    {
        if(player.isCreative() && !Hats.configServer.enableCreativeModeHatHunting)
        {
            return false;
        }
        return player instanceof ServerPlayer serverPlayer ? !Advancements.hasAllVariants(serverPlayer) : clientServerHasMod && !clientHasAllVariants;
    }

    // ItemStack based functions

    public static HatsSavedData.HatPart getHatPart(ItemStack is) //Please check that it's ItemHatLauncher first. This is a copy.
    {
        return HatsSavedData.HatPart.fromTag(is.getOrDefault(Hats.HAT_COMPONENT, ItemHatLauncher.RANDOM_HAT).copyTag());
    }

    public static void setHatPart(ItemStack is, HatsSavedData.HatPart part)
    {
        is.set(Hats.HAT_COMPONENT, CustomData.of(part.write(new CompoundTag())));
    }

    public static HatsSavedData.@Nullable HatPart getRandomHat(Player player) //WE CONSUME THE HAT. Be mindful of use
    {
        HatsSavedData.HatPart part = null;

        ArrayList<HatsSavedData.HatPart> source = getHatSource(player);
        if(!source.isEmpty())
        {
            if(HatHandler.useInventory(player))
            {
                source = source.stream().filter(hatPart -> hatPart.count > 0).collect(Collectors.toCollection(ArrayList::new)); //remove the hats that have no count

                //Our hats still have accessories with no count. Remove them too.
                for(HatsSavedData.HatPart hatPart : source)
                {
                    hatPart.removeCountlessChildren();
                }

                HatsSavedData.HatPart currentlyWearing = HatHandler.getHatPart(player);

                if(!source.isEmpty())
                {
                    int tries = 0;
                    while(tries++ < 10) // 10 should be enough
                    {
                        HatsSavedData.HatPart oriHatPart = source.get(player.getRandom().nextInt(source.size()));
                        HatsSavedData.HatPart copyHatPart = oriHatPart.createCopy();
                        copyHatPart.minusByOne(currentlyWearing);

                        if(copyHatPart.count > 0) //this is a valid random hat
                        {
                            HatsSavedData.HatPart partToReturn = copyHatPart.createRandom(player.getRandom());
                            oriHatPart.minusByOne(partToReturn);

                            part = partToReturn;

                            markSaveDirty();
                            break;
                        }
                    }
                }
            }
            else //DO NOT USE INVENTORY!!
            {
                part = source.get(player.getRandom().nextInt(source.size())).createRandom(player.getRandom()); //This creates a copy of
            }
        }
        if(part != null)
        {
            HatInfo info = HatResourceHandler.getInfo(part);
            if(info != null)
            {
                resolvePartConflicts(part, info, player.getRandom());
            }
        }
        return part;
    }

    private static void resolvePartConflicts(HatsSavedData.HatPart part, HatInfo info, RandomSource random)
    {
        IdentityHashMap<HatsSavedData.HatPart, HatInfo> parts = new IdentityHashMap<>();
        HashMap<String, ArrayList<HatInfo>> conflicts = new HashMap<>();
        for(HatsSavedData.HatPart hatPart : part.hatParts)
        {
            HatInfo accessory = info.getInfoFor(hatPart.name);
            if(accessory == null)
            {
                continue;
            }

            parts.put(hatPart, accessory);

            if(!accessory.accessoryLayer.isEmpty()) //look for conflicts for accessories that already got to spawn
            {
                for(String layer : accessory.accessoryLayer)
                {
                    conflicts.computeIfAbsent(layer, k -> new ArrayList<>()).add(accessory);
                }
            }
        }

        //if there are no conflicts, remove
        conflicts.entrySet().removeIf(entry -> entry.getValue().size() <= 1);

        for(ArrayList<HatInfo> conflictAccessories : conflicts.values())
        {
            while(conflictAccessories.size() > 1)
            {
                HatInfo acc = conflictAccessories.get(random.nextInt(conflictAccessories.size()));// YOU LOST THE COIN TOSS
                part.remove(acc.getAsHatPart(1));
                conflictAccessories.remove(acc);
            }
        }

        for(HatsSavedData.HatPart hatPart : part.hatParts)
        {
            if(parts.containsKey(hatPart))
            {
                resolvePartConflicts(hatPart, parts.get(hatPart), random);
            }
        }
    }

    public static void removeOneFromInventory(ServerPlayer player, HatsSavedData.HatPart part)
    {
        ArrayList<HatsSavedData.HatPart> playerInventory = getPlayerInventory(player);
        for(HatsSavedData.HatPart hatPart : playerInventory)
        {
            if(hatPart.minusByOne(part))
            {
                Payloads.sendHatUpdate(player, hatPart);

                markSaveDirty();
                break;
            }
        }
    }

    public static void setHatLauncherCustomisation(ServerPlayer player, HatsSavedData.HatPart newHat)
    {
        ItemStack is = ItemHatLauncher.getUsableLauncher(player);
        if(is.getItem() instanceof ItemHatLauncher)
        {
            HatsSavedData.HatPart part = newHat.createCopy();
            part.removeHiddenChildren();
            part.setCountOfAllTo(1);
            setHatPart(is, part);
            player.getInventory().setChanged();
        }
    }

    public static boolean playerHasHat(Player player, HatsSavedData.HatPart part, boolean minusWearing)
    {
        if(useInventory(player))
        {
            ArrayList<HatsSavedData.HatPart> playerInventory = getPlayerInventoryCopy(player);

            HatsSavedData.HatPart entityPart = HatHandler.getHatPart(player);

            for(HatsSavedData.HatPart hatPart : playerInventory)
            {
                if(minusWearing)
                {
                    hatPart.minusByOne(entityPart);
                }

                if(hatPart.hasFullPart(part))
                {
                    return true;
                }
            }

            return false;
        }
        return true;
    }
}
