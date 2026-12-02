# IC2 Oil Fields

Flow-based finite crude-oil extraction for Minecraft 1.12.2 / Forge.

## Requirements
- Minecraft 1.12.2
- Minecraft Forge 14.23.5.2860
- IndustrialCraft 2 Experimental 2.8.222-ex112
- MixinBooter 8.3
- BuildCraft Energy 7.99.x for Minecraft 1.12.2 (raw oil fluid)

## Oil provider
The supplied IC2 Experimental 2.8.222-ex112 JAR does not register crude oil. BuildCraft Energy registers raw crude oil as the Forge fluid `oil` (its `BCEnergyFluids.crudeOil[0]`). IC2 supplies the pump and semifluid generator; BuildCraft Energy supplies the oil fluid and block.

The default `oilFluidName` is therefore `oil`. World generation and pump integration activate only when the `buildcraftenergy` module is loaded.

## Features
- Generates BuildCraft oil deposits with a mixture of source blocks and flowing levels, plus vertical oil columns and surface seeps.
- Each source block is an independent 1000 mB reserve. Multiple sources in a deposit add together.
- Replaces the IC2 `TileEntityPump.pump()` algorithm for BuildCraft crude oil.
- The pump searches the connected oil body and removes flowing blocks only. It never directly drains a source block.
- Each source provides 1 mB per 600 active pump ticks; after 1000 mB / 600,000 active ticks (25 in-game days), that source becomes an exhausted-oil marker.
- Pump progress and flowing-block progress are saved in world data.
- Non-oil fluids and adjacent fluid handlers keep their normal IC2 pump behavior.
- IC2 semifluid generator oil use remains 1 mB per 720 active generator ticks (30 in-game days per 1000 mB); EU output is unchanged.

## Build
Use Java 8 and Gradle 4.10.3:

```bash
gradle --no-daemon clean build
```

The reobfuscated JAR is written to `build/libs/IC2-Oil-Fields-0.4.0.jar`.

## Configuration
The file `config/ic2oilfields.cfg` is created on first launch. It controls the oil fluid registry name and world-generation frequency / size / depth.
