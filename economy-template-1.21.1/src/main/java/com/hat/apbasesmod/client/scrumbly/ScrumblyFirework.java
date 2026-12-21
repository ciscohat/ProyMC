package com.hat.apbasesmod.client.scrumbly;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.hat.apbasesmod.APBasesMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/** Explosión del easter egg "scrumbly": chispas de fuego artificial que forman la cara del mob. */
public final class ScrumblyFirework {
    private static final double FACE_SIZE = 14.0;       // lado de la cara en el cielo, en bloques
    private static final double SPARK_SPACING = 0.7;    // separación máxima entre chispas
    private static final int MAX_SPARKS = 2000;
    // Una chispa frena 9 % por tick, así que en total recorre velocidad / 0,09.
    private static final double SPEED_PER_BLOCK = 0.09;

    private ScrumblyFirework() {}

    public static void explode(int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(entityId);
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        Vec3 center = living.position().add(0, living.getBbHeight() / 2, 0);
        minecraft.particleEngine.createParticle(ParticleTypes.FLASH, center.x, center.y, center.z, 0, 0, 0);
        spawnRing(minecraft, center);
        spawnFace(minecraft, center, faceOf(minecraft, living));
    }

    /** Dibuja la imagen en un plano que mira a este jugador, para que la cara se vea derecha desde donde esté. */
    private static void spawnFace(Minecraft minecraft, Vec3 center, int[][] image) {
        int height = image.length;
        int width = height == 0 ? 0 : image[0].length;
        if (width == 0) {
            return;
        }
        Vec3 look = center.subtract(minecraft.player.getEyePosition()).normalize();
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 0.0025) { // justo encima del jugador: se usa hacia dónde está mirando
            right = Vec3.directionFromRotation(0, minecraft.player.getYRot()).cross(new Vec3(0, 1, 0));
        }
        right = right.normalize();
        Vec3 up = right.cross(look);

        double pixel = FACE_SIZE / Math.max(width, height);
        int split = Mth.ceil(pixel / SPARK_SPACING); // cada píxel se rellena con split × split chispas
        while (split > 1 && width * height * split * split > MAX_SPARKS) {
            split--;
        }
        for (int row = 0; row < height * split; row++) {
            for (int col = 0; col < width * split; col++) {
                int argb = image[row / split][col / split];
                if (argb == 0) {
                    continue;
                }
                double x = ((col + 0.5) / split - width / 2.0) * pixel;
                double y = (height / 2.0 - (row + 0.5) / split) * pixel;
                spark(minecraft, center, right.scale(x).add(up.scale(y)), argb, 3.0F);
            }
        }
    }

    /** Chispas doradas en todas direcciones, para que también parezca un fuego artificial común. */
    private static void spawnRing(Minecraft minecraft, Vec3 center) {
        RandomSource random = minecraft.level.random;
        for (int i = 0; i < 120; i++) {
            Vec3 direction = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            spark(minecraft, center, direction.scale(FACE_SIZE * 0.9), 0xFFFFC83C, 1.5F);
        }
    }

    private static void spark(Minecraft minecraft, Vec3 center, Vec3 offset, int argb, float scale) {
        Vec3 speed = offset.scale(SPEED_PER_BLOCK);
        Particle particle = minecraft.particleEngine.createParticle(ParticleTypes.FIREWORK,
                center.x, center.y, center.z, speed.x, speed.y, speed.z);
        if (particle != null) {
            particle.setColor((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F);
            particle.scale(scale);
            particle.setLifetime(70);
        }
    }

    // --- Obtener la cara del mob ---

    private static <T extends LivingEntity> int[][] faceOf(Minecraft minecraft, T living) {
        if (!(minecraft.getEntityRenderDispatcher().getRenderer(living) instanceof LivingEntityRenderer<?, ?> raw)) {
            return new int[0][0];
        }
        @SuppressWarnings("unchecked")
        LivingEntityRenderer<T, EntityModel<T>> renderer = (LivingEntityRenderer<T, EntityModel<T>>) raw;
        ModelFace face = new ModelFace();
        capture(renderer.getModel(), face);

        try (InputStream in = minecraft.getResourceManager().open(renderer.getTextureLocation(living));
             NativeImage texture = NativeImage.read(in)) {
            return face.toImage((u, v) -> {
                int x = Mth.clamp((int) (u * texture.getWidth()), 0, texture.getWidth() - 1);
                int y = Mth.clamp((int) (v * texture.getHeight()), 0, texture.getHeight() - 1);
                int abgr = texture.getPixelRGBA(x, y); // NativeImage guarda los colores como ABGR
                return abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
            });
        } catch (IOException e) {
            APBasesMod.LOGGER.warn("No se pudo leer la textura para la explosión scrumbly", e);
            return new int[0][0];
        }
    }

    /** Le pasa a `face` la cabeza del modelo; si el mob no tiene una cabeza separada, el modelo entero. */
    static void capture(EntityModel<?> model, ModelFace face) {
        List<ModelPart> heads = headsOf(model);
        PoseStack pose = new PoseStack();
        if (heads.isEmpty()) {
            model.renderToBuffer(pose, face, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            return;
        }
        for (ModelPart head : heads) {
            PartPose current = head.storePose();
            head.resetPose(); // mirando al frente, sin importar hacia dónde miraba el mob
            head.render(pose, face, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            head.loadPose(current);
        }
    }

    private static List<ModelPart> headsOf(EntityModel<?> model) {
        List<ModelPart> heads = new ArrayList<>();
        if (model instanceof HeadedModel headed) {
            heads.add(headed.getHead());
        } else if (model instanceof HierarchicalModel<?> hierarchical) {
            Optional<ModelPart> head = hierarchical.getAnyDescendantWithName("head");
            head.ifPresent(heads::add);
        } else if (model instanceof AgeableListModel<?>) {
            try {
                // headParts() es protected en Minecraft.
                Object parts = ObfuscationReflectionHelper.findMethod(AgeableListModel.class, "headParts").invoke(model);
                ((Iterable<?>) parts).forEach(part -> heads.add((ModelPart) part));
            } catch (ReflectiveOperationException e) {
                APBasesMod.LOGGER.warn("No se pudo obtener la cabeza del modelo", e);
            }
        }
        return heads;
    }
}
