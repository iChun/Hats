package me.ichun.mods.hats.common.hats.sort;

import me.ichun.mods.hats.common.world.HatsSavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Supplier;

public class SortHandler
{
    public static HashMap<String, Supplier<HatSorter>> SORTERS = new HashMap<String, Supplier<HatSorter>>() {{
        put("filterContributor", FilterContributor::new);
        put("filterHas", FilterHas::new);
        put("filterHasAccessories", FilterHasAccessories::new);
        put("filterNotFavourite", FilterNotFavourite::new);
        put("filterUndiscovered", FilterUndiscovered::new);

        put("sorterAlphabetical", SorterAlphabetical::new); //This is the only sorter that doesn't create a new category to sort.
        put("sorterCount", SorterCount::new);
        put("sorterDiscovered", SorterDiscovered::new);
        put("sorterFavourite", SorterFavourite::new);
        put("sorterRarity", SorterRarity::new);
    }};

    public static void sort(ArrayList<HatSorter> sorters, List<?> hats, boolean allowFilter)
    {
        for(HatSorter sorter : sorters)
        {
            if(!allowFilter && sorter.isFilter())
            {
                continue;
            }
            sorter.sortRecursive(hats);
        }

        ArrayList newHats = new ArrayList();
        digForHats(newHats, hats);

        hats.clear();
        hats.addAll(newHats);
    }

    private static void digForHats(ArrayList<HatsSavedData.HatPart> finalHatList, List<?> listOfHats)
    {
        for(Object listOfHat : listOfHats)
        {
            if(listOfHat instanceof List)
            {
                digForHats(finalHatList, (List<?>)listOfHat);
            }
            else if(listOfHat instanceof HatsSavedData.HatPart)
            {
                finalHatList.add((HatsSavedData.HatPart)listOfHat);
            }
        }
    }
}
