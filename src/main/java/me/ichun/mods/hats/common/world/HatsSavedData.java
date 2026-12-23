package me.ichun.mods.hats.common.world;

import me.ichun.mods.hats.common.Hats;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class HatsSavedData extends SavedData
{
    public static final String ID = "hats_save";
    public static final SavedDataType<HatsSavedData> TYPE = new SavedDataType<>(Hats.id(ID), HatsSavedData::new, CompoundTag.CODEC.xmap(HatsSavedData::fromTag, data -> data.write(new CompoundTag())), DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    public HashMap<UUID, PlayerHatData> playerHats = new HashMap<>();

    public static HatsSavedData get(MinecraftServer server)
    {
        HatsSavedData data = server.getDataStorage().computeIfAbsent(TYPE);
        if(data.playerHats.isEmpty())
        {
            data.importLegacy(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(ID + ".dat"));
        }
        return data;
    }

    private static HatsSavedData fromTag(CompoundTag tag)
    {
        HatsSavedData data = new HatsSavedData();
        data.read(tag);
        return data;
    }

    //Worlds last saved with the Forge version keep the hats in data/hats_save.dat
    private void importLegacy(Path file)
    {
        if(Files.exists(file))
        {
            try
            {
                read(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data"));
                setDirty();
                Hats.LOGGER.info("Imported the hats of {} players from {}", playerHats.size(), file);
            }
            catch(IOException e)
            {
                Hats.LOGGER.error("Could not import old hats save {}", file, e);
            }
        }
    }

    public void read(CompoundTag tag)
    {
        playerHats.clear();

        int count = tag.getIntOr("count", 0);
        for(int i = 0; i < count; i++)
        {
            PlayerHatData playerData = new PlayerHatData();
            playerData.read(tag.getCompoundOrEmpty("hats_" + i));

            if(playerData.owner != null)
            {
                playerHats.put(playerData.owner, playerData);
            }
        }
    }

    public CompoundTag write(CompoundTag tag)
    {
        tag.putInt("count", playerHats.size());

        int i = 0;
        for(PlayerHatData data : playerHats.values())
        {
            tag.put("hats_" + i, data.write(new CompoundTag()));
            i++;
        }

        return tag;
    }

    public static class PlayerHatData
    {
        public UUID owner;
        public int tokenCount;
        public ArrayList<HatPart> hatParts = new ArrayList<>();

        public PlayerHatData(){}

        public PlayerHatData(UUID owner)
        {
            this.owner = owner;
        }

        public void read(CompoundTag tag)
        {
            hatParts.clear();

            owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);

            tokenCount = tag.getIntOr("tokenCount", 0);

            int count = tag.getIntOr("partCount", 0);

            for(int i = 0; i < count; i++)
            {
                CompoundTag hatTag = tag.getCompoundOrEmpty("hat_" + i);
                HatPart part = new HatPart();
                part.read(hatTag);

                if(!part.name.isEmpty())
                {
                    hatParts.add(part);
                }
            }
        }

        public CompoundTag write(CompoundTag tag)
        {
            tag.store("owner", UUIDUtil.CODEC, owner);

            tag.putInt("tokenCount", tokenCount);

            tag.putInt("partCount", hatParts.size());

            for(int i = 0; i < hatParts.size(); i++)
            {
                HatPart part = hatParts.get(i);

                tag.put("hat_" + i, part.write(new CompoundTag()));
            }

            return tag;
        }
    }

    public static class HatPart
            implements Comparable<HatPart>
    {
        public static final Codec<HatPart> CODEC = CompoundTag.CODEC.xmap(HatPart::fromTag, part -> part.write(new CompoundTag()));
        public static final StreamCodec<FriendlyByteBuf, HatPart> STREAM_CODEC = StreamCodec.of((buf, part) -> buf.writeNbt(part.write(new CompoundTag())), buf -> {
            CompoundTag tag = buf.readNbt();
            return tag != null ? fromTag(tag) : new HatPart();
        });

        public String name = "";
        public int count = -1; //-1 = hasn't been decided yet
        public boolean isFavourite;
        public boolean isNew;
        public boolean isShowing;
        public float[] colouriser = new float[] { 0F, 0F, 0F, 0F }; //0 0 0 0 = no change to colours. goes up to 1 1 1 1 for black & invisible
        public float[] hsbiser = new float[] { 0F, 0F, 0F }; //0 0 0 = no change to colours. goes up to 1 1 1 HSB
        public boolean enchanted = false;
        public ArrayList<HatPart> hatParts = new ArrayList<>(); //yay infinite recursion

        public HatPart(){}

        public HatPart(String s)
        {
            name = s;
            count = 1;
        }

        public HatPart setNew()
        {
            isNew = true;
            return this;
        }

        public void copy(HatPart part)
        {
            name = part.name;
            count = part.count;
            isFavourite = part.isFavourite;
            isShowing = part.isShowing;
            isNew = part.isNew;
            colouriser = part.colouriser.clone();
            hsbiser = part.hsbiser.clone();
            enchanted = part.enchanted;

            hatParts.clear();
            for(HatPart hatPart : part.hatParts)
            {
                hatParts.add(hatPart.createCopy());
            }
        }

        public HatPart createCopy()
        {
            HatPart part = new HatPart();
            part.copy(this);
            return part;
        }

        public HatPart createRandom(RandomSource random)
        {
            HatPart part = new HatPart();
            part.copy(this);

            part.randomize(random);

            return part;
        }

        public HatPart get(HatPart part)
        {
            if(part.name.equals(name))
            {
                return this;
            }

            for(HatPart hatPart : hatParts)
            {
                HatPart accPart = hatPart.get(part);
                if(accPart != null)
                {
                    return accPart;
                }
            }

            return null;
        }

        public boolean remove(HatPart part)
        {
            if(hatParts.removeIf(hatPart -> part.name.equals(hatPart.name)))
            {
                return true;
            }
            else
            {
                for(HatPart hatPart : hatParts)
                {
                    if(hatPart.remove(part))
                    {
                        return true;
                    }
                }
            }
            return false;
        }

        public void randomize(RandomSource random)
        {
            this.count = 1;
            this.isShowing = true;

            for(int i = hatParts.size() - 1; i >= 0; i--)
            {
                if(random.nextBoolean()) //you LOST the coin toss
                {
                    hatParts.remove(i);
                }
            }

            for(HatPart hatPart : hatParts)
            {
                hatPart.randomize(random);
            }
        }

        public boolean isAHat()
        {
            return !name.isEmpty() && count >= 0;
        }

        public boolean hasNew()
        {
            boolean newStuff = isNew;
            if(!isNew)
            {
                for(HatPart hatPart : hatParts)
                {
                    newStuff = newStuff | hatPart.hasNew();
                }
            }
            return newStuff;
        }

        public HatPart setNoNew()
        {
            isNew = false;
            for(HatPart hatPart : hatParts)
            {
                hatPart.setNoNew();
            }
            return this;
        }

        public boolean hasFavourite()
        {
            boolean hasFav = isFavourite;
            if(!isFavourite)
            {
                for(HatPart hatPart : hatParts)
                {
                    hasFav = hasFav | hatPart.hasFavourite();
                }
            }
            return hasFav;
        }

        public HatPart setNoFavourite()
        {
            isFavourite = false;
            for(HatPart hatPart : hatParts)
            {
                hatPart.setNoFavourite();
            }
            return this;
        }

        public boolean add(HatPart part)
        {
            if(!name.isEmpty() && name.equals(part.name)) //we are the same my buddy, we are the same my friend.
            {
                count += part.count;

                if(count > 999999999)
                {
                    count = 999999999; //blame jackylam5
                }
                else if(count < 0)
                {
                    count = 0;
                }

                copyPersonalisation(part);

                ArrayList<HatPart> partParts = new ArrayList<>(part.hatParts);
                for(HatPart hatPart : hatParts) //look for matching accessories
                {
                    for(int i = partParts.size() - 1; i >= 0; i--)
                    {
                        if(hatPart.add(partParts.get(i))) //if it matches
                        {
                            partParts.remove(i);
                            break;
                        }
                    }
                }

                for(HatPart newPart : partParts)
                {
                    if(newPart.count > 0)
                    {
                        newPart.setNew();
                    }
                }

                hatParts.addAll(partParts); //add the accessories that don't match

                return true;
            }
            return false;
        }

        public boolean minusByOne(HatPart part)
        {
            if(!name.isEmpty() && name.equals(part.name)) //we are the same my buddy, we are the same my friend.
            {
                count -= 1;

                copyPersonalisation(part);

                ArrayList<HatPart> partParts = new ArrayList<>(part.hatParts);
                for(HatPart hatPart : hatParts) //look for matching accessories
                {
                    for(int i = partParts.size() - 1; i >= 0; i--)
                    {
                        if(hatPart.minusByOne(partParts.get(i)) && hatPart.count <= 0) //if it matches
                        {
                            partParts.remove(i);
                            break;
                        }
                    }
                }

                return true;
            }
            return false;
        }

        public boolean hasFullPart(HatPart part)
        {
            if(!name.isEmpty() && name.equals(part.name) && count >= part.count)
            {
                boolean flag = true;

                for(HatPart hatPart : part.hatParts)
                {
                    boolean has = false;
                    for(HatPart hatPart1 : hatParts)
                    {
                        if(hatPart1.hasFullPart(hatPart))
                        {
                            has = true;
                            break;
                        }
                    }

                    if(!has)
                    {
                        flag = false;
                        break;
                    }
                }

                return flag;
            }
            return false;
        }

        public boolean has(String partName) //this better already be lower case
        {
            if(name.toLowerCase(Locale.ROOT).contains(partName))
            {
                return true;
            }
            else
            {
                for(HatPart accessory : hatParts)
                {
                    if(accessory.has(partName))
                    {
                        return true;
                    }
                }
            }
            return false;
        }

        public void setCountOfAllTo(int count)
        {
            this.count = count;
            for(HatPart hatPart : hatParts)
            {
                hatPart.setCountOfAllTo(count);
            }
        }

        public void stripIfNameNotInList(ArrayList<String> names)
        {
            hatParts.removeIf(part -> !names.contains(part.name));
            for(HatPart hatPart : hatParts)
            {
                hatPart.stripIfNameNotInList(names);
            }
        }

        public boolean copyPersonalisation(HatPart part)
        {
            if(name.equals(part.name))
            {
                isFavourite = part.isFavourite;
                isNew = part.isNew;
                isShowing = part.isShowing;
                colouriser = part.colouriser.clone();
                hsbiser = part.hsbiser.clone();
                enchanted = part.enchanted;

                for(HatPart hatPart : hatParts)
                {
                    for(HatPart hatPart1 : part.hatParts)
                    {
                        hatPart.copyPersonalisation(hatPart1);
                    }
                }
                return true;
            }
            return false;
        }

        public void hideAll()
        {
            isShowing = false;
            for(HatPart hatPart : hatParts)
            {
                hatPart.hideAll();
            }
        }

        public int accessoriesUnlocked()
        {
            int count = 0;
            count += hatParts.size();
            for(HatPart hatPart : hatParts)
            {
                count += hatPart.accessoriesUnlocked();
            }
            return count;
        }

        public boolean hasUnlockedAccessory()
        {
            boolean flag = false;
            for(HatPart hatPart : hatParts)
            {
                if(!(hatPart.count == 0 && hatPart.hsbiser[2] == 1F) || hatPart.hasUnlockedAccessory())
                {
                    flag = true;
                    break;
                }
            }
            return flag;
        }

        public void read(CompoundTag tag)
        {
            name = tag.getStringOr("name", "");
            count = tag.getIntOr("count", 0);
            isFavourite = tag.getBooleanOr("isFavourite", false);

            isNew = tag.getBooleanOr("isNew", false);

            isShowing = tag.getBooleanOr("isShowing", false);

            colouriser = new float[] { tag.getFloatOr("clrR", 0F), tag.getFloatOr("clrG", 0F), tag.getFloatOr("clrB", 0F), tag.getFloatOr("clrA", 0F) };
            hsbiser = new float[] { tag.getFloatOr("hsbH", 0F), tag.getFloatOr("hsbS", 0F), tag.getFloatOr("hsbB", 0F) };
            enchanted = tag.getBooleanOr("enchanted", false);

            int count = tag.getIntOr("partCount", 0);

            hatParts.clear();
            for(int i = 0; i < count; i++)
            {
                CompoundTag partTag = tag.getCompoundOrEmpty("part_" + i);

                HatPart part = new HatPart();
                part.read(partTag);

                if(!part.name.isEmpty())
                {
                    hatParts.add(part);
                }
            }
        }

        public CompoundTag write(CompoundTag tag)
        {
            //Only write what isn't the default, every living entity saves and syncs one of these.
            tag.putString("name", name);
            tag.putInt("count", count);
            putFlag(tag, "isFavourite", isFavourite);
            putFlag(tag, "isNew", isNew);
            putFlag(tag, "isShowing", isShowing);

            putValue(tag, "clrR", colouriser[0]);
            putValue(tag, "clrG", colouriser[1]);
            putValue(tag, "clrB", colouriser[2]);
            putValue(tag, "clrA", colouriser[3]);

            putValue(tag, "hsbH", hsbiser[0]);
            putValue(tag, "hsbS", hsbiser[1]);
            putValue(tag, "hsbB", hsbiser[2]);

            putFlag(tag, "enchanted", enchanted);

            if(!hatParts.isEmpty())
            {
                tag.putInt("partCount", hatParts.size());
            }

            for(int i = 0; i < hatParts.size(); i++)
            {
                HatPart part = hatParts.get(i);

                tag.put("part_" + i, part.write(new CompoundTag()));
            }

            return tag;
        }

        private static void putFlag(CompoundTag tag, String key, boolean value)
        {
            if(value)
            {
                tag.putBoolean(key, true);
            }
        }

        private static void putValue(CompoundTag tag, String key, float value)
        {
            if(value != 0F)
            {
                tag.putFloat(key, value);
            }
        }

        public static HatPart fromTag(CompoundTag tag)
        {
            HatPart part = new HatPart();
            part.read(tag);
            return part;
        }

        @Override
        public int compareTo(HatPart o)
        {
            return name.compareTo(o.name);
        }

        public HatPart setModifier(HatPart modifier)
        {
            modify(modifier);
            return this;
        }

        public boolean modify(HatPart modifier) //returns true if this or any of it's children are the modifier
        {
            if(modifier == this)
            {
                return true;
            }

            if(name.equals(modifier.name))
            {
                copy(modifier);
                return true;
            }
            else
            {
                for(HatPart hatPart : hatParts)
                {
                    if(hatPart.modify(modifier))
                    {
                        return true;
                    }
                }
            }
            return false;
        }

        public void removeHiddenChildren()
        {
            hatParts.removeIf(part -> !part.isShowing);
            for(HatPart hatPart : hatParts)
            {
                hatPart.removeHiddenChildren();
            }
        }

        public void removeCountlessChildren()
        {
            hatParts.removeIf(hatPart -> hatPart.count <= 0);
            for(HatPart hatPart : hatParts)
            {
                hatPart.removeCountlessChildren();
            }
        }

        public void setBrightnessZero()
        {
            hsbiser[2] = 1F;

            for(HatPart hatPart : hatParts)
            {
                hatPart.setBrightnessZero();
            }
        }

    }
}
