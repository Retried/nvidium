package me.cortex.nvidium;

import me.cortex.nvidium.config.ConfigGuiBuilder;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.embeddedt.embeddium.api.OptionGUIConstructionEvent;

/**
 * Forge entry point of the 1.19.2 port. Everything else is done by mixins into Embeddium and Minecraft, as in the
 * Fabric version; this only adds the "Nvidium" page to Embeddium's video settings through its options API.
 */
@Mod("nvidium")
public class NvidiumForge {
    public NvidiumForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            OptionGUIConstructionEvent.BUS.addListener(event -> ConfigGuiBuilder.addNvidiumGui(event.getPages()));
        }
    }
}
