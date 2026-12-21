package com.hat.apbasesmod.client.hats;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.stream.StreamSupport;

import com.hat.apbasesmod.APBasesMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.ListModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Encuentra la cabeza de cualquier modelo de mob y dónde está en este momento, para ponerle algo encima. */
final class MobHead {
    private static final Map<EntityModel<?>, Optional<ModelPart>> HEADS = new WeakHashMap<>();

    private MobHead() {}

    /** Mueve `pose` al centro de la parte de arriba de la cabeza. Devuelve su ancho en píxeles, o 0 si no hay. */
    static float moveToTop(EntityModel<?> model, PoseStack pose) {
        ModelPart head = HEADS.computeIfAbsent(model, m -> Optional.ofNullable(find(m))).orElse(null);
        if (head == null) {
            return 0;
        }
        PoseStack.Pose headPose = poseOf(model, head);
        if (headPose == null) {
            return 0; // la cabeza está oculta en este momento
        }
        Box box = headBox(head);
        pose.mulPose(headPose.pose());
        pose.translate((box.min.x + box.max.x) / 2, box.min.y, (box.min.z + box.max.z) / 2);
        return (box.max.x - box.min.x) * 16.0F;
    }

    // --- Dónde está ---

    /**
     * Posición de una parte dentro del modelo ya animado. Cada modelo se dibuja a su manera (crías con la cabeza
     * agrandada, conejos achicados...), así que se lo "dibuja" sin mostrarlo, con y sin la cabeza: el primer
     * vértice distinto es de la cabeza, y en ese instante el PoseStack tiene justo su posición.
     */
    private static PoseStack.Pose poseOf(EntityModel<?> model, ModelPart head) {
        Recorder without = new Recorder(-1);
        boolean skipped = head.skipDraw;
        head.skipDraw = true;
        without.record(model);
        head.skipDraw = skipped;

        Recorder with = new Recorder(-1);
        with.record(model);
        int first = with.firstDifference(without);
        if (first < 0) {
            return null;
        }
        Recorder locate = new Recorder(first);
        locate.record(model);
        return locate.found;
    }

    /** Recibe los vértices del modelo sin dibujar nada en pantalla. */
    private static final class Recorder implements VertexConsumer {
        private final PoseStack stack = new PoseStack();
        private final int target;
        private float[] data = new float[3 * 512];
        private int count = 0;
        private PoseStack.Pose found;

        Recorder(int target) {
            this.target = target;
        }

