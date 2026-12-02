package com.mrbrein.ic2oilfields;

import java.util.Collections;
import java.util.List;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import zone.rong.mixinbooter.ILateMixinLoader;

@Mod(
    modid = IC2OilFields.MODID,
    name = IC2OilFields.NAME,
    version = IC2OilFields.VERSION,
    acceptedMinecraftVersions = "[1.12.2]",
    dependencies = "required-after:ic2;required-after:mixinbooter;after:buildcraftenergy"
)
public class IC2OilFields implements ILateMixinLoader {
    public static final String MODID = "ic2oilfields";
    public static final String NAME = "IC2 Oil Fields";
    public static final String VERSION = "0.4.0";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ModConfig.load(event.getSuggestedConfigurationFile());
        GameRegistry.registerWorldGenerator(new WorldGenOilField(), 5);
        MinecraftForge.EVENT_BUS.register(new GeneratorOilHandler());
    }

    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList("mixins.ic2oilfields.json");
    }
}
