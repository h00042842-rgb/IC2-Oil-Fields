package com.mrbrein.ic2oilfields;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fml.common.IWorldGenerator;

public class WorldGenOilField implements IWorldGenerator {
    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        if (world.isRemote || world.provider.getDimension() != 0) {
            return;
        }
        if (random.nextInt(ModConfig.chunksPerDeposit) != 0) {
            return;
        }

        Fluid oil = OilHelper.getOilFluid();
        if (oil == null || !(oil.getBlock() instanceof IFluidBlock)) {
            return;
        }

        Block oilBlock = oil.getBlock();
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

        // Underground reservoir: a flattened ellipsoid made of real IC2 source-fluid blocks.
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    double shape = (dx * dx + dz * dz) / (double) (radius * radius)
                        + (dy * dy) / 4.0D;
                    if (shape <= 1.15D) {
                        placeOilIfReplaceable(world, oilBlock, new BlockPos(x + dx, y + dy, z + dz));
                    }
                }
            }
        }

        // Narrow vertical oil column connects the reservoir to a shallow seep.
        for (int yy = y + 2; yy < surfaceY - 1; yy++) {
            placeOilIfReplaceable(world, oilBlock, new BlockPos(x, yy, z));
        }

        // Some deposits also form a visible surface pool.
        if (random.nextInt(100) < ModConfig.surfacePoolChancePercent) {
            int poolRadius = 1 + random.nextInt(2);
            for (int dx = -poolRadius; dx <= poolRadius; dx++) {
                for (int dz = -poolRadius; dz <= poolRadius; dz++) {
                    if (dx * dx + dz * dz <= poolRadius * poolRadius + 1) {
                        BlockPos poolPos = new BlockPos(x + dx, surfaceY - 1, z + dz);
                        placeOilIfReplaceable(world, oilBlock, poolPos);
                    }
                }
            }
        }
    }

    private static void placeOilIfReplaceable(World world, Block oilBlock, BlockPos pos) {
        if (pos.getY() <= 5 || pos.getY() >= 250) {
            return;
        }
        IBlockState current = world.getBlockState(pos);
        if (current.getBlock() == Blocks.BEDROCK || current.getBlock() == Blocks.WATER
            || current.getBlock() == Blocks.FLOWING_WATER
            || current.getBlock() == Blocks.LAVA || current.getBlock() == Blocks.FLOWING_LAVA) {
            return;
        }
        if (current.getMaterial().isReplaceable() || current.getMaterial().isLiquid()
            || current.getBlock() == Blocks.STONE || current.getBlock() == Blocks.DIRT
            || current.getBlock() == Blocks.GRAVEL || current.getBlock() == Blocks.SAND
            || current.getBlock() == Blocks.GRASS) {
            world.setBlockState(pos, oilBlock.getDefaultState(), 2);
        }
    }
}