        void record(EntityModel<?> model) {
            model.renderToBuffer(stack, this, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        }

        int firstDifference(Recorder other) {
            if (count == other.count) {
                return -1;
            }
            int same = Math.min(count, other.count) * 3;
            int index = Arrays.mismatch(data, 0, same, other.data, 0, same);
            return index < 0 ? same / 3 : index / 3;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count == target) {
                found = stack.last().copy();
            }
            if (count * 3 == data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[count * 3] = x;
            data[count * 3 + 1] = y;
            data[count * 3 + 2] = z;
            count++;
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    // --- Cuál es ---

    private static ModelPart find(EntityModel<?> model) {
        ModelPart head = null;
        if (model instanceof HeadedModel headed) {
            head = headed.getHead();
        } else if (model instanceof HierarchicalModel<?> hierarchical) {
            // Los que no tienen cabeza (slime, ghast...) usan su parte más grande.
            head = hierarchical.getAnyDescendantWithName("head").orElseGet(() -> biggestPart(hierarchical.root()));
        } else if (model instanceof ListModel<?> list) {
            head = biggestPart(list.parts()); // shulker: la cabeza se dibuja aparte, va sobre la tapa
        } else if (model instanceof AgeableListModel<?>) {
            head = firstHeadPart(model);
        } else {
            head = headField(model);
        }
        if (head == null) {
            return null;
        }
        if (head.hasChild("head")) {
            head = head.getChild("head"); // caballos: la parte de afuera es el cuello
        }
        return head.isEmpty() ? biggestPart(head) : head; // lobos: la cabeza visible es una parte interna
    }

    private static ModelPart firstHeadPart(EntityModel<?> model) {
        try {
            for (ModelPart part : parts(model, "headParts")) {
                return part;
            }
            ModelPart head = headField(model); // algunos la dibujan junto con el cuerpo
            if (head != null) {
                return head;
            }
            return biggestPart(parts(model, "bodyParts")); // la abeja no tiene cabeza aparte
        } catch (ReflectiveOperationException e) {
            APBasesMod.LOGGER.warn("No se pudo obtener la cabeza de {}", model.getClass(), e);
        }
        return null;
    }

    /** headParts() y bodyParts() son protected en Minecraft. */
    @SuppressWarnings("unchecked")
    private static Iterable<ModelPart> parts(EntityModel<?> model, String method) throws ReflectiveOperationException {
        return (Iterable<ModelPart>) ObfuscationReflectionHelper.findMethod(AgeableListModel.class, method).invoke(model);
    }

    /** Modelos sueltos (conejo, llama...): tienen un campo privado llamado "head". */
    private static ModelPart headField(EntityModel<?> model) {
        for (Class<?> type = model.getClass(); type != null && type != EntityModel.class; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("head");
                if (field.getType() == ModelPart.class) {
                    field.setAccessible(true);
                    return (ModelPart) field.get(model);
                }
            } catch (NoSuchFieldException e) {
                // se sigue buscando en la clase de la que hereda
            } catch (ReflectiveOperationException e) {
                APBasesMod.LOGGER.warn("No se pudo obtener la cabeza de {}", type, e);
            }
        }
        return null;
    }

    private static ModelPart biggestPart(ModelPart root) {
        return biggestPart(List.of(root));
    }

    private static ModelPart biggestPart(Iterable<ModelPart> roots) {
        return StreamSupport.stream(roots.spliterator(), false).flatMap(ModelPart::getAllParts)
                .filter(part -> !part.isEmpty())
                .max(Comparator.comparingDouble(part -> biggest(ownBoxes(part)).volume())).orElse(null);
    }

    // --- Qué forma tiene ---

    /** Caja que ocupa un cubo, en bloques, vista desde la cabeza. */
    private record Box(Vector3f min, Vector3f max, boolean own) {
        float volume() {
            return (max.x - min.x) * (max.y - min.y) * (max.z - min.z);
        }
    }

    /** La caja sobre la que se apoya el sombrero. */
    private static Box headBox(ModelPart head) {
        List<Box> own = ownBoxes(head);
        Box biggest = biggest(own);
        Box inner = biggest(boxes(head));
        if (!inner.own && inner.volume() > biggest.volume() * 4) {
            return inner; // cabra: lo propio de la cabeza son las orejas, el cráneo es una parte interna
        }
        // Camello: el cuello es el cubo más grande, pero el sombrero va en el cubo grande que esté más arriba.
        return own.stream().filter(box -> box.volume() >= biggest.volume() / 2)
                .min(Comparator.comparingDouble(box -> box.min.y)).orElse(biggest);
    }

    private static Box biggest(List<Box> boxes) {
        return boxes.stream().max(Comparator.comparingDouble(Box::volume)).orElseThrow();
    }

    private static List<Box> ownBoxes(ModelPart part) {
        return boxes(part).stream().filter(Box::own).toList();
    }

    private static List<Box> boxes(ModelPart part) {
        List<Box> boxes = new ArrayList<>();
        PoseStack stack = new PoseStack();
        part.translateAndRotate(stack);
        Matrix4f toHead = stack.last().pose().invert(new Matrix4f());
        part.visit(new PoseStack(), (pose, path, index, cube) -> {
            boolean own = path.isEmpty(); // "" = la parte misma; las internas traen su nombre
            Matrix4f matrix = own ? new Matrix4f() : toHead.mul(pose.pose(), new Matrix4f());
            Vector3f min = new Vector3f(Float.MAX_VALUE);
            Vector3f max = new Vector3f(-Float.MAX_VALUE);
            for (int corner = 0; corner < 8; corner++) {
                Vector3f point = matrix.transformPosition(new Vector3f(
                        (corner & 1) == 0 ? cube.minX : cube.maxX,
                        (corner & 2) == 0 ? cube.minY : cube.maxY,
                        (corner & 4) == 0 ? cube.minZ : cube.maxZ).div(16.0F));
                min.min(point);
                max.max(point);
            }
            boxes.add(new Box(min, max, own));
        });
        return boxes;
    }
}
