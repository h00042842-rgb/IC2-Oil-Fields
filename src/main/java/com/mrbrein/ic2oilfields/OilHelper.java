package com.mrbrein.ic2oilfields;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fml.common.Loader;

public final class OilHelper {
    private static final int MAX_CONNECTED_FLUID_BLOCKS = 32768;

    private OilHelper() { }

    /**
     * BuildCraft Energy 7.99 registers raw crude oil as the Forge fluid "oil".
     * IC2 Experimental does not register crude oil itself.
     */
    public static boolean isBuildCraftEnergyLoaded() {
        return Loader.isModLoaded("buildcraftenergy");
    }

    public static boolean isConfiguredOil(Fluid fluid) {
        return isBuildCraftEnergyLoaded()
            && fluid != null
            && ModConfig.oilFluidName != null
            && !ModConfig.oilFluidName.trim().isEmpty()
            && ModConfig.oilFluidName.equalsIgnoreCase(fluid.getName());
    }

    public static Fluid getOilFluid() {
        if (!isBuildCraftEnergyLoaded() || ModConfig.oilFluidName == null) {
            return null;
        }
        return FluidRegistry.getFluid(ModConfig.oilFluidName);
    }

    public static Fluid getFluidAt(World world, BlockPos pos) {
        if (world == null || pos == null || !world.isBlockLoaded(pos)) {
            return null;
        }

        Block block = world.getBlockState(pos).getBlock();
        if (!(block instanceof IFluidBlock)) {
            return null;
        }

        Fluid fluid = ((IFluidBlock) block).getFluid();
        return isConfiguredOil(fluid) ? fluid : null;
    }

    /**
     * IC2 PumpUtil treats IFluidBlock.canDrain() == true as a source.
     * Flowing BuildCraft oil blocks return false here.
     */
    public static boolean isOilSource(World world, BlockPos pos) {
        if (getFluidAt(world, pos) == null) {
            return false;
        }
        Block block = world.getBlockState(pos).getBlock();
        return ((IFluidBlock) block).canDrain(world, pos);
    }

    public static boolean isFlowingOil(World world, BlockPos pos) {
        if (getFluidAt(world, pos) == null) {
            return false;
        }

        IFluidBlock fluidBlock = (IFluidBlock) world.getBlockState(pos).getBlock();
        return !fluidBlock.canDrain(world, pos)
            && Math.abs(fluidBlock.getFilledPercentage(world, pos)) > 0.0001F;
    }

    /**
     * Finds a flowing block in the same connected oil body as the source.
     *
     * A simple 7-block box search misses BuildCraft oil wells: their source blocks
     * can form large connected deposits, while the actual flowing edge can be far
     * from the source selected by IC2 PumpUtil. This bounded BFS walks only loaded
     * blocks of the exact configured BuildCraft oil fluid and never loads chunks.
     */
    public static BlockPos findFlowingOil(World world, BlockPos sourcePos, int radius) {
        if (world == null || sourcePos == null || !isOilSource(world, sourcePos)) {
            return null;
        }

        int searchRadius = Math.max(1, Math.min(64, radius));
        ArrayDeque<BlockPos> queue = new ArrayDeque<BlockPos>();
        Set<Long> visited = new HashSet<Long>();

        BlockPos start = new BlockPos(sourcePos);
        queue.addLast(start);
        visited.add(start.toLong());

        int inspected = 0;
        while (!queue.isEmpty() && inspected < MAX_CONNECTED_FLUID_BLOCKS) {
            BlockPos current = queue.removeFirst();
            inspected++;

            if (!current.equals(sourcePos) && isFlowingOil(world, current)) {
                return current;
            }

            for (EnumFacing side : EnumFacing.values()) {
                BlockPos next = current.offset(side);

                if (Math.abs(next.getX() - sourcePos.getX()) > searchRadius
                    || Math.abs(next.getY() - sourcePos.getY()) > searchRadius
                    || Math.abs(next.getZ() - sourcePos.getZ()) > searchRadius) {
                    continue;
                }
                if (!world.isBlockLoaded(next) || getFluidAt(world, next) == null) {
                    continue;
                }

                long key = next.toLong();
                if (visited.add(key)) {
                    queue.addLast(next);
                }
            }
        }

        return null;
    }

    /**
     * A flowing block's Forge fill ratio is the share of a 1000 mB block occupied
     * by this fluid. Source blocks are never passed to this method.
     */
    public static int getFlowCapacityMb(World world, BlockPos pos) {
        if (!isFlowingOil(world, pos)) {
            return 1;
        }

        IFluidBlock fluidBlock = (IFluidBlock) world.getBlockState(pos).getBlock();
        float filled = Math.abs(fluidBlock.getFilledPercentage(world, pos));
        if (Float.isNaN(filled) || Float.isInfinite(filled)) {
            return 1;
        }

        int amount = Math.round(filled * 1000.0F);
        return Math.max(1, Math.min(1000, amount));
    }
}
