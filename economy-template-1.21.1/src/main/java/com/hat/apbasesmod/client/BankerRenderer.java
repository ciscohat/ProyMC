package com.hat.apbasesmod.client;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.entity.Banker;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/** Dibuja al banquero: el aldeano de Minecraft con un traje encima (textures/entity/banker.png). */
public class BankerRenderer extends MobRenderer<Banker, VillagerModel<Banker>> {
    private static final ResourceLocation BASE =
            ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");
    private static final ResourceLocation SUIT =
            ResourceLocation.fromNamespaceAndPath(APBasesMod.MODID, "textures/entity/banker.png");

    public BankerRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new SuitLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Banker banker) {
        return BASE;
    }

    @Override
    protected void scale(Banker banker, PoseStack pose, float partialTick) {
        pose.scale(0.9375F, 0.9375F, 0.9375F); // misma escala que los aldeanos
    }

    private static class SuitLayer extends RenderLayer<Banker, VillagerModel<Banker>> {
        SuitLayer(RenderLayerParent<Banker, VillagerModel<Banker>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, Banker banker, float limbSwing,
                           float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (!banker.isInvisible()) {
                renderColoredCutoutModel(getParentModel(), SUIT, pose, buffer, light, banker, -1);
            }
        }
    }
}
