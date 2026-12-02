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

    public boolean advancePump(World world, BlockPos pos) {
        Entry entry = getEntry("P", world, pos);
        if (entry.depleted) {
            return true;
        }

        long now = world.getTotalWorldTime();
        if (entry.lastPumpTick < 0L) {
            entry.lastPumpTick = now;
        } else {
            long delta = now - entry.lastPumpTick;
            // A pump operation is normally completed every 20 ticks. A longer gap means it was paused.
            if (delta > 0L && delta <= 40L) {
                entry.progress += delta;
            }
            entry.lastPumpTick = now;
        }

        if (entry.progress >= PUMP_ACTIVE_TICKS) {
            entry.depleted = true;
            markDirty();
            return true;
        }
        markDirtyPeriodically(world, entry);
        return false;
    }

    public boolean isPumpDepleted(World world, BlockPos pos) {
        Entry entry = getEntry("P", world, pos);
        return entry.depleted;
    }

    public boolean advanceGenerator(World world, BlockPos pos) {
        Entry entry = getEntry("G", world, pos);
        entry.progress++;
        if (entry.progress >= GENERATOR_TICKS_PER_MB) {
            entry.progress -= GENERATOR_TICKS_PER_MB;
            markDirty();
            return true;
        }
        markDirtyPeriodically(world, entry);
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

    private void markDirtyPeriodically(World world, Entry entry) {
        long now = world.getTotalWorldTime();
        if (now % 20L == 0L) {
            markDirty();
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        entries.clear();
        NBTTagList list = nbt.getTagList("entries", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            Entry entry = new Entry();
            entry.progress = tag.getLong("progress");
            entry.lastPumpTick = tag.getLong("lastPumpTick");
            entry.depleted = tag.getBoolean("depleted");
            entries.put(tag.getString("key"), entry);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (Map.Entry<String, Entry> mapEntry : entries.entrySet()) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("key", mapEntry.getKey());
            tag.setLong("progress", mapEntry.getValue().progress);
            tag.setLong("lastPumpTick", mapEntry.getValue().lastPumpTick);
            tag.setBoolean("depleted", mapEntry.getValue().depleted);
            list.appendTag(tag);
        }
        nbt.setTag("entries", list);
        return nbt;
    }

    private static final class Entry {
        private long progress;
        private long lastPumpTick = -1L;
        private boolean depleted;
    }
}
