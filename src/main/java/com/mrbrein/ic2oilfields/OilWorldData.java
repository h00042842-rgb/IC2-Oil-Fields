package com.mrbrein.ic2oilfields;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

public class OilWorldData extends WorldSavedData {
    private static final String DATA_NAME = "ic2oilfields_state";

    public static final long PUMP_ACTIVE_TICKS = 25L * 24000L;
    public static final int PUMP_MILLIBUCKETS = 1000;
    public static final int PUMP_TICKS_PER_MB = (int) (PUMP_ACTIVE_TICKS / PUMP_MILLIBUCKETS);
    public static final int GENERATOR_TICKS_PER_MB = 30 * 24000 / 1000;

    private final Map<String, Entry> entries = new HashMap<String, Entry>();

    public OilWorldData() {
        super(DATA_NAME);
    }

    public static OilWorldData get(World world) {
        if (world == null || world.isRemote || !(world instanceof WorldServer)) {
            return null;
        }

        MapStorage storage = ((WorldServer) world).getPerWorldStorage();
        OilWorldData data = (OilWorldData) storage.getOrLoadData(OilWorldData.class, DATA_NAME);
        if (data == null) {
            data = new OilWorldData();
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    public boolean isPumpSourceDepleted(World world, BlockPos sourcePos) {
        Entry entry = getEntry("P", world, sourcePos);
        return entry.depleted || entry.extractedMb >= PUMP_MILLIBUCKETS;
    }

    public BlockPos getFlowTarget(World world, BlockPos sourcePos) {
        Entry entry = getEntry("P", world, sourcePos);
        return entry.hasFlowTarget
            ? new BlockPos(entry.flowX, entry.flowY, entry.flowZ)
            : null;
    }

    public void setFlowTarget(World world, BlockPos sourcePos, BlockPos flowPos, int flowCapacityMb) {
        Entry entry = getEntry("P", world, sourcePos);
        if (entry.hasFlowTarget
            && entry.flowX == flowPos.getX()
            && entry.flowY == flowPos.getY()
            && entry.flowZ == flowPos.getZ()) {
            return;
        }

        entry.hasFlowTarget = true;
        entry.flowX = flowPos.getX();
        entry.flowY = flowPos.getY();
        entry.flowZ = flowPos.getZ();
        entry.flowCapacityMb = Math.max(1, Math.min(1000, flowCapacityMb));
        entry.flowDrainedMb = 0;
        markDirty();
    }

    public void clearFlowTarget(World world, BlockPos sourcePos) {
        Entry entry = getEntry("P", world, sourcePos);
        if (entry.hasFlowTarget || entry.flowDrainedMb != 0) {
            entry.hasFlowTarget = false;
            entry.flowDrainedMb = 0;
            entry.flowCapacityMb = 1000;
            markDirty();
        }
    }

    public boolean shouldSearchForFlow(World world, BlockPos sourcePos) {
        Entry entry = getEntry("P", world, sourcePos);
        long now = world.getTotalWorldTime();
        // Connected BuildCraft oil deposits can be large; throttle the bounded BFS.
        if (entry.lastFlowSearchTick == Long.MIN_VALUE || now - entry.lastFlowSearchTick >= 40L) {
            entry.lastFlowSearchTick = now;
            return true;
        }
        return false;
    }

    /**
     * Advances only while the pump completes real extraction operations and a flowing oil
     * block is still present. Each 600 active world ticks yield exactly 1 mB.
     */
    public boolean advanceFlowExtraction(World world, BlockPos sourcePos, BlockPos flowPos,
                                          int operationLength) {
        Entry entry = getEntry("P", world, sourcePos);
        if (entry.depleted || entry.extractedMb >= PUMP_MILLIBUCKETS
            || !OilHelper.isOilSource(world, sourcePos)
            || !OilHelper.isFlowingOil(world, flowPos)) {
            return false;
        }

        if (!entry.hasFlowTarget
            || entry.flowX != flowPos.getX()
            || entry.flowY != flowPos.getY()
            || entry.flowZ != flowPos.getZ()) {
            setFlowTarget(world, sourcePos, flowPos, OilHelper.getFlowCapacityMb(world, flowPos));
        }

        long now = world.getTotalWorldTime();
        long elapsed;
        if (entry.lastPumpTick < 0L) {
            elapsed = Math.max(1, Math.min(40, operationLength));
        } else {
            elapsed = now - entry.lastPumpTick;
        }
        entry.lastPumpTick = now;

        // A gap larger than two normal pump cycles means the pump was paused.
        if (elapsed > 0L && elapsed <= 40L) {
            entry.progress += elapsed;
        }

        if (entry.progress < PUMP_TICKS_PER_MB) {
            if (now % 20L == 0L) {
                markDirty();
            }
            return false;
        }

        entry.progress -= PUMP_TICKS_PER_MB;
        entry.extractedMb++;
        entry.flowDrainedMb++;

        if (entry.flowDrainedMb >= entry.flowCapacityMb) {
            if (OilHelper.isFlowingOil(world, flowPos)) {
                world.setBlockToAir(flowPos);
            }
            entry.hasFlowTarget = false;
            entry.flowDrainedMb = 0;
            entry.flowCapacityMb = 1000;
        }

        if (entry.extractedMb >= PUMP_MILLIBUCKETS) {
            entry.depleted = true;
            if (OilHelper.isOilSource(world, sourcePos)) {
                world.setBlockState(sourcePos, ModBlocks.DEPLETED_OIL.getDefaultState(), 3);
            }
            entry.hasFlowTarget = false;
            entry.flowDrainedMb = 0;
        }

        markDirty();
        return true;
    }

    public boolean advanceGenerator(World world, BlockPos pos) {
        Entry entry = getEntry("G", world, pos);
        entry.progress++;
        if (entry.progress >= GENERATOR_TICKS_PER_MB) {
            entry.progress -= GENERATOR_TICKS_PER_MB;
            markDirty();
            return true;
        }
        if (world.getTotalWorldTime() % 20L == 0L) {
            markDirty();
        }
        return false;
    }

    private Entry getEntry(String type, World world, BlockPos pos) {
        String key = type + ":" + world.provider.getDimension() + ":"
            + pos.getX() + ":" + pos.getY() + ":" + pos.getZ();
        Entry entry = entries.get(key);
        if (entry == null) {
            entry = new Entry();
            entries.put(key, entry);
            markDirty();
        }
        return entry;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        entries.clear();
        NBTTagList list = nbt.getTagList("entries", Constants.NBT.TAG_COMPOUND);

        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            String key = tag.getString("key");
            Entry entry = new Entry();
            long savedProgress = tag.getLong("progress");

            // Migrate pump progress saved by previous addon builds.
            if (key.startsWith("P:") && !tag.hasKey("extractedMb")) {
                entry.extractedMb = (int) Math.min(PUMP_MILLIBUCKETS,
                    savedProgress / PUMP_TICKS_PER_MB);
                entry.progress = savedProgress % PUMP_TICKS_PER_MB;
            } else {
                entry.progress = savedProgress;
                entry.extractedMb = tag.getInteger("extractedMb");
            }

            entry.lastPumpTick = tag.hasKey("lastPumpTick")
                ? tag.getLong("lastPumpTick") : -1L;
            entry.depleted = tag.getBoolean("depleted");
            entry.hasFlowTarget = tag.getBoolean("hasFlowTarget");
            entry.flowX = tag.getInteger("flowX");
            entry.flowY = tag.getInteger("flowY");
            entry.flowZ = tag.getInteger("flowZ");
            entry.flowCapacityMb = tag.hasKey("flowCapacityMb")
                ? Math.max(1, Math.min(1000, tag.getInteger("flowCapacityMb"))) : 1000;
            entry.flowDrainedMb = tag.getInteger("flowDrainedMb");
            entry.lastFlowSearchTick = tag.hasKey("lastFlowSearchTick")
                ? tag.getLong("lastFlowSearchTick") : Long.MIN_VALUE;
            entries.put(key, entry);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();

        for (Map.Entry<String, Entry> mapEntry : entries.entrySet()) {
            Entry entry = mapEntry.getValue();
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("key", mapEntry.getKey());
            tag.setLong("progress", entry.progress);
            tag.setInteger("extractedMb", entry.extractedMb);
            tag.setLong("lastPumpTick", entry.lastPumpTick);
            tag.setBoolean("depleted", entry.depleted);
            tag.setBoolean("hasFlowTarget", entry.hasFlowTarget);
            tag.setInteger("flowX", entry.flowX);
            tag.setInteger("flowY", entry.flowY);
            tag.setInteger("flowZ", entry.flowZ);
            tag.setInteger("flowCapacityMb", entry.flowCapacityMb);
            tag.setInteger("flowDrainedMb", entry.flowDrainedMb);
            tag.setLong("lastFlowSearchTick", entry.lastFlowSearchTick);
            list.appendTag(tag);
        }

        nbt.setTag("entries", list);
        return nbt;
    }

    private static final class Entry {
        private long progress;
        private long lastPumpTick = -1L;
        private long lastFlowSearchTick = Long.MIN_VALUE;
        private int extractedMb;
        private boolean depleted;
        private boolean hasFlowTarget;
        private int flowX;
        private int flowY;
        private int flowZ;
        private int flowCapacityMb = 1000;
        private int flowDrainedMb;
    }
}
