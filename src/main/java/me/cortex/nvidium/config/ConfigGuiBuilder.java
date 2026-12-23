package me.cortex.nvidium.config;

import com.google.common.collect.ImmutableList;
import me.cortex.nvidium.Nvidium;
import me.jellysquid.mods.sodium.client.gui.options.*;
import me.jellysquid.mods.sodium.client.gui.options.control.ControlValueFormatter;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.embeddedt.embeddium.client.gui.options.OptionIdentifier;

import java.util.ArrayList;
import java.util.List;

public class ConfigGuiBuilder {
    private static final NvidiumConfigStore store = new NvidiumConfigStore();
    public static void addNvidiumGui(List<OptionPage> pages) {
        // Forge port: called from Embeddium's OptionGUIConstructionEvent (see NvidiumForge)
        List<OptionGroup> groups = new ArrayList<>();

        groups.add(OptionGroup.createBuilder()
                .setId(new ResourceLocation("nvidium", "general_group"))
                .add(OptionImpl.createBuilder(boolean.class, store)
                        .setId(new ResourceLocation("nvidium", "disable"))
                        .setName(Component.literal("Disable nvidium"))
                        .setTooltip(Component.literal("Used to disable nvidium (DOES NOT SAVE, WILL RE-ENABLE AFTER A RE-LAUNCH)"))
                        .setControl(TickBoxControl::new)
                        .setImpact(OptionImpact.HIGH)
                        .setBinding((opts, value) -> Nvidium.FORCE_DISABLE = value, opts -> Nvidium.FORCE_DISABLE)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build()
                ).build());

        if (Nvidium.IS_COMPATIBLE && !Nvidium.IS_ENABLED && !Nvidium.FORCE_DISABLE) {
            groups.add(OptionGroup.createBuilder()
                .setId(new ResourceLocation("nvidium", "shaders_notice_group"))
                    .add(OptionImpl.createBuilder(boolean.class, store)
                        .setId(new ResourceLocation("nvidium", "disabled_by_shaders"))
                            .setName(Component.literal("Nvidium disabled due to shaders being loaded"))
                            .setTooltip(Component.literal("Nvidium disabled due to shaders being loaded"))
                            .setControl(TickBoxControl::new)
                            .setImpact(OptionImpact.VARIES)
                            .setBinding((opts, value) -> {}, opts -> false)
                            .setFlags()
                            .build()
                    ).build());
        }
        groups.add(OptionGroup.createBuilder()
                .setId(new ResourceLocation("nvidium", "rendering_group"))
                .add(OptionImpl.createBuilder(int.class, store)
                        .setId(new ResourceLocation("nvidium", "region_keep_distance"))
                        .setName(Component.translatable("nvidium.options.region_keep_distance.name"))
                        .setTooltip(Component.translatable("nvidium.options.region_keep_distance.tooltip"))
                        .setControl(option -> new SliderControl(option, 32, 256, 1, x->Component.literal(x==32?"Vanilla":(x==256?"Keep All":x+" chunks"))))
                        .setImpact(OptionImpact.VARIES)
                        .setEnabled(Nvidium.IS_ENABLED)
                        .setBinding((opts, value) -> opts.region_keep_distance = value, opts -> opts.region_keep_distance)
                        .setFlags()
                        .build()
                ).add(OptionImpl.createBuilder(boolean.class, store)
                        .setId(new ResourceLocation("nvidium", "enable_temporal_coherence"))
                        .setName(Component.translatable("nvidium.options.enable_temporal_coherence.name"))
                        .setTooltip(Component.translatable("nvidium.options.enable_temporal_coherence.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setImpact(OptionImpact.MEDIUM)
                        .setEnabled(Nvidium.IS_ENABLED)
                        .setBinding((opts, value) -> opts.enable_temporal_coherence = value, opts -> opts.enable_temporal_coherence)
                        .setFlags()
                        .build()
                ).add(OptionImpl.createBuilder(boolean.class, store)
                        .setId(new ResourceLocation("nvidium", "automatic_memory_limit"))
                        .setName(Component.translatable("nvidium.options.automatic_memory_limit.name"))
                        .setTooltip(Component.translatable("nvidium.options.automatic_memory_limit.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setImpact(OptionImpact.VARIES)
                        .setEnabled(Nvidium.IS_ENABLED)
                        .setBinding((opts, value) -> opts.automatic_memory = value, opts -> opts.automatic_memory)
                        .setFlags()
                        .build())
                .add(OptionImpl.createBuilder(int.class, store)
                        .setId(new ResourceLocation("nvidium", "max_gpu_memory"))
                        .setName(Component.translatable("nvidium.options.max_gpu_memory.name"))
                        .setTooltip(Component.translatable("nvidium.options.max_gpu_memory.tooltip"))
                        .setControl(option -> new SliderControl(option, Nvidium.MIN_GEOMETRY_MEMORY_MB, Nvidium.GEOMETRY_MEMORY_LIMIT_MB, Nvidium.GEOMETRY_MEMORY_STEP_MB, ControlValueFormatter.translateVariable("nvidium.options.mb")))
                        .setImpact(OptionImpact.VARIES)
                        // re-checked while the screen is open, so the slider unlocks as soon as the automatic limit is turned off and applied
                        .setEnabledPredicate(() -> Nvidium.IS_ENABLED && !Nvidium.config.automatic_memory)
                        .setBinding((opts, value) -> opts.max_geometry_memory = value, opts -> Nvidium.getConfiguredGeometryMemory())
                        .setFlags(Nvidium.SUPPORTS_PERSISTENT_SPARSE_ADDRESSABLE_BUFFER?new OptionFlag[0]:new OptionFlag[]{OptionFlag.REQUIRES_RENDERER_RELOAD})
                        .build()
                ).add(OptionImpl.createBuilder(boolean.class, store)
                        .setId(new ResourceLocation("nvidium", "render_fog"))
                        .setName(Component.translatable("nvidium.options.render_fog.name"))
                        .setTooltip(Component.translatable("nvidium.options.render_fog.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((opts, value) -> opts.render_fog = value, opts -> opts.render_fog)
                        .setEnabled(Nvidium.IS_ENABLED)
                        .setImpact(OptionImpact.MEDIUM)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build()
                ).add(OptionImpl.createBuilder(TranslucencySortingLevel.class, store)
                        .setId(new ResourceLocation("nvidium", "translucency_sorting"))
                        .setName(Component.translatable("nvidium.options.translucency_sorting.name"))
                        .setTooltip(Component.translatable("nvidium.options.translucency_sorting.tooltip"))
                        .setControl(
                                opts -> new CyclingControl<>(
                                        opts,
                                        TranslucencySortingLevel.class,
                                        new Component[]{
                                                Component.translatable("nvidium.options.translucency_sorting.none"),
                                                Component.translatable("nvidium.options.translucency_sorting.sections"),
                                                Component.translatable("nvidium.options.translucency_sorting.quads")
                                        }
                                )
                        )
                        .setBinding((opts, value) -> opts.translucency_sorting_level = value, opts -> opts.translucency_sorting_level)
                        .setEnabled(Nvidium.IS_ENABLED)
                        .setImpact(OptionImpact.MEDIUM)
                        //Technically, only need to reload when going from NONE->SECTIONS
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                        .build()
                ).add(OptionImpl.createBuilder(StatisticsLoggingLevel.class, store)
                        .setId(new ResourceLocation("nvidium", "statistics_level"))
                        .setName(Component.translatable("nvidium.options.statistics_level.name"))
                        .setTooltip(Component.translatable("nvidium.options.statistics_level.tooltip"))
                        .setControl(
                                opts -> new CyclingControl<>(
                                        opts,
                                        StatisticsLoggingLevel.class,
                                        new Component[]{
                                                Component.translatable("nvidium.options.statistics_level.none"),
                                                Component.translatable("nvidium.options.statistics_level.frustum"),
                                                Component.translatable("nvidium.options.statistics_level.regions"),
                                                Component.translatable("nvidium.options.statistics_level.sections"),
                                                Component.translatable("nvidium.options.statistics_level.quads")
                                        }
                                )
                        )
                        .setBinding((opts, value) -> opts.statistics_level = value, opts -> opts.statistics_level)
                        .setEnabled(Nvidium.IS_ENABLED)
                        .setImpact(OptionImpact.LOW)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD) // Forge port: the renderer reload also recompiles Nvidium's shaders
                        .build()
                )
                .build());
        if (Nvidium.IS_COMPATIBLE) {
            pages.add(new OptionPage(OptionIdentifier.create("nvidium", "nvidium_page"), Component.translatable("nvidium.options.pages.nvidium"), ImmutableList.copyOf(groups)));
        }
    }
}
