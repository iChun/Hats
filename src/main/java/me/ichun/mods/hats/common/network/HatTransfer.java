package me.ichun.mods.hats.common.network;

import com.google.common.hash.Hashing;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Sends hat files from the server to the client, and vice versa.
 */
public class HatTransfer
{
    public static final int FRAGMENT_SIZE = 30000; //has to fit in the 32767 bytes of a serverbound custom payload
    private static final int MAX_FILE_SIZE = 2 * 1024 * 1024;
    private static final int MAX_FRAGMENTS = MAX_FILE_SIZE / FRAGMENT_SIZE + 1;

    private static final Pattern VALID_NAME = Pattern.compile("[^\\\\/:*?\"<>|\\p{Cntrl}]{1,200}\\.tbl"); //what's left is a file in the folder we put it in

    private static final Map<UUID, Partial> PARTIALS = new HashMap<>(); //by who's sending it. Fragments arrive in order.

    private static class Partial
    {
        private final String fileName;
        private final int total;
        private final ByteArrayOutputStream data = new ByteArrayOutputStream();
        private int next;

        private Partial(String fileName, int total)
        {
            this.fileName = fileName;
            this.total = total;
        }
    }

    public static void send(String fullName, Consumer<Payloads.HatFragment> sender)
    {
        HatInfo info = HatResourceHandler.getInfoFromFullName(fullName);
        if(info == null || info.project.saveFile == null)
        {
            return;
        }

        try
        {
            byte[] data = Files.readAllBytes(info.project.saveFile.toPath());
            if(data.length > MAX_FILE_SIZE)
            {
                Hats.LOGGER.warn("{} is too big to send.", info.project.saveFile);
                return;
            }

            int total = (data.length + FRAGMENT_SIZE - 1) / FRAGMENT_SIZE;
            for(int i = 0; i < total; i++)
            {
                sender.accept(new Payloads.HatFragment(info.project.saveFile.getName(), total, i, Arrays.copyOfRange(data, i * FRAGMENT_SIZE, Math.min(data.length, (i + 1) * FRAGMENT_SIZE))));
            }
        }
        catch(IOException e)
        {
            Hats.LOGGER.error("Error reading hat to send: {}", fullName, e);
        }
    }

    /**
     * @return true if this was the last piece of the file and we loaded the hat
     */
    public static synchronized boolean receive(Payloads.HatFragment fragment, UUID senderId, String origin)
    {
        if(!Hats.configServer.allowFileTransfer)
        {
            Hats.LOGGER.warn("Received file fragment from {} despite config being disabled.", origin);
            return false;
        }

        if(!VALID_NAME.matcher(fragment.fileName()).matches() || fragment.total() < 1 || fragment.total() > MAX_FRAGMENTS)
        {
            Hats.LOGGER.warn("Rejected invalid hat file from {}", origin);
            PARTIALS.remove(senderId);
            return false;
        }

        if(fragment.index() == 0)
        {
            PARTIALS.put(senderId, new Partial(fragment.fileName(), fragment.total()));
        }

        Partial partial = PARTIALS.get(senderId);
        if(partial == null || !partial.fileName.equals(fragment.fileName()) || partial.total != fragment.total() || partial.next != fragment.index())
        {
            PARTIALS.remove(senderId);
            return false;
        }

        partial.data.writeBytes(fragment.data());
        partial.next++;
        if(partial.next < partial.total)
        {
            return false;
        }

        PARTIALS.remove(senderId);
        return save(partial.fileName, partial.data.toByteArray(), origin);
    }

    public static synchronized void forget(UUID senderId)
    {
        PARTIALS.remove(senderId);
    }

    @SuppressWarnings("deprecation") //The hash is only used to tell files apart
    private static boolean save(String fileName, byte[] data, String origin)
    {
        if(HatResourceHandler.compileHatNames().contains(fileName.substring(0, fileName.length() - 4)))
        {
            return false; //we already have this, don't let others replace our hats.
        }

        Path folder = HatResourceHandler.getHatsDir().resolve("Received").resolve(origin.replaceAll("[^A-Za-z0-9_-]", "_")).resolve(Hashing.md5().hashBytes(data).toString());
        Path file = folder.resolve(fileName);
        try
        {
            Files.createDirectories(folder);
            Files.write(file, data);

            if(HatResourceHandler.loadSingularHat(file.toFile()))
            {
                HatHandler.allocateHatPools();
                return true;
            }

            Files.deleteIfExists(file); //not a hat
        }
        catch(IOException e)
        {
            Hats.LOGGER.error("Error writing received hat {} from {}", fileName, origin, e);
        }
        return false;
    }
}
