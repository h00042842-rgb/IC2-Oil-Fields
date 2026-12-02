package com.mrbrein.ic2oilfields;

import net.minecraft.block.Block;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.IFluidBlock;

public final class OilHelper {
    private OilHelper() { }

    public static Fluid getOilFluid() {
        return FluidRegistry.getFluid(ModConfig.oilFluidName);
    }

    public static boolean isOilBlock(World world, BlockPos pos) {
        if (world == null || pos == null) {
            return false;
        }
        Block block = world.getBlockState(pos).getBlock();
        if (!(block instanceof IFluidBlock)) {
            return false;
        }
        Fluid fluid = ((IFluidBlock) block).getFluid();
        return fluid != null && ModConfig.oilFluidName.equals(fluid.getName());
    }
}
