package me.cortex.nvidium.managers;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import me.cortex.nvidium.util.BufferArena;
import me.cortex.nvidium.util.UploadingBufferStream;
import me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.core.SectionPos;
import org.lwjgl.system.MemoryUtil;

/**
 * Forge port: re-sorts the translucent quads of the sections near the camera on the CPU whenever the camera moves.
 * <p>
 * Nvidium only sorts translucent quads once, on the build thread, against the camera position at build time. Its
 * "Quads" mode then fixes the order on the GPU a pair of quads per frame, which is visible as flickering and a slow
 * "repair" wherever two translucent layers overlap (ice on top of water, stained glass). Here the sections close to
 * the camera get a full sort as soon as the camera moves, the same way Sodium re-sorts translucent geometry, and only
 * the translucent part of the section's geometry is uploaded again.
 * <p>
 * To bound memory, the CPU copy of the translucent quads is only kept for sections near the camera. A section that
 * comes into range without a copy is rebuilt by Embeddium, which also sorts it against the current camera.
 */
public class TranslucentResorter {
    private static final int QUAD_SIZE = 4 * 16; // 4 vertices of NvidiumCompactChunkVertex.STRIDE bytes

    // Distance in blocks, from the camera to the section's center, up to which sections are kept sorted
    private static final double KEEP_DISTANCE = 8 * 16 + 8;

    // How far the camera has to move before a section is sorted again: half a block close by, more further away
    // (the order of a far section only changes when the direction to it changes)
    private static final double MIN_RESORT_MOVE = 0.5;
    private static final double RESORT_MOVE_PER_BLOCK = 1.0 / 16.0;
    // How far the camera has to move before the sections are checked again
    private static final double CHECK_MOVE_SQ = 0.25 * 0.25;

    // At most this much sorted geometry is uploaded per frame, the rest waits for the next frame
    private static final long UPLOAD_BUDGET = 4L * 1024 * 1024;

    private final Long2ObjectOpenHashMap<Entry> entries = new Long2ObjectOpenHashMap<>();
    // Every loaded section that has translucent geometry, with or without a CPU copy
    private final LongOpenHashSet translucentSections = new LongOpenHashSet();
    // Sections that were asked to rebuild because they came into range without a CPU copy
    private final LongOpenHashSet requestedRebuilds = new LongOpenHashSet();

    private double lastCheckX = Double.NaN, lastCheckY, lastCheckZ;
    private boolean pending = true;

    private static final class Entry {
        final long quads; // native copy of the translucent quads
        final int quadCount;
        final float[] centers;
        final long[] sortKeys;
        int terrainAddress;
        double sortedX = Double.NaN, sortedY, sortedZ;

        Entry(long src, int quadCount, int terrainAddress) {
            this.quadCount = quadCount;
            this.quads = MemoryUtil.nmemAlloc((long) quadCount * QUAD_SIZE);
            MemoryUtil.memCopy(src, this.quads, (long) quadCount * QUAD_SIZE);
            this.terrainAddress = terrainAddress;
            this.sortKeys = new long[quadCount];
            this.centers = new float[quadCount * 3];

            for (int q = 0; q < quadCount; q++) {
                float cx = 0, cy = 0, cz = 0;
                for (int v = 0; v < 4; v++) {
                    long base = this.quads + (long) q * QUAD_SIZE + v * 16L;
                    cx += decodePosition(MemoryUtil.memGetShort(base));
                    cy += decodePosition(MemoryUtil.memGetShort(base + 2));
                    cz += decodePosition(MemoryUtil.memGetShort(base + 4));
                }
                this.centers[q * 3] = cx * 0.25f;
                this.centers[q * 3 + 1] = cy * 0.25f;
                this.centers[q * 3 + 2] = cz * 0.25f;
            }
        }

        void free() {
            MemoryUtil.nmemFree(this.quads);
        }
    }

    private static float decodePosition(short v) {
        return Short.toUnsignedInt(v) * (1f / 2048.0f) - 8.0f;
    }

