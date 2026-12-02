package com.mrbrein.ic2oilfields.mixin;

import com.mrbrein.ic2oilfields.ModBlocks;
import com.mrbrein.ic2oilfields.OilHelper;
import com.mrbrein.ic2oilfields.OilWorldData;

import ic2.core.block.machine.tileentity.TileEntityMiner;
import ic2.core.block.machine.tileentity.TileEntityPump;
import ic2.core.util.LiquidUtil;
import ic2.core.util.PumpUtil;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = TileEntityPump.class, remap = false)
public abstract class TileEntityPumpMixin {

    @Shadow(remap = false)
    @Final
    protected FluidTank fluidTank;

    @Shadow(remap = false)
    public int operationLength;

    @Shadow(remap = false)
    public abstract EnumFacing getFacing();

    /**
     * Replaces the IC2 pump algorithm for configured oil only.
     *
     * IC2 2.8.222 searches for a drainable source and calls LiquidUtil.drainBlock,
     * which removes that source immediately. For oil we instead:
     *  - keep the source block in the world;
     *  - locate a connected flowing oil block (canDrain == false);
     *  - remove a flowing block only after its represented amount has been pumped;
     *  - produce 1 mB per 600 active world ticks;
     *  - replace the source with a depleted marker after 1000 mB.
     *
     * Non-oil fluids and fluid handlers keep their regular IC2 behavior.
     */
    @Overwrite(remap = false)
    public FluidStack pump(BlockPos searchPos, boolean simulate, TileEntityMiner miner) {
        TileEntityPump self = (TileEntityPump) (Object) this;
        World world = self.getWorld();
        if (world == null || world.isRemote || searchPos == null) {
            return null;
        }

        int space = this.fluidTank.getCapacity() - this.fluidTank.getFluidAmount();
        if (space <= 0) {
            return null;
        }

        // Preserve IC2's adjacent tank/pipe behavior.
        if (miner == null) {
            TileEntity adjacent = world.getTileEntity(searchPos);
            EnumFacing drainSide = this.getFacing().getOpposite();
            if (adjacent != null && LiquidUtil.isFluidTile(adjacent, drainSide)) {
                return LiquidUtil.drainTile(adjacent, drainSide, Math.min(space, 1000), simulate);
            }
        }

        // Keep IC2's source discovery (including miner-provided liquid positions).
        BlockPos sourcePos = miner != null && miner.canProvideLiquid
            ? miner.liquidPos
            : PumpUtil.searchFluidSource(world, searchPos);

        if (sourcePos == null) {
            return null;
        }

        // Oil uses the new flow-only extraction path.
        if (OilHelper.isOilSource(world, sourcePos)) {
            if (space < 1) {
                return null;
            }

            OilWorldData data = OilWorldData.get(world);
            if (data == null || data.isPumpSourceDepleted(world, sourcePos)) {
                return null;
            }

            BlockPos flowPos = data.getFlowTarget(world, sourcePos);
            if (flowPos != null && !OilHelper.isFlowingOil(world, flowPos)) {
                data.clearFlowTarget(world, sourcePos);
                flowPos = null;
            }

            if (flowPos == null && data.shouldSearchForFlow(world, sourcePos)) {
                flowPos = OilHelper.findFlowingOil(world, sourcePos, 7);
                if (flowPos != null) {
                    int flowCapacity = OilHelper.getFlowCapacityMb(world, flowPos);
                    data.setFlowTarget(world, sourcePos, flowPos, flowCapacity);
                }
            }

            if (flowPos == null) {
                return null;
            }

            Fluid oil = OilHelper.getFluidAt(world, sourcePos);
            if (oil == null) {
                return null;
            }

            // Simulation lets IC2 advance its operation timer, but does not touch world data.
            if (simulate) {
                return new FluidStack(oil, 1);
            }

            int operationTicks = Math.max(1, this.operationLength);
            return data.advanceFlowExtraction(world, sourcePos, flowPos, operationTicks)
                ? new FluidStack(oil, 1)
                : null;
        }

        // All other source fluids retain the original IC2 1000 mB operation.
        if (space < 1000) {
            return null;
        }
        return LiquidUtil.drainBlock(world, sourcePos, simulate);
    }
}
