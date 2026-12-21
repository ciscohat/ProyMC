package com.hat.apbasesmod.client.scrumbly;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Convierte un modelo en una imagen de frente: se le "dibuja" el modelo (es un VertexConsumer), guarda sus caras
 * y después arma una cuadrícula donde cada celda es un píxel del modelo.
 */
final class ModelFace implements VertexConsumer {
    /** Color ARGB de la textura en (u, v), con valores de 0 a 1. */
    @FunctionalInterface
    interface Texture {
        int argb(float u, float v);
    }

    private static final int MAX_SIZE = 64;
    private static final float PIXELS_PER_BLOCK = 16.0F;

    // Vértices de a cuatro por cara: x, y, z (en píxeles), u, v.
    private final List<float[]> vertices = new ArrayList<>();

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        vertices.add(new float[] {x * PIXELS_PER_BLOCK, y * PIXELS_PER_BLOCK, z * PIXELS_PER_BLOCK, 0, 0});
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        float[] last = vertices.get(vertices.size() - 1);
        last[3] = u;
        last[4] = v;
        return this;
    }

    @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }

    /** Imagen [fila][columna] en ARGB (0 = vacío), vista de frente. Vacía si el modelo no tiene nada para mostrar. */
    int[][] toImage(Texture texture) {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (float[] v : vertices) {
            minX = Math.min(minX, v[0]);
            maxX = Math.max(maxX, v[0]);
            minY = Math.min(minY, v[1]);
            maxY = Math.max(maxY, v[1]);
        }
        if (vertices.size() < 4) {
            return new int[0][0];
        }
        // Los modelos muy grandes se achican para no crear miles de partículas.
        float step = Math.max(1.0F, Math.max(maxX - minX, maxY - minY) / MAX_SIZE);
        int width = Math.max(1, Math.round((maxX - minX) / step));
        int height = Math.max(1, Math.round((maxY - minY) / step));

        int[][] image = new int[height][width];
        float[][] depth = new float[height][width];
        for (float[] row : depth) {
            Arrays.fill(row, Float.MAX_VALUE);
        }
        for (int i = 0; i + 3 < vertices.size(); i += 4) {
            float[] a = vertices.get(i), b = vertices.get(i + 1), d = vertices.get(i + 3);
            // Punto = a + s·(b-a) + t·(d-a). Se despejan s y t para el centro de cada celda.
            float e1x = b[0] - a[0], e1y = b[1] - a[1], e2x = d[0] - a[0], e2y = d[1] - a[1];
            float det = e1x * e2y - e1y * e2x;
            if (Math.abs(det) < 1.0E-3F) {
                continue; // de canto: no se ve de frente
            }
            for (int row = 0; row < height; row++) {
                for (int col = 0; col < width; col++) {
                    float px = minX + (col + 0.5F) * step - a[0];
                    float py = minY + (row + 0.5F) * step - a[1];
                    float s = (px * e2y - py * e2x) / det;
                    float t = (e1x * py - e1y * px) / det;
                    if (s < 0 || s > 1 || t < 0 || t > 1) {
                        continue;
                    }
                    // El frente del modelo mira hacia -Z: la cara con menor Z es la que se ve.
                    float z = a[2] + s * (b[2] - a[2]) + t * (d[2] - a[2]);
                    if (z >= depth[row][col]) {
                        continue;
                    }
                    int argb = texture.argb(a[3] + s * (b[3] - a[3]) + t * (d[3] - a[3]),
                            a[4] + s * (b[4] - a[4]) + t * (d[4] - a[4]));
                    if ((argb >>> 24) > 25) { // los píxeles transparentes dejan ver lo de atrás
                        depth[row][col] = z;
                        image[row][col] = argb | 0xFF000000;
                    }
                }
            }
        }
        return crop(image);
    }

    /** Saca los bordes vacíos (algunos modelos tienen partes invisibles, como el sombrero del aldeano). */
    private static int[][] crop(int[][] image) {
        int top = image.length, bottom = -1, left = Integer.MAX_VALUE, right = -1;
        for (int row = 0; row < image.length; row++) {
            for (int col = 0; col < image[row].length; col++) {
                if (image[row][col] != 0) {
                    top = Math.min(top, row);
                    bottom = Math.max(bottom, row);
                    left = Math.min(left, col);
                    right = Math.max(right, col);
                }
            }
        }
        int[][] result = new int[Math.max(0, bottom - top + 1)][];
        for (int row = 0; row < result.length; row++) {
            result[row] = Arrays.copyOfRange(image[top + row], left, right + 1);
        }
        return result;
    }
}
