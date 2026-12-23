package me.ichun.mods.hats.common.hats;

import com.google.common.base.Splitter;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.tabula.Project;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class HatResourceHandler
{
    //Make it concurrent just in case we need to reload hats on client whilst integrated server is accessing?? Just in case
    public static final ConcurrentHashMap<String, HatInfo> HATS = new ConcurrentHashMap<>(); //Our reliance on Tabula is staggering.
    private static final ArrayList<HatInfo> HAT_ACCESSORIES = new ArrayList<>(); //Only used when loading all the hats.

    public static ArrayList<HatsSavedData.HatPart> HAT_PARTS = new ArrayList<>();

    private static Path hatsDir;
    private static boolean init;
    public static synchronized boolean init()
    {
        if(!init)
        {
            init = true;

            try
            {
                hatsDir = FabricLoader.getInstance().getGameDir().resolve("mods").resolve(Hats.MOD_ID);
                Files.createDirectories(hatsDir);

                Path extractedMarker = hatsDir.resolve("files.extracted");
                if(!Files.exists(extractedMarker)) //presume we haven't extracted anything yet
                {
                    Hats.LOGGER.info("Extracted {} Hat files.", extractHats());

                    Files.writeString(extractedMarker, "");
                }
            }
            catch(IOException e)
            {
                Hats.LOGGER.fatal("Error initialising Hats resources!", e);
                return false;
            }
        }
        return init;
    }

    public static int extractHats() throws IOException //returns the number of files
    {
        InputStream in = Hats.class.getResourceAsStream("/hats.zip");
        if(in == null)
        {
            throw new IOException("hats.zip is missing from the mod");
        }

        int count = 0;
        try(ZipInputStream zip = new ZipInputStream(in))
        {
            ZipEntry entry;
            while((entry = zip.getNextEntry()) != null)
            {
                Path target = hatsDir.resolve(entry.getName()).normalize();
                if(entry.isDirectory() || !target.startsWith(hatsDir.normalize()))
                {
                    continue;
                }
                Files.createDirectories(target.getParent());
                Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING);
                count++;
            }
        }
        return count;
    }

    public static Path getHatsDir()
    {
        return hatsDir;
    }

    public static synchronized void loadAllHats()
    {
        HATS.clear();
        HAT_ACCESSORIES.clear();

        int count = 0;
        try
        {
            List<Path> files;
            try(Stream<Path> stream = Files.walk(getHatsDir()))
            {
                files = stream.filter(p -> p.getFileName().toString().endsWith(".tbl")).sorted().toList();
            }
            for(Path file : files)
            {
                if(readHat(file.toFile()))
                {
                    count++;
                }
            }
        }
        catch(IOException e)
        {
            Hats.LOGGER.error("Error loading Hat files.", e);
        }

        int accessoryCount = HAT_ACCESSORIES.size();

        accessoriseHatInfos();

        int hatCount = HATS.size();

        HAT_PARTS = getAllHatsAsHatParts(1);

        Hats.LOGGER.info("Loaded {} files. {} hats, {} accessories.", count, hatCount, accessoryCount);
    }

    public static synchronized boolean loadSingularHat(File file)
    {
        if(file.getName().endsWith(".tbl") && readHat(file))
        {
            accessoriseHatInfos();

            HAT_PARTS = getAllHatsAsHatParts(1);

            Hats.LOGGER.info("Loaded hat: {}", file);

            return true;
        }
        return false;
    }

    public static boolean readHat(File file)
    {
        Project project;
        try
        {
            project = Project.read(file);
        }
        catch(IOException e)
        {
            Hats.LOGGER.warn("Error reading Tabula file: {}", file, e);
            return false;
        }

        if(project.textureBytes == null)
        {
            Hats.LOGGER.warn("Tabula file has no texture, rejecting: {}", file);
            return false;
        }

        String hatName = file.getName().substring(0, file.getName().length() - 4);

        HatInfo hatInfo;
        try
        {
            hatInfo = createHatInfoFor(hatName, project);
        }
        catch(RuntimeException e)
        {
            Hats.LOGGER.warn("Tabula file is malformed, rejecting: {}", file, e);
            return false;
        }

        if(hatInfo.accessoryFor == null) //it is a base had
        {
            HATS.put(hatName, hatInfo);
        }
        else
        {
            HAT_ACCESSORIES.add(hatInfo);
        }

        return true;
    }

    private static HatInfo createHatInfoFor(String name, Project project)
    {
        return new HatInfo(name, project);
    }

    public static void accessoriseHatInfos()
    {
        HashMap<String, ArrayList<HatInfo>> accessoriesByHat = new HashMap<>();
        for(HatInfo hatAccessory : HAT_ACCESSORIES)
        {
            accessoriesByHat.computeIfAbsent(hatAccessory.accessoryFor, k -> new ArrayList<>()).add(hatAccessory);
        }

        accessoriesByHat.forEach((hatName, hatInfos) -> {
            if(HATS.containsKey(hatName))
            {
                HATS.get(hatName).accessorise(hatInfos);

                if(!hatInfos.isEmpty())
                {
                    for(HatInfo orphan : hatInfos)
                    {
                        Hats.LOGGER.warn("We couldn't find the hat parent for {}", orphan.project.saveFile);
                    }
                }
            }
            else
            {
                for(HatInfo orphan : hatInfos)
                {
                    Hats.LOGGER.warn("We couldn't find the hat base for {}", orphan.project.saveFile);
                }
            }
        });

        HAT_ACCESSORIES.clear(); //we don't need you anymore
    }

    public static HatInfo getInfo(HatsSavedData.HatPart part)
    {
        return HATS.get(part.name);
    }

    public static ArrayList<HatsSavedData.HatPart> getAllHatsAsHatParts(int count)
    {
        ArrayList<HatsSavedData.HatPart> hatParts = new ArrayList<>();
        HATS.forEach((s, info) -> hatParts.add(info.getAsHatPart(count)));
        return hatParts;
    }

    public static void combineLists(ArrayList<HatsSavedData.HatPart> primary, ArrayList<HatsSavedData.HatPart> secondary)
    {
        for(HatsSavedData.HatPart invPart : secondary)
        {
            for(HatsSavedData.HatPart hatPart : primary)
            {
                if(hatPart.add(invPart))
                {
                    break;
                }
            }
        }
    }

    public static HashSet<String> compileHatNames()
    {
        HashSet<String> names = new HashSet<>();
        HATS.forEach((s, info) -> info.addFullNames(names));
        return names;
    }

    public static HatInfo getInfoFromFullName(String name)
    {
        Splitter ON_COLON = Splitter.on(":").trimResults().omitEmptyStrings();
        Splitter ON_PIPE = Splitter.on("|").trimResults().omitEmptyStrings();

        List<String> names = ON_COLON.splitToList(name);
        if(names.size() == 1) //is a base hat
        {
            return HATS.get(names.get(0));
        }
        else if(names.size() == 2)
        {
            HatInfo parentInfo = HATS.get(names.get(0));
            if(parentInfo != null)
            {
                List<String> accNames = ON_PIPE.splitToList(names.get(1));
                if(!accNames.isEmpty())
                {
                    return parentInfo.getInfoFor(accNames.get(accNames.size() - 1));
                }
            }
        }
        return null;
    }

}
