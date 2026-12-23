package me.ichun.mods.hats.common;

import me.ichun.mods.hats.common.advancement.Advancements;
import me.ichun.mods.hats.common.command.CommandHats;
import me.ichun.mods.hats.common.config.ConfigServer;
import me.ichun.mods.hats.common.core.EventHandlerServer;
import me.ichun.mods.hats.common.entity.EntityHat;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.head.MobHeads;
import me.ichun.mods.hats.common.item.ItemHatLauncher;
import me.ichun.mods.hats.common.network.Payloads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class Hats implements ModInitializer
{
    public static final String MOD_ID = "hats";
    public static final String MOD_NAME = "Hats";

    public static final Logger LOGGER = LogManager.getLogger(MOD_NAME);

    public static ConfigServer configServer; //On clients connected to another server, this is the config of that server.

    //The hat an entity is wearing, or in the case of our hat entity, the hat itself. Synced to everyone who can see the entity.
    public static final AttachmentType<HatsSavedData.HatPart> HAT_ATTACHMENT = AttachmentRegistry.create(id("hat"), builder -> builder
            .persistent(HatsSavedData.HatPart.CODEC)
            .syncWith(HatsSavedData.HatPart.STREAM_CODEC, AttachmentSyncPredicate.all()));

    //The hat set on a hat launcher
    public static final DataComponentType<CustomData> HAT_COMPONENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("hat"), DataComponentType.<CustomData>builder()
            .persistent(CustomData.CODEC)
            .networkSynchronized(CustomData.STREAM_CODEC)
            .build());

    @Override
    public void onInitialize()
    {
        MobHeads.load();
        if(HatResourceHandler.init())
        {
            HatResourceHandler.loadAllHats();
        }
        configServer = ConfigServer.load();
        configServer.onConfigLoaded();

        EntityTypes.init();
        Items.init();
        Sounds.init();
        Advancements.init();
        Payloads.init();
        EventHandlerServer.init();
        CommandHats.init();
    }

    public static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static class EntityTypes
    {
        private static final ResourceKey<EntityType<?>> HAT_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("hat"));

        public static final EntityType<EntityHat> HAT = Registry.register(BuiltInRegistries.ENTITY_TYPE, HAT_KEY, EntityType.Builder.<EntityHat>of(EntityHat::new, MobCategory.MISC)
                .sized(0.1F, 0.1F)
                .clientTrackingRange(4)
                .updateInterval(20)
                .noLootTable()
                .build(HAT_KEY));

        private static void init(){} //classload
    }

    public static class Items
    {
        private static final ResourceKey<Item> HAT_LAUNCHER_KEY = ResourceKey.create(Registries.ITEM, id("hat_launcher"));

        public static final ItemHatLauncher HAT_LAUNCHER = Registry.register(BuiltInRegistries.ITEM, HAT_LAUNCHER_KEY, new ItemHatLauncher(new Item.Properties()
                .setId(HAT_LAUNCHER_KEY)
                .stacksTo(1)
                .enchantable(22) //Stolen from gold
                .component(HAT_COMPONENT, ItemHatLauncher.RANDOM_HAT)));

        private static void init()
        {
            CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> output.accept(HAT_LAUNCHER));
        }
    }

    public static class Sounds
    {
        public static final SoundEvent POOF = register("poof");
        public static final SoundEvent TUBE = register("tube");
        public static final SoundEvent BONK = register("bonk");

        private static SoundEvent register(String name)
        {
            return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createVariableRangeEvent(id(name)));
        }

        private static void init(){} //classload
    }
}
