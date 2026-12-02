# IC2 Oil Fields

Finite IC2 oil deposits and oil extraction rules for Minecraft 1.12.2 / Forge.

## Requirements
- Minecraft 1.12.2
- Minecraft Forge 14.23.5.2860
- IndustrialCraft 2 Experimental 2.8.222-ex112
- MixinBooter 8.6 or compatible 1.12.2 build

## Features
- World generation of underground oil reservoirs with vertical oil columns and surface seeps.
- Uses the existing IC2 oil fluid (default registry name: `ic2oil`).
- Each oil source block represents 1000 mB.
- IC2 Pump: a source takes 25 active pumping days (600,000 game ticks) to deplete. The source block is replaced with a depleted-oil marker instead of being deleted. Pauses do not count.
- IC2 Semifluid Generator: 1000 mB of IC2 oil lasts 30 active generator days (720,000 game ticks). EU production is not modified; only oil consumption is throttled. Other fuels are untouched.
- Pump and generator progress is saved in the world.

## Build
Use Java 8 and Gradle 4.10.3:

```bash
gradle --no-daemon clean build
```

The JAR is written to `build/libs/IC2-Oil-Fields-0.1.0.jar`.

GitHub Actions builds the project on pushes and manual workflow runs and publishes the JAR as an artifact.

## Configuration
The file `config/ic2oilfields.cfg` is created on first launch. It controls the IC2 oil fluid registry name and world-generation frequency / size / depth.

## Notes
This addon intentionally targets IC2 Experimental 2.8.222-ex112. It does not bundle IC2 or MixinBooter.
