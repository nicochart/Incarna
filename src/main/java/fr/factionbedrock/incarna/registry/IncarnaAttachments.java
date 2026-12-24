package fr.factionbedrock.incarna.registry;

import com.mojang.serialization.Codec;
import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.power.composed.CancelledAction;
import fr.factionbedrock.incarna.power.composed.PlayerComposedPowers;
import fr.factionbedrock.incarna.tree.PlayerProgress;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;

public class IncarnaAttachments
{
    //the client only knows the progress of its own player
    public static final AttachmentType<PlayerProgress> PLAYER_PROGRESS = AttachmentRegistry.create(Incarna.id("player_progress"), builder -> builder
            .persistent(PlayerProgress.CODEC)
            .copyOnDeath()
            .syncWith(ByteBufCodecs.fromCodec(PlayerProgress.CODEC), AttachmentSyncPredicate.targetOnly()));

    public static final AttachmentType<List<Identifier>> VISITED_BIOMES = AttachmentRegistry.create(Incarna.id("visited_biomes"), builder -> builder
            .persistent(Identifier.CODEC.listOf())
            .copyOnDeath());

    //name -> level of the powers that were working during the last tick
    public static final AttachmentType<Map<String, Integer>> ACTIVE_POWERS = AttachmentRegistry.create(Incarna.id("active_powers"), builder -> builder
            .persistent(Codec.unboundedMap(Codec.STRING, Codec.INT)));

    //not saved, and only on the server
    public static final AttachmentType<PlayerComposedPowers> COMPOSED_POWERS = AttachmentRegistry.create(Incarna.id("composed_powers"));

    //when a player comes back, the game limits their health to 10 hearts before the powers that give more of them work again
    public static final AttachmentType<Float> HEALTH = AttachmentRegistry.create(Incarna.id("health"), builder -> builder
            .persistent(Codec.FLOAT));

    //what the composed powers would cancel if the player tried it now
    public static final AttachmentType<List<CancelledAction>> CANCELLED_ACTIONS = AttachmentRegistry.create(Incarna.id("cancelled_actions"), builder -> builder
            .syncWith(ByteBufCodecs.fromCodec(CancelledAction.LIST_CODEC), AttachmentSyncPredicate.targetOnly()));

    public static void load() {}
}
