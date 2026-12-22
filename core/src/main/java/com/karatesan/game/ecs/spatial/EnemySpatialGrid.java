package com.karatesan.game.ecs.spatial;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.systems.render.IsoProjection;

import java.util.Arrays;

/**
 * Zero-allocation Flat Spatial Hash Grid with public SoA fields for enemy entities.
 */
public final class EnemySpatialGrid {

    public static final float DEFAULT_CELL_SIZE = 72f;
    public static final int DEFAULT_BUCKETS = 2048;
    private static final int DEFAULT_INITIAL_CAPACITY = 512;

    private final float invCellSize;
    private final int bucketMask;
    private final int[] bucketHead;

    public int size;
    public float maxRadius;
    public float maxBodyRadius;
    public float maxBodyMaxZ;
    public float minBodyMinZ;
    public Entity[] entities;
    public float[] posX;
    public float[] posY;
    public float[] radius;
    public float[] bodyRadius;
    public float[] bodyMinZ;
    public float[] bodyMaxZ;
    public int[] entityIds;

    private int[] cellX;
    private int[] cellY;
    private int[] next;

    public EnemySpatialGrid() {
        this(DEFAULT_CELL_SIZE, DEFAULT_BUCKETS, DEFAULT_INITIAL_CAPACITY);
    }

    public EnemySpatialGrid(float cellSize, int bucketCount, int initialCapacity) {
        if (cellSize <= 0f) {
            throw new IllegalArgumentException("cellSize must be > 0");
        }
        if (bucketCount <= 0 || (bucketCount & (bucketCount - 1)) != 0) {
            throw new IllegalArgumentException("bucketCount must be a power of two");
        }

        invCellSize = 1f / cellSize;
        bucketMask = bucketCount - 1;
        bucketHead = new int[bucketCount];
        Arrays.fill(bucketHead, -1);
        allocate(Math.max(16, initialCapacity));
    }

    public void rebuild(ImmutableArray<Entity> enemies) {
        Arrays.fill(bucketHead, -1);

        int count = enemies.size();
        if (count > entities.length) {
            allocate(Math.max(count, entities.length * 2));
        }
        if (count < size) {
            Arrays.fill(entities, count, size, null);
        }

        float maxR = 0f;
        float maxBR = 0f;
        float maxBZ = 0f;
        float minBZ = 0f;
        for (int i = 0; i < count; i++) {
            Entity e = enemies.get(i);
            TransformComponent t = Mappers.transform.get(e);
            HitboxComponent hb = Mappers.hitbox.get(e);
            float r = hb.radius;
            float br = hb.bodyRadius > 0f ? hb.bodyRadius : r;
            float bMin = hb.bodyMinZ;
            float bMax = hb.bodyMaxZ > hb.bodyMinZ ? hb.bodyMaxZ : r * 2f;
            int cx = toCell(t.x);
            int cy = toCell(t.y);

            entities[i] = e;
            posX[i] = t.x;
            posY[i] = t.y;
            radius[i] = r;
            bodyRadius[i] = br;
            bodyMinZ[i] = bMin;
            bodyMaxZ[i] = bMax;
            entityIds[i] = Mappers.enemy.get(e).entityId;
            cellX[i] = cx;
            cellY[i] = cy;

            int b = hash(cx, cy);
            next[i] = bucketHead[b];
            bucketHead[b] = i;

            if (r > maxR) {
                maxR = r;
            }
            if (br > maxBR) {
                maxBR = br;
            }
            if (i == 0) {
                maxBZ = bMax;
                minBZ = bMin;
            } else {
                if (bMax > maxBZ) maxBZ = bMax;
                if (bMin < minBZ) minBZ = bMin;
            }
        }
        size = count;
        maxRadius = maxR;
        maxBodyRadius = maxBR;
        maxBodyMaxZ = maxBZ;
        minBodyMinZ = minBZ;
    }

