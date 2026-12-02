package com.mrbrein.ic2oilfields.mixin;

import com.mrbrein.ic2oilfields.ModBlocks;
import com.mrbrein.ic2oilfields.OilHelper;
import com.mrbrein.ic2oilfields.OilWorldData;

import ic2.core.block.machine.tileentity.TileEntityPump;
import ic2.core.util.LiquidUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = TileEntityPump.class, remap = false)
public abstract class TileEntityPumpMixin {

    /*
     * IC2 2.8.222 does not call IFluidBlock.drain() or World.setBlockToAir()
     * from TileEntityPump.pump(). It delegates source removal to
     * LiquidUtil.drainBlock(World, BlockPos, boolean). Redirect that exact
     * call so the original method cannot remove the oil block prematurely.
     */
    @Redirect(
        method = "pump",
        at = @At(
            value = "INVOKE",
            target = "Lic2/core/util/LiquidUtil;drainBlock(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraftforge/fluids/FluidStack;",
            remap = false
        ),
        remap = false
    )
    private FluidStack ic2oilfields$controlOilDrain(World world, BlockPos sourcePos,
                                                     boolean doDrain) {
        if (!OilHelper.isOilBlock(world, sourcePos) || world.isRemote) {
            return LiquidUtil.drainBlock(world, sourcePos, doDrain);
        }

        Fluid oil = OilHelper.getOilFluid();
        if (oil == null) {
            return null;
        }

        // IC2 calls the method in simulation mode when checking availability.
        // A simulation must not advance the reservoir's active-time counter.
        if (!doDrain) {
            return new FluidStack(oil, 1000);
        }

        OilWorldData data = OilWorldData.get(world);
        if (data == null || !data.advancePump(world, sourcePos)) {
            // Returning null prevents IC2 from receiving fluid or deleting the source.
            return null;
        }

        // The final 1000 mB is delivered once, then the source becomes a marker block.
        world.setBlockState(sourcePos, ModBlocks.DEPLETED_OIL.getDefaultState(), 3);
        return new FluidStack(oil, 1000);
    }
}
