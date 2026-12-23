package me.cortex.nvidium;

import me.cortex.nvidium.config.NvidiumConfig;
import net.minecraft.Util;
import org.embeddedt.embeddium.render.ShaderModBridge;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.NVXGPUMemoryInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Nvidium {
    public static final String MOD_VERSION;
    public static final Logger LOGGER = LoggerFactory.getLogger("Nvidium");
    public static boolean IS_COMPATIBLE = false;
    public static boolean IS_ENABLED = false;
    public static boolean IS_DEBUG = System.getProperty("nvidium.isDebug", "false").equals("TRUE");
    public static boolean SUPPORTS_PERSISTENT_SPARSE_ADDRESSABLE_BUFFER = true;
    public static boolean FORCE_DISABLE = false;

    public static final int MIN_GEOMETRY_MEMORY_MB = 2048;
    public static final int GEOMETRY_MEMORY_STEP_MB = 512;
    /** Upper end of the "Max gpu memory" option in MB: the card's dedicated VRAM, or 32 GB if the driver does not report it */
    public static int GEOMETRY_MEMORY_LIMIT_MB = 32768;

    public static NvidiumConfig config = NvidiumConfig.loadOrCreate();

    static {
        // Forge port: the version comes from the jar manifest instead of fabric.mod.json
        String version = Nvidium.class.getPackage().getImplementationVersion();
        MOD_VERSION = version != null ? version : "dev";
    }

    public static void checkSystemIsCapable() {
        var cap = GL.getCapabilities();
        boolean supported = cap.GL_NV_mesh_shader &&
                cap.GL_NV_uniform_buffer_unified_memory &&
                cap.GL_NV_vertex_buffer_unified_memory &&
                cap.GL_NV_representative_fragment_test &&
                cap.GL_ARB_sparse_buffer &&
                cap.GL_NV_bindless_multi_draw_indirect;
        IS_COMPATIBLE = supported;
        if (IS_COMPATIBLE) {
            LOGGER.info("All capabilities met");
        } else {
            LOGGER.warn("Not all requirements met, disabling nvidium");
        }
        if (IS_COMPATIBLE && Util.getPlatform() == Util.OS.LINUX) {
            LOGGER.warn("Linux currently uses fallback terrain buffer due to driver inconsistencies, expect increase vram usage");
            SUPPORTS_PERSISTENT_SPARSE_ADDRESSABLE_BUFFER = false;
        }

        if (IS_COMPATIBLE) {
            LOGGER.info("Enabling Nvidium");
            if (cap.GL_NVX_gpu_memory_info) {
                int dedicatedKb = GL11.glGetInteger(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_DEDICATED_VIDMEM_NVX);
                if (dedicatedKb > 0) {
                    GEOMETRY_MEMORY_LIMIT_MB = geometryMemoryLimit(dedicatedKb);
                    LOGGER.info("Dedicated VRAM: {} MB, max gpu memory option goes up to {} MB", dedicatedKb / 1024, GEOMETRY_MEMORY_LIMIT_MB);
                }
            }
        }
        IS_ENABLED = IS_COMPATIBLE;
    }

    /**
     * Rounds to the nearest slider step, because drivers can report slightly less than the nominal size (8188 MB on an
     * 8 GB card). Stays one step above the minimum, since the slider needs a range.
     */
    static int geometryMemoryLimit(int dedicatedKb) {
        int steps = Math.round(dedicatedKb / 1024f / GEOMETRY_MEMORY_STEP_MB);
        return Math.max(MIN_GEOMETRY_MEMORY_MB + GEOMETRY_MEMORY_STEP_MB, steps * GEOMETRY_MEMORY_STEP_MB);
    }

    /** The configured limit, capped to the card's VRAM: configs saved by older versions can hold up to 32 GB. */
    public static int getConfiguredGeometryMemory() {
        return Math.min(config.max_geometry_memory, GEOMETRY_MEMORY_LIMIT_MB);
    }

    /**
     * Forge port: Nvidium cannot draw shader packs, so it stays off while one is in use (Oculus/Iris through
     * Embeddium's bridge), like the Iris check of the Fabric version.
     */
    public static boolean shouldEnable() {
        return !FORCE_DISABLE && IS_COMPATIBLE && !ShaderModBridge.areShadersEnabled();
    }
}
