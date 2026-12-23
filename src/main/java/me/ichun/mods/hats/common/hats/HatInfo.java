package me.ichun.mods.hats.common.hats;

import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.head.MobHeads;
import me.ichun.mods.hats.common.tabula.Project;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.stream.Collectors;

public class HatInfo
        implements Comparable<HatInfo>
{
    private static final UUID MINI_ME_UUID = UUID.fromString("DEADBEEF-DEAD-BEEF-DEAD-DEADBEEFD00D");

    public final String name;
    public final Project project;
    public final ArrayList<HatInfo> accessories = new ArrayList<>();
    public final ArrayList<String> hideParent = new ArrayList<>();
    public final ArrayList<Project.Part> allParts = new ArrayList<>();

    private EnumRarity rarity; //Config synching should set this for the client
    private int worth = -1;

    public String forcedPool;
    public int forcedWorth = -1;
    public EnumRarity forcedRarity;

    public UUID contributorUUID;

    public String description;

    public String accessoryFor;
    public ArrayList<String> accessoryLayer = new ArrayList<>();
    public String accessoryParent;

    public HatInfo(String name, Project project) //TODO head top/eye analyser for HeadInfo
    {
        this.name = name;
        this.project = project;
        this.project.name = name;
        this.allParts.addAll(this.project.getAllParts()); //yay optimising?

        findMeta();
    }

    public String getDisplayName()
    {
        return (contributorUUID != null ? ChatFormatting.AQUA : getRarity().getColour()).toString() + name;
    }

    public EnumRarity getRarity()
    {
        if(rarity == null)
        {
            if(forcedRarity != null)
            {
                rarity = forcedRarity;
            }
            else
            {
                Random rand = new Random(Math.abs((Hats.configServer.randSeed + getFullName()).hashCode()) * 154041013L); //Chat contributed random

                rarity = HatHandler.getRarityForChance(rand.nextDouble());
            }
        }

        return rarity;
    }

    public void setRarity(EnumRarity rarity)
    {
        this.rarity = rarity;
    }

    public int getWorth()
    {
        if(worth < 0)
        {
            int value = Hats.configServer.tokensByRarity.get(getRarity());
            if(accessoryFor != null)
            {
                value = (int)Math.ceil(Hats.configServer.accessoryCostMultiplier * value);
            }
            worth = value;
        }
        return worth;
    }

    private void findMeta()
    {
        for(String note : this.project.notes)
        {
            if(note.startsWith("hats-rarity:"))
            {
                try
                {
                    forcedRarity = EnumRarity.valueOf(note.substring("hats-rarity:".length()).trim().toUpperCase(Locale.ROOT));
                }
                catch(IllegalArgumentException e)
                {
                    Hats.LOGGER.error("Cannot find Hat Rarity of {}", name);
                }
            }
            else if(note.startsWith("hats-pool:"))
            {
                forcedPool = note.substring("hats-pool:".length()).trim();
            }
            else if(note.startsWith("hats-worth:"))
            {
                try
                {
                    forcedWorth = Integer.parseInt(note.substring("hats-worth:".length()).trim());
                }
                catch(NumberFormatException e)
                {
                    Hats.LOGGER.error("Error parsing forced worth of hat: \"{}\" from project: {}", note, this.project.saveFile);
                }
            }
            else if(note.startsWith("hats-contributor-uuid:"))
            {
                try
                {
                    contributorUUID = UUID.fromString(note.substring("hats-contributor-uuid:".length()).trim());
                }
                catch(IllegalArgumentException e)
                {
                    Hats.LOGGER.error("Invalid contributor UUID of {}", name);
                }
            }
            else if(note.startsWith("hats-contributor-mini-me:"))
            {
                if(contributorUUID == null) contributorUUID = MINI_ME_UUID;
            }
            else if(note.startsWith("hats-accessory:"))
            {
                accessoryFor = note.substring("hats-accessory:".length()).trim();
            }
            else if(note.startsWith("hats-accessory-layer:"))
            {
                accessoryLayer.add(note.substring("hats-accessory-layer:".length()).trim());
            }
            else if(note.startsWith("hats-accessory-parent:"))
            {
                accessoryParent = note.substring("hats-accessory-parent:".length()).trim();
            }
            else if(note.startsWith("hats-accessory-hide-parent-part:"))
            {
                hideParent.add(note.substring("hats-accessory-hide-parent-part:".length()).trim());
            }
            else if(note.startsWith("hats-description:"))
            {
                description = note.substring("hats-description:".length()).trim();
            }
            else if(note.startsWith("hat"))
            {
                Hats.LOGGER.warn("We found a hats meta we don't understand: {} in Project: {}", note, project.saveFile);
            }
        }
    }

    public void accessorise(ArrayList<HatInfo> newAccessories)
    {
        //take the accessories if the parent is null or is our name. The base calls this first, and will take all the null ones. We then pass on the list to the children to nab as they need.
        accessories.addAll(newAccessories.stream().filter(info -> info.accessoryParent == null || info.accessoryParent.equals(name)).collect(Collectors.toList()));
        newAccessories.removeAll(accessories);

        if(forcedWorth >= 0)
        {
            worth = forcedWorth;
        }

        for(HatInfo accessory : accessories)
        {
            accessory.accessorise(newAccessories);
        }
    }

    public String getDisplayNameFor(String accessoryName)
    {
        HatInfo info = getInfoFor(accessoryName);
        return info != null ? info.getDisplayName() : null;
    }

    public HatInfo getInfoFor(String accessoryName)
    {
        if(accessoryName.equals(name))
        {
            return this;
        }
        else
        {
            for(HatInfo accessory : accessories)
            {
                HatInfo s = accessory.getInfoFor(accessoryName);
                if(s != null)
                {
                    return s;
                }
            }
        }
        return null;
    }

    public int getWorthFor(String accessoryName, int bonus)
    {
        if(accessoryName.equals(name))
        {
            return getWorth() + bonus;
        }
        else
        {
            for(HatInfo accessory : accessories)
            {
                int s = accessory.getWorthFor(accessoryName, getWorth() + bonus);
                if(s > 0)
                {
                    return s;
                }
            }
        }
        return -1;
    }

    public HatsSavedData.HatPart getAsHatPart(int count)
    {
        HatsSavedData.HatPart part = new HatsSavedData.HatPart(name);
        part.isShowing = true;
        part.count = count;
        for(HatInfo accessory : accessories)
        {
            HatsSavedData.HatPart childPart = accessory.getAsHatPart(count);
            childPart.isShowing = false; //the function sets is as true
            part.hatParts.add(childPart);
        }
        return part;
    }

    public HatsSavedData.HatPart getFromList(ArrayList<String> names, int count)
    {
        HatsSavedData.HatPart hatPart = getAsHatPartShowingAll(count);
        hatPart.stripIfNameNotInList(names);
        return hatPart;
    }

    private HatsSavedData.HatPart getAsHatPartShowingAll(int count)
    {
        HatsSavedData.HatPart part = new HatsSavedData.HatPart(name);
        part.isShowing = true;
        part.count = count;
        for(HatInfo accessory : accessories)
        {
            HatsSavedData.HatPart childPart = accessory.getAsHatPartShowingAll(count);
            part.hatParts.add(childPart);
        }
        return part;
    }

    @Override
    public int compareTo(HatInfo o)
    {
        return name.compareTo(o.name);
    }

    public String getFullName()
    {
        StringBuilder sb = new StringBuilder();
        if(accessoryFor != null)
        {
            sb.append(accessoryFor);
            sb.append(":");
        }
        if(accessoryParent != null)
        {
            sb.append(accessoryParent);
            sb.append("|");
        }
        sb.append(name);

        return sb.toString();
    }

    public void addFullNames(HashSet<String> names)
    {
        names.add(getFullName());

        for(HatInfo accessory : accessories)
        {
            accessory.addFullNames(names);
        }
    }

    public void addNameWithOrigin(ArrayList<String> names, String origin)
    {
        names.add(origin + ":" + name);

        for(HatInfo accessory : accessories)
        {
            accessory.addNameWithOrigin(names, origin);
        }
    }

    public void assignAccessoriesToPart(HatsSavedData.HatPart hatPart, LivingEntity ent)
    {
        ArrayList<HatInfo> spawningAccessories = new ArrayList<>();
        HashMap<String, ArrayList<HatInfo>> conflicts = new HashMap<>();
        for(HatInfo accessory : accessories)
        {
            double accChance = Hats.configServer.rarityIndividual.get(accessory.getRarity().ordinal()); //calling getRarity sets the accessory's rarity.

            Random rand = new Random(Math.abs((Hats.configServer.randSeed + ent.getUUID() + accessory.getFullName()).hashCode()) * 53579997854L); //Chat contributed random
            if(MobHeads.get(ent.getType()).boss())
            {
                accChance += Hats.configServer.bossRarityBonus;
            }

            if(rand.nextDouble() < accChance) //spawn the accessory
            {
                spawningAccessories.add(accessory);
                if(!accessory.accessoryLayer.isEmpty()) //look for conflicts for accessories  that already got to spawn
                {
                    for(String layer : accessory.accessoryLayer)
                    {
                        conflicts.computeIfAbsent(layer, k -> new ArrayList<>()).add(accessory);
                    }
                }
            }
        }

        //if there are no conflicts, remove
        conflicts.entrySet().removeIf(entry -> entry.getValue().size() <= 1);

        for(ArrayList<HatInfo> conflictAccessories : conflicts.values())
        {
            Random rand = new Random(Math.abs((Hats.configServer.randSeed + ent.getUUID() + getFullName()).hashCode()) * 53579997854L);
            while(conflictAccessories.size() > 1)
            {
                HatInfo acc = conflictAccessories.get(rand.nextInt(conflictAccessories.size()));// YOU LOST THE COIN TOSS
                spawningAccessories.remove(acc);
                conflictAccessories.remove(acc);
            }
        }

        for(HatInfo accessory : spawningAccessories)
        {
            HatsSavedData.HatPart accToSpawn = new HatsSavedData.HatPart(accessory.name);
            accToSpawn.isShowing = true;
            hatPart.hatParts.add(accToSpawn);

            accessory.assignAccessoriesToPart(accToSpawn, ent);
        }
    }

    /**
     * The hat's extents in pixels, with everything that shows on the given part: x min, x max, y min, y max, z min, z max
     */
    public float[] getDimensions(HatsSavedData.HatPart hatPart)
    {
        if(!isVisible(hatPart))
        {
            return new float[] { 0F, 0F, 0F, 0F, 0F, 0F };
        }

        float x1 = 10000;
        float x2 = -10000;
        float z1 = 10000;
        float z2 = -10000;

        float y1 = 10000;
        float y2 = -10000;


        for(Project.Part part : allParts)
        {
            for(Project.Box box : part.boxes)
            {
                if(part.rotPX + box.posX < x1) //lowest point
                {
                    x1 = part.rotPX + box.posX;
                }
                if(part.rotPX + box.posX + box.dimX > x2) //highest point
                {
                    x2 = part.rotPX + box.posX + box.dimX;
                }
                if(part.rotPZ + box.posZ < z1) //lowest point
                {
                    z1 = part.rotPZ + box.posZ;
                }
                if(part.rotPZ + box.posZ + box.dimZ > z2) //highest point
                {
                    z2 = part.rotPZ + box.posZ + box.dimZ;
                }

                if(part.rotPY + box.posY < y1) //lowest point
                {
                    y1 = part.rotPY + box.posY;
                }
                if(part.rotPY + box.posY + box.dimY > y2) //highest point
                {
                    y2 = part.rotPY + box.posY + box.dimY;
                }
            }
        }

        float[] dims = new float[] { x1, x2, y1, y2, z1, z2 };

        for(HatInfo accessory : accessories)
        {
            HatsSavedData.HatPart accPart = findVisible(accessory, hatPart);
            if(accPart == null)
            {
                continue;
            }

            float[] accDims = accessory.getDimensions(accPart);

            for(int i = 0; i < accDims.length; i++)
            {
                if(i % 2 == 0)
                {
                    if(accDims[i] < dims[i])
                    {
                        dims[i] = accDims[i];
                    }
                }
                else
                {
                    if(accDims[i] > dims[i])
                    {
                        dims[i] = accDims[i];
                    }
                }
            }
        }

        return dims;
    }

    public static boolean isVisible(HatsSavedData.HatPart hatPart)
    {
        return hatPart.count >= 0 && hatPart.isShowing;
    }

    public static HatsSavedData.@Nullable HatPart findVisible(HatInfo accessory, HatsSavedData.HatPart parent) //null if the parent doesn't show this accessory
    {
        for(HatsSavedData.HatPart hatPart : parent.hatParts)
        {
            if(hatPart.name.equals(accessory.name) && isVisible(hatPart))
            {
                return hatPart;
            }
        }
        return null;
    }

    public void resetRarity()
    {
        rarity = null;
        worth = forcedWorth;

        for(HatInfo accessory : accessories)
        {
            accessory.resetRarity();
        }
    }
}
