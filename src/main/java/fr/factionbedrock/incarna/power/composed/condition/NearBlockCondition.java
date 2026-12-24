package fr.factionbedrock.incarna.power.composed.condition;

import fr.factionbedrock.incarna.power.composed.ConditionType;
import fr.factionbedrock.incarna.power.composed.PowerPart;
import fr.factionbedrock.incarna.power.composed.setting.NumberSetting;
import fr.factionbedrock.incarna.power.composed.setting.RegistrySetting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;

public class NearBlockCondition extends ConditionType
{
    public static final RegistrySetting<Block> BLOCKS = new RegistrySetting<>("blocks", Registries.BLOCK).required();
    public static final NumberSetting DISTANCE = new NumberSetting("distance", 5, 1, 16);

    public NearBlockCondition() {super(NearBlockCondition::isNear, BLOCKS, DISTANCE);}

    @Override public int getDelay() {return 10;}

    //the sections of the chunks (16x16x16) that don't contain any of these blocks are skipped
    private static boolean isNear(ServerPlayer player, PowerPart part)
    {
        double distance = part.get(DISTANCE) + 0.5;
        Vec3 center = player.getBoundingBox().getCenter();
        BlockPos min = BlockPos.containing(center.subtract(distance, distance, distance)), max = BlockPos.containing(center.add(distance, distance, distance));
        Map<BlockState, Boolean> knownStates = new IdentityHashMap<>();
        Predicate<BlockState> isChosen = state -> knownStates.computeIfAbsent(state, newState -> BLOCKS.matches(part, newState.typeHolder()));

        for (SectionPos sectionPos : SectionPos.betweenClosedStream(min.getX() >> 4, min.getY() >> 4, min.getZ() >> 4, max.getX() >> 4, max.getY() >> 4, max.getZ() >> 4).toList())
        {
            ChunkAccess chunk = player.level().getChunk(sectionPos.x(), sectionPos.z(), ChunkStatus.FULL, false);
            if (chunk == null || player.level().isOutsideBuildHeight(sectionPos.minBlockY())) {continue;}
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sectionPos.y()));
            if (section.hasOnlyAir() || !section.maybeHas(isChosen)) {continue;}

            for (BlockPos pos : BlockPos.betweenClosed(
                    Math.max(min.getX(), sectionPos.minBlockX()), Math.max(min.getY(), sectionPos.minBlockY()), Math.max(min.getZ(), sectionPos.minBlockZ()),
                    Math.min(max.getX(), sectionPos.maxBlockX()), Math.min(max.getY(), sectionPos.maxBlockY()), Math.min(max.getZ(), sectionPos.maxBlockZ())))
            {
                if (pos.distToCenterSqr(center) <= distance * distance && isChosen.test(section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15))) {return true;}
            }
        }
        return false;
    }
}
