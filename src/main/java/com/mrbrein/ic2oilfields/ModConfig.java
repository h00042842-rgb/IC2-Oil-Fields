package com.mrbrein.ic2oilfields;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public final class ModConfig {
    public static String oilFluidName = "oil";
    public static int chunksPerDeposit = 100;
    public static int minDepositY = 12;
    public static int maxDepositY = 38;
    public static int minRadius = 3;
    public static int maxRadius = 6;
    public static int surfacePoolChancePercent = 65;

    private static Configuration config;

    private ModConfig() { }

    public static void load(File file) {
        config = new Configuration(file);
        config.load();

        oilFluidName = config.getString("oilFluidName", "general",
            "oil", "BuildCraft Energy raw crude-oil registry name. BuildCraft 7.99 registers it as 'oil'.");
        chunksPerDeposit = Math.max(1, config.getInt("chunksPerDeposit", "worldgen",
            100, 1, 10000, "Average number of chunks between oil deposits."));
        minDepositY = config.getInt("minDepositY", "worldgen",
            12, 5, 250, "Minimum underground deposit height.");
        maxDepositY = config.getInt("maxDepositY", "worldgen",
            38, 6, 250, "Maximum underground deposit height.");
        minRadius = config.getInt("minRadius", "worldgen",
            3, 2, 12, "Minimum horizontal deposit radius.");
        maxRadius = config.getInt("maxRadius", "worldgen",
            6, 2, 16, "Maximum horizontal deposit radius.");
        surfacePoolChancePercent = config.getInt("surfacePoolChancePercent", "worldgen",
            65, 0, 100, "Chance for a visible surface seep above a deposit.");

        if (maxDepositY < minDepositY) {
            int swap = maxDepositY;
            maxDepositY = minDepositY;
            minDepositY = swap;
        }
        if (maxRadius < minRadius) {
            int swap = maxRadius;
            maxRadius = minRadius;
            minRadius = swap;
        }

        if (config.hasChanged()) {
            config.save();
        }
    }
}
