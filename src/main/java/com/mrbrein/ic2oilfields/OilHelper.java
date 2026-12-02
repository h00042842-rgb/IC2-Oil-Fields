package com.mrbrein.ic2oilfields;

import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidBlock;
import net.minecraftforge.fluids.FluidRegistry;

public final class OilHelper {
    private OilHelper() { }

    public static boolean isConfiguredOil(Fluid fluid) {
        return fluid != null
            && ModConfig.oilFluidName != null
            && !ModConfig.oilFluidName.trim().isEmpty()
            && ModConfig.oilFluidName.equalsIgnoreCase(fluid.getName());
    }

    public static Fluid getOilFluid() {
        return ModConfig.oilFluidName == null ? null : FluidRegistry.getFluid(ModConfig.oilFluidName);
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
     * IC2's own PumpUtil treats IFluidBlock.canDrain() == true as a source
     * (flow decay 0). Flow blocks are the same fluid with canDrain() == false.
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
        Block block = world.getBlockState(pos).getBlock();
        IFluidBlock fluidBlock = (IFluidBlock) block;
        return !fluidBlock.canDrain(world, pos)
            && Math.abs(fluidBlock.getFilledPercentage(world, pos)) > 0.0001F;
    }

    /**
     * Finds the nearest non-source oil block around a source.
     * Search is limited to loaded chunks and the natural IC2 pump search range.
     */
    public static BlockPos findFlowingOil(World world, BlockPos sourcePos, int radius) {
        if (world == null || sourcePos == null) {
            return null;
        }

        int horizontalRadius = Math.max(1, Math.min(7, radius));
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int ring = 1; ring <= horizontalRadius; ring++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                            continue;
                        }

                        cursor.setPos(
                            sourcePos.getX() + dx,
                            sourcePos.getY() + dy,
                            sourcePos.getZ() + dz
                        );

                        if (!world.isBlockLoaded(cursor)) {
                            continue;
                        }
                        if (isFlowingOil(world, cursor)) {
                            return new BlockPos(cursor);
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Converts Forge's 0..1 block fill ratio into the amount represented by
     * this flowing block. A source block is never passed here.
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
