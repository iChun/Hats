package me.ichun.mods.hats.common.network;

import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.advancement.Advancements;
import me.ichun.mods.hats.common.hats.EnumRarity;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatPool;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.head.MobHeads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

public class Payloads
{
    private static final int MAX_INVENTORY = 16 * 1024 * 1024; //A full inventory with everything customised can get quite big.
    private static final int MAX_CUSTOMISATION = 4 * 1024 * 1024;

    //======================= to the client =======================//

    //Tells the client that the server has the mod, and the config (and rarity seed) it uses
    public record Ping(String config, String heads) implements CustomPacketPayload
    {
        public static final Type<Ping> TYPE = payloadType("ping");
        public static final StreamCodec<FriendlyByteBuf, Ping> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(262144), Ping::config,
                ByteBufCodecs.stringUtf8(262144), Ping::heads,
                Ping::new);

        @Override
        public Type<Ping> type()
        {
            return TYPE;
        }
    }

    //The player's hats. A single hat if it's not the full inventory.
    public record UpdateHats(CompoundTag tag, boolean isFullInventory, boolean hasAllVariants) implements CustomPacketPayload
    {
        public static final Type<UpdateHats> TYPE = payloadType("update_hats");
        public static final StreamCodec<FriendlyByteBuf, UpdateHats> CODEC = StreamCodec.composite(
                ByteBufCodecs.TRUSTED_COMPOUND_TAG, UpdateHats::tag,
                ByteBufCodecs.BOOL, UpdateHats::isFullInventory,
                ByteBufCodecs.BOOL, UpdateHats::hasAllVariants,
                UpdateHats::new);

        @Override
        public Type<UpdateHats> type()
        {
            return TYPE;
        }
    }

    public record NewHatPart(boolean newHat, HatsSavedData.HatPart details, List<String> names) implements CustomPacketPayload
    {
        public static final Type<NewHatPart> TYPE = payloadType("new_hat_part");
        public static final StreamCodec<FriendlyByteBuf, NewHatPart> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, NewHatPart::newHat,
                HatsSavedData.HatPart.STREAM_CODEC, NewHatPart::details,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), NewHatPart::names,
                NewHatPart::new);

        @Override
        public Type<NewHatPart> type()
        {
            return TYPE;
        }
    }

    //Poof! The entity's hat changed.
    public record Rehatify(int entityId) implements CustomPacketPayload
    {
        public static final Type<Rehatify> TYPE = payloadType("rehatify");
        public static final StreamCodec<FriendlyByteBuf, Rehatify> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Rehatify::entityId, Rehatify::new);

        @Override
        public Type<Rehatify> type()
        {
            return TYPE;
        }
    }

    public record HatsListResponse(HashSet<String> serverMissing, HashSet<String> clientMissing) implements CustomPacketPayload
    {
        public static final Type<HatsListResponse> TYPE = payloadType("hats_list_response");
        public static final StreamCodec<FriendlyByteBuf, HatsListResponse> CODEC = StreamCodec.composite(
                NAMES, HatsListResponse::serverMissing,
                NAMES, HatsListResponse::clientMissing,
                HatsListResponse::new);

        @Override
        public Type<HatsListResponse> type()
        {
            return TYPE;
        }
    }

    //======================= both ways =======================//

    public record HatFragment(String fileName, int total, int index, byte[] data) implements CustomPacketPayload
    {
        public static final Type<HatFragment> TYPE = payloadType("hat_fragment");
        public static final StreamCodec<FriendlyByteBuf, HatFragment> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(255), HatFragment::fileName,
                ByteBufCodecs.VAR_INT, HatFragment::total,
                ByteBufCodecs.VAR_INT, HatFragment::index,
                ByteBufCodecs.byteArray(HatTransfer.FRAGMENT_SIZE), HatFragment::data,
                HatFragment::new);

        @Override
        public Type<HatFragment> type()
        {
            return TYPE;
        }
    }

    //======================= to the server =======================//

    public record HatCustomisation(List<HatsSavedData.HatPart> hats, boolean updateHat, HatsSavedData.HatPart newHat) implements CustomPacketPayload
    {
        public static final Type<HatCustomisation> TYPE = payloadType("hat_customisation");
        public static final StreamCodec<FriendlyByteBuf, HatCustomisation> CODEC = StreamCodec.composite(
                HatsSavedData.HatPart.STREAM_CODEC.apply(ByteBufCodecs.list()), HatCustomisation::hats,
                ByteBufCodecs.BOOL, HatCustomisation::updateHat,
                HatsSavedData.HatPart.STREAM_CODEC, HatCustomisation::newHat,
                HatCustomisation::new);

        @Override
        public Type<HatCustomisation> type()
        {
            return TYPE;
        }
    }

    public record HatLauncherCustomisation(HatsSavedData.HatPart newHat) implements CustomPacketPayload
    {
        public static final Type<HatLauncherCustomisation> TYPE = payloadType("hat_launcher_customisation");
        public static final StreamCodec<FriendlyByteBuf, HatLauncherCustomisation> CODEC = StreamCodec.composite(HatsSavedData.HatPart.STREAM_CODEC, HatLauncherCustomisation::newHat, HatLauncherCustomisation::new);

        @Override
        public Type<HatLauncherCustomisation> type()
        {
            return TYPE;
        }
    }

    //The hats the client has, or if requested, the hats the client wants the server to send
    public record HatsList(HashSet<String> names, boolean requested) implements CustomPacketPayload
    {
        public static final Type<HatsList> TYPE = payloadType("hats_list");
        public static final StreamCodec<FriendlyByteBuf, HatsList> CODEC = StreamCodec.composite(
                NAMES, HatsList::names,
                ByteBufCodecs.BOOL, HatsList::requested,
                HatsList::new);

        @Override
        public Type<HatsList> type()
        {
            return TYPE;
        }
    }

    //The tutorial gives the player a hat if they don't have one.
    public record GiveHat() implements CustomPacketPayload
    {
        public static final Type<GiveHat> TYPE = payloadType("give_hat");
        public static final StreamCodec<FriendlyByteBuf, GiveHat> CODEC = StreamCodec.unit(new GiveHat());

        @Override
        public Type<GiveHat> type()
        {
            return TYPE;
        }
    }

    //=========================================================//

    private static final StreamCodec<io.netty.buffer.ByteBuf, HashSet<String>> NAMES = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.collection(HashSet::new));

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name)
    {
        return new CustomPacketPayload.Type<>(Hats.id(name));
    }

    public static void init()
    {
        PayloadTypeRegistry<RegistryFriendlyByteBuf> client = PayloadTypeRegistry.clientboundPlay();
        client.registerLarge(Ping.TYPE, Ping.CODEC, 1024 * 1024);
        client.registerLarge(UpdateHats.TYPE, UpdateHats.CODEC, MAX_INVENTORY);
        client.register(NewHatPart.TYPE, NewHatPart.CODEC);
        client.register(Rehatify.TYPE, Rehatify.CODEC);
        client.registerLarge(HatsListResponse.TYPE, HatsListResponse.CODEC, 1024 * 1024);
        client.register(HatFragment.TYPE, HatFragment.CODEC);

        PayloadTypeRegistry<RegistryFriendlyByteBuf> server = PayloadTypeRegistry.serverboundPlay();
        server.registerLarge(HatCustomisation.TYPE, HatCustomisation.CODEC, MAX_CUSTOMISATION);
        server.register(HatLauncherCustomisation.TYPE, HatLauncherCustomisation.CODEC);
        server.registerLarge(HatsList.TYPE, HatsList.CODEC, 1024 * 1024);
        server.register(HatFragment.TYPE, HatFragment.CODEC);
        server.register(GiveHat.TYPE, GiveHat.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(HatCustomisation.TYPE, (payload, context) -> HatHandler.setPlayerHatCustomisation(context.player(), new ArrayList<>(payload.hats()), payload.updateHat() ? payload.newHat() : null));
        ServerPlayNetworking.registerGlobalReceiver(HatLauncherCustomisation.TYPE, (payload, context) -> HatHandler.setHatLauncherCustomisation(context.player(), payload.newHat()));
        ServerPlayNetworking.registerGlobalReceiver(HatsList.TYPE, (payload, context) -> onHatsList(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(HatFragment.TYPE, (payload, context) -> HatTransfer.receive(payload, context.player().getUUID(), context.player().getScoreboardName()));
        ServerPlayNetworking.registerGlobalReceiver(GiveHat.TYPE, (payload, context) -> onGiveHat(context.player()));
    }

    public static void send(ServerPlayer player, CustomPacketPayload payload)
    {
        if(ServerPlayNetworking.canSend(player, payload.type())) //players without the mod can still join
        {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void sendPing(ServerPlayer player)
    {
        send(player, new Ping(Hats.configServer.toJson(), MobHeads.configuredAsJson()));
    }

    public static void sendHatUpdate(ServerPlayer player, HatsSavedData.HatPart part)
    {
        send(player, new UpdateHats(part.write(new CompoundTag()), false, Advancements.hasAllVariants(player)));
    }

    public static void sendFullInventory(ServerPlayer player)
    {
        send(player, new UpdateHats(HatHandler.getOrCreatePlayerData(player).write(new CompoundTag()), true, Advancements.hasAllVariants(player)));
    }

    public static void sendRehatify(LivingEntity living)
    {
        Rehatify payload = new Rehatify(living.getId());
        for(ServerPlayer player : PlayerLookup.tracking(living))
        {
            if(player != living)
            {
                send(player, payload);
            }
        }
        if(living instanceof ServerPlayer player)
        {
            send(player, payload);
        }
    }

    private static void onHatsList(HatsList payload, ServerPlayer player)
    {
        if(!payload.requested())
        {
            HashSet<String> serverMissing = new HashSet<>(payload.names());
            HashSet<String> clientMissing = HatResourceHandler.compileHatNames();
            serverMissing.removeIf(clientMissing::remove);
            send(player, new HatsListResponse(serverMissing, clientMissing));
        }
        else if(Hats.configServer.allowFileTransfer)
        {
            for(String name : payload.names())
            {
                HatTransfer.send(name, fragment -> send(player, fragment));
            }
        }
    }

    private static void onGiveHat(ServerPlayer player)
    {
        if(!HatHandler.getPlayerInventory(player).isEmpty())
        {
            return;
        }

        for(EnumRarity rarity : EnumRarity.values())
        {
            ArrayList<HatPool> hatPools = HatHandler.HAT_POOLS.get(rarity);
            if(hatPools != null && !hatPools.isEmpty())
            {
                Random rand = new Random(Math.abs((Hats.configServer.randSeed + player.getUUID()).hashCode()) * 425480085L); //Chat contributed random
                HatInfo hatInfo = hatPools.get(rand.nextInt(hatPools.size())).getRandomHat();

                HatsSavedData.HatPart hatPart = new HatsSavedData.HatPart(hatInfo.name);
                hatPart.count = 1;
                hatPart.isShowing = true;
                HatHandler.addHat(player, hatPart);
                break;
            }
        }
    }
}
