package fr.factionbedrock.incarna.power.composed.effect;

import fr.factionbedrock.incarna.power.composed.ComposedPower;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.ChoiceSetting;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.PowerSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class TeleportEffect extends ActionEffect
{
    private static final int ATTEMPTS = 32;

    public static final ChoiceSetting DESTINATION = new ChoiceSetting("destination", "random", "look", "respawn");
    public static final NumberSetting DISTANCE = new NumberSetting("distance", 8, 1, 256);

    public TeleportEffect() {super(TeleportEffect::teleport, DESTINATION, DISTANCE);}

    private static void teleport(ServerPlayer player, PowerPart part)
    {
        ServerLevel previousLevel = player.level();
        Vec3 previousPosition = player.position();
        player.stopRiding();
        boolean isTeleported = switch (part.get(DESTINATION).getFirst())
        {
            case "look" -> teleportWhereLooking(player, DISTANCE.getInt(part));
            case "respawn" -> player.teleport(player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING)) != null;
            default -> teleportRandomly(player, DISTANCE.getInt(part));
        };
        if (!isTeleported) {return;}

        player.resetFallDistance();
        player.resetCurrentImpulseContext();
        previousLevel.playSound(null, previousPosition.x(), previousPosition.y(), previousPosition.z(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS);
    }

    //like a chorus fruit
    private static boolean teleportRandomly(ServerPlayer player, int distance)
    {
        ServerLevel level = player.level();
        for (int i = 0; i < ATTEMPTS; i++)
        {
            double x = player.getX() + (player.getRandom().nextDouble() - 0.5) * 2 * distance;
            double y = Mth.clamp(player.getY() + (player.getRandom().nextDouble() - 0.5) * 2 * distance, level.getMinY(), level.getMinY() + level.getLogicalHeight() - 1);
            double z = player.getZ() + (player.getRandom().nextDouble() - 0.5) * 2 * distance;
            if (hasGround(level, x, y, z, player.getY() - distance) && player.randomTeleport(x, y, z, true, BlockTags.CONSUMABLE_DOES_NOT_TELEPORT_TO)) {return true;}
        }
        return false;
    }

    //a chorus fruit goes down to the ground, even if it is much lower than the player
    private static boolean hasGround(ServerLevel level, double x, double y, double z, double minY)
    {
        for (BlockPos pos = BlockPos.containing(x, y - 1, z); pos.getY() >= minY - 1; pos = pos.below())
        {
            if (level.getBlockState(pos).is(BlockTags.ENTITIES_CAN_TELEPORT_TO)) {return true;}
        }
        return false;
    }

    private static boolean teleportWhereLooking(ServerPlayer player, int distance)
    {
        HitResult hit = player.pick(distance, 1.0F, false);
        Vec3 position = hit.getLocation();
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK)
        {
            position = Vec3.atBottomCenterOf(blockHit.getBlockPos().relative(blockHit.getDirection()));
            if (blockHit.getDirection() == Direction.DOWN) {position = position.add(0, 1 - player.getBbHeight(), 0);}
        }
        if (!player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(position))) {return false;}
        player.teleportTo(position.x(), position.y(), position.z());
        return true;
    }

    @Override public boolean isUseful(PowerSetting<?> setting, PowerPart part, ComposedPower power) {return setting == DESTINATION || !DESTINATION.is(part, "respawn");}
}