    private static double distanceSq(long sectionKey, double x, double y, double z) {
        double dx = (SectionPos.x(sectionKey) << 4) + 8 - x;
        double dy = (SectionPos.y(sectionKey) << 4) + 8 - y;
        double dz = (SectionPos.z(sectionKey) << 4) + 8 - z;
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * Called when a section's geometry was uploaded. The translucent quads are the first quads of the geometry.
     */
    public void onSectionUploaded(long sectionKey, long geometry, int translucentQuads, int terrainAddress, double camX, double camY, double camZ) {
        this.removeEntry(sectionKey);
        this.requestedRebuilds.remove(sectionKey);

        if (translucentQuads == 0) {
            this.translucentSections.remove(sectionKey);
            return;
        }

        this.translucentSections.add(sectionKey);

        if (distanceSq(sectionKey, camX, camY, camZ) <= KEEP_DISTANCE * KEEP_DISTANCE) {
            // Not sorted yet against the current camera: the build thread used an older camera position
            this.entries.put(sectionKey, new Entry(geometry, translucentQuads, terrainAddress));
            this.pending = true;
        }
    }

    public void onSectionRemoved(long sectionKey) {
        this.removeEntry(sectionKey);
        this.translucentSections.remove(sectionKey);
        this.requestedRebuilds.remove(sectionKey);
    }

    private void removeEntry(long sectionKey) {
        Entry old = this.entries.remove(sectionKey);
        if (old != null) {
            old.free();
        }
    }

    /**
     * Sorts the translucent quads of the sections near the camera again if the camera moved, and queues the uploads.
     */
    public void update(double x, double y, double z, BufferArena arena, UploadingBufferStream uploadStream) {
        if (!this.pending) {
            double dx = x - this.lastCheckX, dy = y - this.lastCheckY, dz = z - this.lastCheckZ;
            if (!(dx * dx + dy * dy + dz * dz >= CHECK_MOVE_SQ)) {
                return;
            }
        }

        this.lastCheckX = x;
        this.lastCheckY = y;
        this.lastCheckZ = z;
        this.pending = false;

        long uploaded = 0;
        var iterator = this.translucentSections.iterator();

        while (iterator.hasNext()) {
            long key = iterator.nextLong();
            double distSq = distanceSq(key, x, y, z);
            Entry entry = this.entries.get(key);

            if (distSq > KEEP_DISTANCE * KEEP_DISTANCE) {
                if (entry != null) {
                    this.removeEntry(key);
                }
                continue;
            }

            if (entry == null) {
                // No CPU copy (it was uploaded far from the camera): let Embeddium build and sort it again
                if (this.requestedRebuilds.add(key)) {
                    var renderer = SodiumWorldRenderer.instanceNullable();
                    if (renderer != null) {
                        renderer.scheduleRebuildForChunk(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key), false);
                    }
                }
                continue;
            }

            double mx = x - entry.sortedX, my = y - entry.sortedY, mz = z - entry.sortedZ;
            double resortMove = Math.max(MIN_RESORT_MOVE, Math.sqrt(distSq) * RESORT_MOVE_PER_BLOCK);
            if (mx * mx + my * my + mz * mz < resortMove * resortMove) {
                continue;
            }

            if (uploaded >= UPLOAD_BUDGET) {
                // Over budget: do the rest on the next frame
                this.pending = true;
                continue;
            }

            this.sort(key, entry, x, y, z, arena, uploadStream);
            uploaded += (long) entry.quadCount * QUAD_SIZE;
        }
    }

    private void sort(long key, Entry entry, double x, double y, double z, BufferArena arena, UploadingBufferStream uploadStream) {
        float cpx = (float) (x - (SectionPos.x(key) << 4));
        float cpy = (float) (y - (SectionPos.y(key) << 4));
        float cpz = (float) (z - (SectionPos.z(key) << 4));

        long[] keys = entry.sortKeys;
        float[] centers = entry.centers;
        for (int q = 0; q < entry.quadCount; q++) {
            float dx = centers[q * 3] - cpx;
            float dy = centers[q * 3 + 1] - cpy;
            float dz = centers[q * 3 + 2] - cpz;
            // Distances stay below 2^19 blocks squared within KEEP_DISTANCE, so the fixed point value fits in 31 bits
            long dist = (long) ((dx * dx + dy * dy + dz * dz) * (1 << 12));
            keys[q] = (dist << 32) | q;
        }

        LongArrays.radixSort(keys, 0, entry.quadCount);

        // Farthest quad first, like the build thread does
        long dst = uploadStream.upload(arena.buffer, Integer.toUnsignedLong(entry.terrainAddress) * QUAD_SIZE, (long) entry.quadCount * QUAD_SIZE);
        for (int i = 0; i < entry.quadCount; i++) {
            int q = (int) keys[entry.quadCount - 1 - i];
            MemoryUtil.memCopy(entry.quads + (long) q * QUAD_SIZE, dst + (long) i * QUAD_SIZE, QUAD_SIZE);
        }

        entry.sortedX = x;
        entry.sortedY = y;
        entry.sortedZ = z;
    }

    public void delete() {
        for (Entry entry : this.entries.values()) {
            entry.free();
        }
        this.entries.clear();
        this.translucentSections.clear();
        this.requestedRebuilds.clear();
    }
}
