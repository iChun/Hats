package me.ichun.mods.hats.common.config;

import com.google.gson.JsonParseException;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.hats.EnumRarity;
import me.ichun.mods.hats.common.hats.HatHandler;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * The server's config. Clients use the one the server sends them while they're connected.
 */
public class ConfigServer extends JsonConfig
{
    //Hat randomisation
    public String randSeed = ""; //An empty string denotes a seed that is not set yet.
    public double hatChance = 0.1D; //10% chance
    public List<String> entityOverrideChance = new ArrayList<>(); //"minecraft:pig,100"
    public List<String> disabledMobs = new ArrayList<>();
    public List<Integer> rarityWeight = new ArrayList<>(List.of(21, 13, 8, 5, 3)); //Common, Uncommon, Rare, Epic, Legendary
    public List<Integer> rarityCost = new ArrayList<>(List.of(10, 20, 40, 70, 110));
    public double bossHatChanceBonus = 0.1D;
    public double bossRarityBonus = 0.2D;

    //Gameplay
    public boolean allowFileTransfer = true;
    public double accessoryCostMultiplier = 1.5D;
    public int enabledGuiStyle = 2; //0 = disabled, 1 = simple, 2 = fancy
    public boolean sendNewHatToastPrompt = true;
    public boolean enableCreativeModeHatHunting = false;
    public boolean mobHatTakeover = true;
    public int hatEntityLifespan = 6000;
    public boolean hatLauncherReplacesPlayerHat = true;
    public boolean hatLauncherDoesNotRemoveHatFromInventory = true;

    //======================================================//

    public transient HashMap<Identifier, Integer> entityOverrideChanceParsed = new HashMap<>();

    public transient ArrayList<Double> rarityMeasure = new ArrayList<>();
    public transient ArrayList<Double> rarityIndividual = new ArrayList<>();

    public transient EnumMap<EnumRarity, Integer> tokensByRarity = new EnumMap<>(EnumRarity.class);

    public static ConfigServer load()
    {
        ConfigServer config = load(ConfigServer.class, new ConfigServer());
        if(config.randSeed == null || config.randSeed.isEmpty())
        {
            config.randSeed = UUID.randomUUID().toString();
            config.save();
        }
        return config;
    }

    @Override
    protected String fileName()
    {
        return "server.json";
    }

    public String toJson()
    {
        return GSON.toJson(this);
    }

    public static @Nullable ConfigServer fromJson(String json)
    {
        try
        {
            return GSON.fromJson(json, ConfigServer.class);
        }
        catch(JsonParseException e)
        {
            Hats.LOGGER.error("Server sent an invalid config", e);
            return null;
        }
    }

    @Override
    public synchronized void onConfigLoaded()
    {
        hatChance = Mth.clamp(hatChance, 0D, 1D);
        bossHatChanceBonus = Mth.clamp(bossHatChanceBonus, 0D, 1D);
        bossRarityBonus = Mth.clamp(bossRarityBonus, 0D, 1D);
        accessoryCostMultiplier = Math.max(0D, accessoryCostMultiplier);
        hatEntityLifespan = Math.max(0, hatEntityLifespan);

        parseOverrideChance();

        EnumRarity[] rarities = EnumRarity.values();

        //Calculate the rarities
        List<Integer> weights = perRarity("rarityWeight", rarityWeight);
        int total = weights.stream().mapToInt(Integer::intValue).sum();
        if(total == 0)
        {
            Hats.LOGGER.warn("We can't have 0 weight! Forcing 1 weight to COMMON");
            weights.set(0, 1);
            total = 1;
        }

        rarityMeasure.clear();
        rarityIndividual.clear();
        double stack = 0;
        for(int weight : weights)
        {
            stack += weight;
            rarityIndividual.add(weight / (double)total);
            rarityMeasure.add(stack / total);
        }

        //Calculate coin costs
        tokensByRarity.clear();
        List<Integer> costs = perRarity("rarityCost", rarityCost);
        for(int i = 0; i < rarities.length; i++)
        {
            tokensByRarity.put(rarities[i], costs.get(i));
        }

        HatHandler.allocateHatPools();
    }

    private static List<Integer> perRarity(String option, @Nullable List<Integer> values)
    {
        int count = EnumRarity.values().length;
        if(values == null || values.size() != count)
        {
            Hats.LOGGER.warn("{} doesn't have (exactly) {} values! Any shortage will be replaced with 0", option, count);
        }

        List<Integer> result = new ArrayList<>();
        for(int i = 0; i < count; i++)
        {
            Integer value = values != null && i < values.size() ? values.get(i) : null;
            result.add(value != null ? Math.max(0, value) : 0);
        }
        return result;
    }

    private void parseOverrideChance()
    {
        entityOverrideChanceParsed.clear();

        for(String s : entityOverrideChance)
        {
            String[] split = s.split(",");
            try
            {
                Identifier id = split.length == 2 ? Identifier.tryParse(split[0].trim()) : null;
                int chance = id != null ? Integer.parseInt(split[1].trim()) : -1;
                if(chance >= 0 && chance <= 100)
                {
                    entityOverrideChanceParsed.put(id, chance);
                    continue;
                }
            }
            catch(NumberFormatException ignored){}
            Hats.LOGGER.warn("Ignoring invalid entityOverrideChance: {}", s);
        }
    }
}
