package com.mrbrein.ic2oilfields.mixin;

import com.mrbrein.ic2oilfields.ModBlocks;
import com.mrbrein.ic2oilfields.OilHelper;
import com.mrbrein.ic2oilfields.OilWorldData;

import ic2.core.block.machine.tileentity.TileEntityPump;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = TileEntityPump.class, remap = false)
public abstract class TileEntityPumpMixin {

    @Redirect(
        method = "pump",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/IFluidBlock;drain(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraftforge/fluids/FluidStack;"
        )
    )
    private FluidStack ic2oilfields$waitForOilReserve(IFluidBlock fluidBlock,
                                                       World world, BlockPos pos,
                                                       boolean doDrain) {
        if (!doDrain || !OilHelper.isOilBlock(world, pos) || world.isRemote) {
            return fluidBlock.drain(world, pos, doDrain);
        }

        OilWorldData data = OilWorldData.get(world);
        if (data != null && data.advancePump(world, pos)) {
            return new FluidStack(fluidBlock.getFluid(), 1000);
        }
        // The IC2 pump's following setBlockToAir call is redirected below, so the source remains.
        return null;
    }

    @Redirect(
        method = "pump",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;setBlockToAir(Lnet/minecraft/util/math/BlockPos;)Z"
        )
    )
    private boolean ic2oilfields$keepDepletedSource(World world, BlockPos pos) {
        if (OilHelper.isOilBlock(world, pos) && !world.isRemote) {
            OilWorldData data = OilWorldData.get(world);
            if (data != null && data.isPumpDepleted(world, pos)) {
                world.setBlockState(pos, ModBlocks.DEPLETED_OIL.getDefaultState(), 3);
                return true;
            }
            return false;
        }
        return world.setBlockToAir(pos);
    }
}
