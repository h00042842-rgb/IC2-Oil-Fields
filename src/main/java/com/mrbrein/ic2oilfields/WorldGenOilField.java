package com.mrbrein.ic2oilfields;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fml.common.IWorldGenerator;

public class WorldGenOilField implements IWorldGenerator {
    private static final int MAX_BUILDCRAFT_OIL_FLOW_LEVEL = 5;

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        if (world.isRemote || world.provider.getDimension() != 0) {
            return;
        }
        if (random.nextInt(ModConfig.chunksPerDeposit) != 0) {
            return;
        }

        // Raw oil is supplied by BuildCraft Energy (fluid registry name "oil").
        Fluid oil = OilHelper.getOilFluid();
        if (oil == null || !(oil.getBlock() instanceof BlockFluidBase)) {
            return;
        }

        BlockFluidBase oilBlock = (BlockFluidBase) oil.getBlock();
        int x = chunkX * 16 + random.nextInt(16);
        int z = chunkZ * 16 + random.nextInt(16);
        int surfaceY = world.getHeight(new BlockPos(x, 0, z)).getY();
        int upperY = Math.min(ModConfig.maxDepositY, surfaceY - 12);
        int lowerY = Math.min(ModConfig.minDepositY, upperY);
        if (upperY <= lowerY) {
            return;
        }

        int y = lowerY + random.nextInt(upperY - lowerY + 1);
        int radius = ModConfig.minRadius
            + random.nextInt(ModConfig.maxRadius - ModConfig.minRadius + 1);
        BlockPos centralSource = new BlockPos(x, y, z);

        /*
         * Do not fill the entire deposit with LEVEL=0 source blocks.
         * That creates a solid mass of sources with no flowing blocks for the
         * pump's flow-only extraction mode to collect.
         *
         * Generate a connected body containing source blocks (LEVEL=0) and
         * current/flowing blocks (LEVEL=1..5). Every source is still tracked as
         * an independent 1000 mB reserve by OilWorldData.
         */
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    double shape = (dx * dx + dz * dz) / (double) (radius * radius)
                        + (dy * dy) / 4.0D;
                    if (shape <= 1.15D) {
                        BlockPos pos = new BlockPos(x + dx, y + dy, z + dz);
                        boolean source = pos.equals(centralSource) || random.nextInt(6) == 0;
                        placeOilIfReplaceable(world, oilBlock, pos,
                            source ? 0 : 1 + random.nextInt(MAX_BUILDCRAFT_OIL_FLOW_LEVEL));
                    }
                }
            }
        }

        // A vertical flowing-oil column connects the underground reservoir to a seep.
        for (int yy = y + 2; yy < surfaceY - 1; yy++) {
            BlockPos pos = new BlockPos(x, yy, z);
            placeOilIfReplaceable(world, oilBlock, pos,
                1 + random.nextInt(MAX_BUILDCRAFT_OIL_FLOW_LEVEL));
        }

        // Some deposits also form a visible surface pool made of flowing oil.
        if (random.nextInt(100) < ModConfig.surfacePoolChancePercent) {
            int poolRadius = 1 + random.nextInt(2);
            for (int dx = -poolRadius; dx <= poolRadius; dx++) {
                for (int dz = -poolRadius; dz <= poolRadius; dz++) {
                    if (dx * dx + dz * dz <= poolRadius * poolRadius + 1) {
                        BlockPos poolPos = new BlockPos(x + dx, surfaceY - 1, z + dz);
                        placeOilIfReplaceable(world, oilBlock, poolPos,
                            1 + random.nextInt(MAX_BUILDCRAFT_OIL_FLOW_LEVEL));
                    }
                }
            }
        }

        // Keep one guaranteed full source at the base of this generated reservoir.
        if (isReplaceableForOil(world, centralSource)) {
            world.setBlockState(centralSource, oilBlock.getDefaultState(), 3);
        }
    }

    private static void placeOilIfReplaceable(World world, BlockFluidBase oilBlock,
                                               BlockPos pos, int flowLevel) {
        if (!isReplaceableForOil(world, pos)) {
            return;
        }

        IBlockState state = flowLevel <= 0
            ? oilBlock.getDefaultState()
            : oilBlock.getDefaultState().withProperty(BlockFluidBase.LEVEL,
                Math.min(MAX_BUILDCRAFT_OIL_FLOW_LEVEL, flowLevel));

        world.setBlockState(pos, state, 2);
    }

    private static boolean isReplaceableForOil(World world, BlockPos pos) {
        if (pos.getY() <= 5 || pos.getY() >= 250 || !world.isBlockLoaded(pos)) {
            return false;
        }

        IBlockState current = world.getBlockState(pos);
        if (current.getBlock() == Blocks.BEDROCK || current.getBlock() == Blocks.WATER
            || current.getBlock() == Blocks.FLOWING_WATER
            || current.getBlock() == Blocks.LAVA || current.getBlock() == Blocks.FLOWING_LAVA) {
            return false;
        }

        return current.getMaterial().isReplaceable() || current.getMaterial().isLiquid()
            || current.getBlock() == Blocks.STONE || current.getBlock() == Blocks.DIRT
            || current.getBlock() == Blocks.GRAVEL || current.getBlock() == Blocks.SAND
            || current.getBlock() == Blocks.GRASS;
    }
}
