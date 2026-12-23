package me.ichun.mods.hats.common.head;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import me.ichun.mods.hats.common.Hats;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where hats go on a mob. Most mobs don't need an entry, the client finds the head by looking at the mob's model.
 * hats_heads.json in the mod has the exceptions, config/hats/heads.json can add to or replace them.
 */
public class MobHeads
{
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final TypeToken<LinkedHashMap<String, Entry>> TYPE = new TypeToken<>() {};
    private static final Entry DEFAULT = new Entry(false, false, List.of(new Spot(null, null, null, 0F, 0F)));

    private static final Map<String, Entry> BUILT_IN = new LinkedHashMap<>();
    private static final Map<String, Entry> CONFIGURED = new LinkedHashMap<>();
    private static volatile Map<String, Entry> fromServer = Map.of();

    public record Entry(boolean disabled, boolean boss, @Nullable List<Spot> heads)
    {
        public List<Spot> spots()
        {
            return heads != null && !heads.isEmpty() ? heads : DEFAULT.heads;
        }
    }

    /**
     * @param part path of the model part, separated by /. null to look for the head.
     * @param offset the top centre of the head, in pixels from the part's pivot. null to calculate it from the part.
     * @param scale 1 is the size of a player head. null to calculate it from the part.
     */
    public record Spot(@Nullable String part, float @Nullable [] offset, @Nullable Float scale, float pitch, float yaw) {}

    public static void load()
    {
        try(InputStream in = MobHeads.class.getResourceAsStream("/hats_heads.json"))
        {
            BUILT_IN.putAll(read(new InputStreamReader(in, StandardCharsets.UTF_8)));
        }
        catch(IOException e)
        {
            Hats.LOGGER.error("Error reading hats_heads.json", e);
        }

        Path file = FabricLoader.getInstance().getConfigDir().resolve(Hats.MOD_ID).resolve("heads.json");
        try
        {
            if(Files.exists(file))
            {
                try(Reader reader = Files.newBufferedReader(file))
                {
                    CONFIGURED.putAll(read(reader));
                }
            }
            else
            {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "{}\n");
            }
        }
        catch(IOException | JsonParseException e)
        {
            Hats.LOGGER.error("Error reading {}", file, e);
        }
    }

    private static Map<String, Entry> read(Reader reader)
    {
        Map<String, Entry> entries = GSON.fromJson(reader, TYPE);
        if(entries == null)
        {
            return Map.of();
        }
        entries.values().removeIf(entry -> entry == null || entry.spots().stream().anyMatch(spot -> spot == null || spot.offset != null && spot.offset.length != 3));
        return entries;
    }

    public static String configuredAsJson()
    {
        return GSON.toJson(CONFIGURED);
    }

    public static void setFromServer(@Nullable String json)
    {
        try
        {
            fromServer = json != null ? read(new java.io.StringReader(json)) : Map.of();
        }
        catch(JsonParseException e)
        {
            Hats.LOGGER.error("Server sent invalid heads", e);
        }
    }

    public static Entry get(EntityType<?> type)
    {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        Entry entry = CONFIGURED.get(id);
        if(entry == null)
        {
            entry = fromServer.get(id);
        }
        if(entry == null)
        {
            entry = BUILT_IN.get(id);
        }
        return entry != null ? entry : DEFAULT;
    }
}
