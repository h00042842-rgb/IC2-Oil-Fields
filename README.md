# IC2 Oil Fields

Finite oil deposits and flowing-oil extraction for Minecraft 1.12.2 / Forge.

## Requirements
- Minecraft 1.12.2
- Minecraft Forge 14.23.5.2860
- IndustrialCraft 2 Experimental 2.8.222-ex112
- MixinBooter 8.3
- A mod that registers the oil fluid used in the world

## Oil fluid name
IC2 Experimental 2.8.222-ex112 does not register an oil fluid. This addon integrates with the oil fluid supplied by another installed mod. The default Forge fluid registry name is `oil`; change `oilFluidName` in `config/ic2oilfields.cfg` if your oil mod uses a different registry name.

## Features
- Generates underground oil reservoirs with vertical oil columns and surface seeps using the configured oil block.
- Each oil source block represents 1000 mB.
- IC2 pump oil mode uses a replacement `TileEntityPump.pump()` algorithm: it finds and removes flowing oil blocks only; it never directly drains an oil source.
- One active oil source yields 1 mB per 600 active pumping ticks. A source is depleted after 1000 mB / 600,000 active ticks (25 in-game days).
- Depleted source blocks are replaced by the addon depleted-oil marker.
- Pump progress and flowing-block progress are saved in world data.
- Non-oil liquids and adjacent fluid handlers keep their normal IC2 pump behavior.
- Semifluid generator oil use remains 1 mB per 720 active generator ticks (30 in-game days per 1000 mB); EU output is unchanged.

## Build
Use Java 8 and Gradle 4.10.3:

```bash
gradle --no-daemon clean build
```

The reobfuscated JAR is written to `build/libs/IC2-Oil-Fields-0.3.0.jar`.

## Configuration
The file `config/ic2oilfields.cfg` is created on first launch. It controls the oil fluid registry name and world-generation frequency / size / depth.
