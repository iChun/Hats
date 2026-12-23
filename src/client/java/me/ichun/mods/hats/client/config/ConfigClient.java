package me.ichun.mods.hats.client.config;

import com.google.common.base.Splitter;
import me.ichun.mods.hats.common.config.JsonConfig;
import me.ichun.mods.hats.common.hats.sort.HatSorter;
import me.ichun.mods.hats.common.hats.sort.SortHandler;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

public class ConfigClient extends JsonConfig
{
    public int maxHatRenders = 200;
    public double hatChance = 0.1D; //only for servers without the mod
    public int hatUnlockString = 0;

    public boolean shownTutorial = false;
    public boolean newHatToast = true;
    public boolean disableHatNameRenderInHatSelector = false;
    public boolean invisibleEntityInHatSelector = false;
    public boolean disableClientOnlyModeWarning = false;
    public int hatLauncherRandomHatSpeed = 5;

    public List<String> filterSorterConfig = new ArrayList<>(List.of("filterUndiscovered", "sorterFavourite", "sorterRarity:inverse", "sorterAlphabetical"));

    //======================================================//

    private static final Splitter ON_COLON = Splitter.on(":").trimResults().omitEmptyStrings();

    public transient ArrayList<HatSorter> filterSorters = new ArrayList<>();

    public static ConfigClient load()
    {
        ConfigClient config = load(ConfigClient.class, new ConfigClient());
        config.onConfigLoaded();
        return config;
    }

    @Override
    protected String fileName()
    {
        return "client.json";
    }

    @Override
    public void onConfigLoaded()
    {
        hatUnlockString = Mth.clamp(hatUnlockString, 0, 5);
        hatLauncherRandomHatSpeed = Math.max(1, hatLauncherRandomHatSpeed);

        filterSorters.clear();
        for(String s : filterSorterConfig)
        {
            List<String> split = ON_COLON.splitToList(s);
            if(!split.isEmpty() && SortHandler.SORTERS.containsKey(split.getFirst()))
            {
                HatSorter sorter = SortHandler.SORTERS.get(split.getFirst()).get();
                sorter.isInverse = split.size() >= 2 && split.get(1).equals("inverse");
                filterSorters.add(sorter);
            }
        }
    }
}
