package me.ichun.mods.hats.common.tabula;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The parts of a Tabula project (.tbl, project version 5) that a hat needs. Field names match the json in the file.
 */
public class Project
{
    public static final int MIN_VERSION = 5;
    private static final int MAX_ENTRY_SIZE = 8 * 1024 * 1024;
    private static final Gson GSON = new Gson();

    public String name;
    public String author = "";
    public int projVersion;
    public ArrayList<String> notes = new ArrayList<>();

    public int texWidth = 64;
    public int texHeight = 32;

    public ArrayList<Part> parts = new ArrayList<>();

    public transient File saveFile;
    public transient byte[] textureBytes;

    public static Project read(File file) throws IOException
    {
        try(ZipFile zip = new ZipFile(file))
        {
            ZipEntry model = zip.getEntry("model.json");
            if(model == null)
            {
                throw new IOException("No model.json");
            }

            Project project;
            try(InputStream in = zip.getInputStream(model))
            {
                project = GSON.fromJson(new String(in.readNBytes(MAX_ENTRY_SIZE), StandardCharsets.UTF_8), Project.class);
            }
            catch(JsonParseException e)
            {
                throw new IOException("Invalid model.json", e);
            }

            if(project == null || project.projVersion < MIN_VERSION)
            {
                throw new IOException("Unsupported Tabula version, please resave the file with Tabula 8 or newer");
            }

            ZipEntry texture = zip.getEntry("texture.png");
            if(texture != null)
            {
                try(InputStream in = zip.getInputStream(texture))
                {
                    project.textureBytes = in.readNBytes(MAX_ENTRY_SIZE);
                }
            }

            project.saveFile = file;
            return project;
        }
    }

    public ArrayList<Part> getAllParts()
    {
        ArrayList<Part> all = new ArrayList<>();
        collect(parts, all);
        return all;
    }

    private static void collect(ArrayList<Part> parts, ArrayList<Part> all)
    {
        for(Part part : parts)
        {
            all.add(part);
            collect(part.children, all);
        }
    }

    public static class Part
    {
        public String name = "";

        public int texWidth = 64;
        public int texHeight = 32;
        public boolean matchProject = true;

        public int texOffX;
        public int texOffY;

        //position
        public float rotPX;
        public float rotPY;
        public float rotPZ;

        //angles (in degrees)
        public float rotAX;
        public float rotAY;
        public float rotAZ;

        public boolean mirror;

        public ArrayList<Box> boxes = new ArrayList<>();
        public ArrayList<Part> children = new ArrayList<>();
    }

    public static class Box
    {
        public float posX;
        public float posY;
        public float posZ;

        public float dimX = 1F;
        public float dimY = 1F;
        public float dimZ = 1F;

        public float expandX;
        public float expandY;
        public float expandZ;

        public int texOffX;
        public int texOffY;
    }
}