    /** Populates {@code out} with SoA indices whose position lies inside the AABB padded by {@code margin + maxRadius}. */
    public void queryAabb(float minX, float minY, float maxX, float maxY, float margin, IntArray out) {
        out.clear();
        if (size == 0) {
            return;
        }

        float pad = margin + maxRadius;
        float x0 = minX - pad;
        float y0 = minY - pad;
        float x1 = maxX + pad;
        float y1 = maxY + pad;
        int minCx = toCell(x0);
        int maxCx = toCell(x1);
        int minCy = toCell(y0);
        int maxCy = toCell(y1);

        long cells = (long) (maxCx - minCx + 1) * (maxCy - minCy + 1);
        if (cells > size) {
            for (int i = 0; i < size; i++) {
                if (inside(i, x0, y0, x1, y1)) {
                    out.add(i);
                }
            }
            return;
        }

        for (int cy = minCy; cy <= maxCy; cy++) {
            for (int cx = minCx; cx <= maxCx; cx++) {
                for (int idx = bucketHead[hash(cx, cy)]; idx != -1; idx = next[idx]) {
                    if (cellX[idx] == cx && cellY[idx] == cy && inside(idx, x0, y0, x1, y1)) {
                        out.add(idx);
                    }
                }
            }
        }
    }

    /** Populates {@code out} with SoA indices whose visual-body display capsule may overlap the display-space AABB. */
    public void queryDisplayAabb(float minX, float minDispY, float maxX, float maxDispY,
                                 float bulletRadius, IntArray out) {
        out.clear();
        if (size == 0) {
            return;
        }

        float xPad = bulletRadius + maxBodyRadius;
        float x0 = minX - xPad;
        float x1 = maxX + xPad;
        float y0 = IsoProjection.displayToWorldY(minDispY - maxBodyMaxZ - bulletRadius);
        float y1 = IsoProjection.displayToWorldY(maxDispY - minBodyMinZ + bulletRadius);
        int minCx = toCell(x0);
        int maxCx = toCell(x1);
        int minCy = toCell(y0);
        int maxCy = toCell(y1);

        long cells = (long) (maxCx - minCx + 1) * (maxCy - minCy + 1);
        if (cells > size) {
            for (int i = 0; i < size; i++) {
                if (inside(i, x0, y0, x1, y1)) {
                    out.add(i);
                }
            }
            return;
        }

        for (int cy = minCy; cy <= maxCy; cy++) {
            for (int cx = minCx; cx <= maxCx; cx++) {
                for (int idx = bucketHead[hash(cx, cy)]; idx != -1; idx = next[idx]) {
                    if (cellX[idx] == cx && cellY[idx] == cy && inside(idx, x0, y0, x1, y1)) {
                        out.add(idx);
                    }
                }
            }
        }
    }

    public void queryCircle(float x, float y, float r, IntArray out) {
        queryAabb(x, y, x, y, r, out);
    }

    /** Populates {@code out} with SoA indices {@code j > i} in cells overlapping enemy {@code i}'s separation reach. */
    public void queryNeighborsGreater(int i, IntArray out) {
        out.clear();
        int cx = cellX[i];
        int cy = cellY[i];
        int span = Math.max(1, (int) Math.ceil((radius[i] + maxRadius) * invCellSize));

        for (int ny = cy - span; ny <= cy + span; ny++) {
            for (int nx = cx - span; nx <= cx + span; nx++) {
                for (int j = bucketHead[hash(nx, ny)]; j != -1; j = next[j]) {
                    if (j > i && cellX[j] == nx && cellY[j] == ny) {
                        out.add(j);
                    }
                }
            }
        }
    }

    private boolean inside(int i, float x0, float y0, float x1, float y1) {
        float x = posX[i];
        float y = posY[i];
        return x >= x0 && x <= x1 && y >= y0 && y <= y1;
    }

    private int toCell(float v) {
        return (int) Math.floor(v * invCellSize);
    }

    private int hash(int cx, int cy) {
        int h = cx * 0x9E3779B1 ^ cy * 0x85EBCA77;
        return (h ^ (h >>> 16)) & bucketMask;
    }

    private void allocate(int cap) {
        entities = new Entity[cap];
        posX = new float[cap];
        posY = new float[cap];
        radius = new float[cap];
        bodyRadius = new float[cap];
        bodyMinZ = new float[cap];
        bodyMaxZ = new float[cap];
        entityIds = new int[cap];
        cellX = new int[cap];
        cellY = new int[cap];
        next = new int[cap];
    }
}
