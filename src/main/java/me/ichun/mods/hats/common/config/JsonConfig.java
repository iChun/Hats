package me.ichun.mods.hats.common.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import me.ichun.mods.hats.common.Hats;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A config that is a json file in config/hats. Every non-transient field is an option.
 */
public abstract class JsonConfig
{
    protected static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    protected abstract String fileName();

    public abstract void onConfigLoaded();

    protected static <T extends JsonConfig> T load(Class<T> clz, T defaults)
    {
        Path file = path(defaults);
        T config = defaults;
        if(Files.exists(file))
        {
            try(Reader reader = Files.newBufferedReader(file))
            {
                T read = GSON.fromJson(reader, clz);
                if(read != null)
                {
                    config = read;
                }
            }
            catch(IOException | JsonParseException e)
            {
                Hats.LOGGER.error("Error reading {}, using the default config.", file, e);
                return defaults; //don't overwrite the file, someone probably just missed a comma.
            }
        }
        config.save();
        return config;
    }

    public void save()
    {
        Path file = path(this);
        try
        {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(this) + "\n");
        }
        catch(IOException e)
        {
            Hats.LOGGER.error("Error saving {}", file, e);
        }
    }

    private static Path path(JsonConfig config)
    {
        return FabricLoader.getInstance().getConfigDir().resolve(Hats.MOD_ID).resolve(config.fileName());
    }
}
