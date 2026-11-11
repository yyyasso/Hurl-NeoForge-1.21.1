package net.yyasso.hurl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.yyasso.hurl.Hurl;
import net.yyasso.hurl.mace.ThrownMace;
import org.jetbrains.annotations.NotNull;

public class ThrownMaceRenderer extends EntityRenderer<@NotNull ThrownMace> {
    public static final ResourceLocation TEXTURE_LOCATION = ResourceLocation.fromNamespaceAndPath(Hurl.MODID, "textures/entity/mace.png");
    private final MaceEntityModel model;

    public ThrownMaceRenderer(final EntityRendererProvider.Context context) {
        super(context);
        this.model = new MaceEntityModel(context.bakeLayer(MaceEntityModel.LAYER_LOCATION));
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull ThrownMace entity) {
        return TEXTURE_LOCATION;
    }

    public void render(ThrownMace entity, float entityYaw, float partialTicks, PoseStack poseStack, @NotNull MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float interpolatedYaw = entity.yRotO + Mth.wrapDegrees(entity.getYRot() - entity.yRotO) * partialTicks;
        float interpolatedPitch = entity.xRotO + Mth.wrapDegrees(entity.getXRot() - entity.xRotO) * partialTicks;

        poseStack.mulPose(Axis.YP.rotationDegrees(interpolatedYaw - 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(interpolatedPitch + 90.0F));

        VertexConsumer vertexconsumer = ItemRenderer.getFoilBufferDirect(buffer, this.model.renderType(this.getTextureLocation(entity)), false, entity.isFoil());
        this.model.renderToBuffer(poseStack, vertexconsumer, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}
