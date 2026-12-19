package fr.factionbedrock.incarna.client.render.blockentity;

import fr.factionbedrock.incarna.Incarna;
import fr.factionbedrock.incarna.blockentity.ChoiceBlockEntity;
import fr.factionbedrock.incarna.registry.IncarnaBlocks;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonColors;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

public class ChoiceBlockRenderer<T extends ChoiceBlockEntity> implements BlockEntityRenderer<T, ChoiceBlockRenderState>
{
    public static final Identifier TEAM_CHOICE_BLOCK_OUTER = Incarna.id("textures/block/team_choice_block.png");
    public static final Identifier SPECIES_CHOICE_BLOCK_OUTER = Incarna.id("textures/block/species_choice_block.png");
    public static final Identifier CHOICE_BLOCK_INNER_BACKGROUND = Incarna.id("textures/entity/choice_block_background.png");
    public static final Identifier CHOICE_BLOCK_INNER = Incarna.id("textures/entity/choice_block.png");

    public ChoiceBlockRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override public ChoiceBlockRenderState createRenderState() {return new ChoiceBlockRenderState();}

    @Override public void extractRenderState(T blockEntity, ChoiceBlockRenderState state, float tickDelta, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, tickDelta, cameraPos, breakProgress);
        state.outerTexture = blockEntity.getBlockState().is(IncarnaBlocks.TEAM_CHOICE_BLOCK) ? TEAM_CHOICE_BLOCK_OUTER : SPECIES_CHOICE_BLOCK_OUTER;
    }

    @Override public void submit(ChoiceBlockRenderState state, PoseStack matrixStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera)
    {
        submitNodeCollector.submitCustomGeometry(matrixStack, getInnerLayer(), (pose, vertexConsumer) -> this.renderInnerSides(pose.pose(), vertexConsumer));
        submitNodeCollector.submitCustomGeometry(matrixStack, getOuterLayer(state.outerTexture), (pose, vertexConsumer) -> this.renderOuterSides(pose.pose(), vertexConsumer));
    }

    private void renderOuterSides(Matrix4f matrix, VertexConsumer vertexConsumer)
    {
        this.renderOuterSide(matrix, vertexConsumer, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, Direction.SOUTH);
        this.renderOuterSide(matrix, vertexConsumer, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, Direction.NORTH);
        this.renderOuterSide(matrix, vertexConsumer, 1.0F, 1.0F, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F, Direction.EAST);
        this.renderOuterSide(matrix, vertexConsumer, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 1.0F, 1.0F, 0.0F, Direction.WEST);
        this.renderOuterSide(matrix, vertexConsumer, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, Direction.DOWN);
        this.renderOuterSide(matrix, vertexConsumer, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 0.0F, Direction.UP);
    }

    private void renderOuterSide(Matrix4f model, VertexConsumer vertices, float x1, float x2, float y1, float y2, float z1, float z2, float z3, float z4, Direction side)
    {
        vertices.addVertex(model, x1, y1, z1).setColor(CommonColors.WHITE).setUv(0, 1).setLight(0xF000F0).setNormal(z2, z3, z4);
        vertices.addVertex(model, x2, y1, z2).setColor(CommonColors.WHITE).setUv(1, 1).setLight(0xF000F0).setNormal(z2, z3, z4);
        vertices.addVertex(model, x2, y2, z3).setColor(CommonColors.WHITE).setUv(1, 0).setLight(0xF000F0).setNormal(z2, z3, z4);
        vertices.addVertex(model, x1, y2, z4).setColor(CommonColors.WHITE).setUv(0, 0).setLight(0xF000F0).setNormal(z2, z3, z4);
    }

    private void renderInnerSides(Matrix4f matrix, VertexConsumer vertexConsumer)
    {
        this.renderInnerSide(matrix, vertexConsumer, 0.02F, 0.98F, 0.02F, 0.98F, 0.98F, 0.98F, 0.98F, 0.98F, Direction.SOUTH);
        this.renderInnerSide(matrix, vertexConsumer, 0.02F, 0.98F, 0.98F, 0.02F, 0.02F, 0.02F, 0.02F, 0.02F, Direction.NORTH);
        this.renderInnerSide(matrix, vertexConsumer, 0.98F, 0.98F, 0.98F, 0.02F, 0.02F, 0.98F, 0.98F, 0.02F, Direction.EAST);
        this.renderInnerSide(matrix, vertexConsumer, 0.02F, 0.02F, 0.02F, 0.98F, 0.02F, 0.98F, 0.98F, 0.02F, Direction.WEST);
        this.renderInnerSide(matrix, vertexConsumer, 0.02F, 0.98F, 0.02F, 0.02F, 0.02F, 0.02F, 0.98F, 0.98F, Direction.DOWN);
        this.renderInnerSide(matrix, vertexConsumer, 0.02F, 0.98F, 0.98F, 0.98F, 0.98F, 0.98F, 0.02F, 0.02F, Direction.UP);
    }

    private void renderInnerSide(Matrix4f model, VertexConsumer vertices, float x1, float x2, float y1, float y2, float z1, float z2, float z3, float z4, Direction side)
    {
        vertices.addVertex(model, x1, y1, z1);
        vertices.addVertex(model, x2, y1, z2);
        vertices.addVertex(model, x2, y2, z3);
        vertices.addVertex(model, x1, y2, z4);
    }

    //inspired of CUTOUT RenderLayer
    protected static RenderType getOuterLayer(Identifier textureIdentifier)
    {
        return RenderType.create(
                "choice_block_outer_layer",
                RenderSetup.builder(RenderPipelines.CUTOUT_BLOCK).useLightmap().withTexture("Sampler0", textureIdentifier).affectsCrumbling().setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE).createRenderSetup()
        );
    }

    //inspired of RenderLayer.END_GATEWAY
    protected static RenderType getInnerLayer()
    {
        return RenderType.create(
                "choice_block_inner_layer",
                RenderSetup.builder(RenderPipelines.END_GATEWAY)
                        .withTexture("Sampler0", CHOICE_BLOCK_INNER_BACKGROUND)
                        .withTexture("Sampler1", CHOICE_BLOCK_INNER)
                        .createRenderSetup()
        );
    }
}
