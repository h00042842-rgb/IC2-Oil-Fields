package com.mrbrein.ic2oilfields;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public class GeneratorOilHandler {
    private static final String GENERATOR_CLASS =
        "ic2.core.block.generator.tileentity.TileEntitySemifluidGenerator";
    private final Map<World, Map<TileEntity, Snapshot>> snapshots =
        new WeakHashMap<World, Map<TileEntity, Snapshot>>();

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (world.isRemote) {
            return;
        }

        if (event.phase == TickEvent.Phase.START) {
            Map<TileEntity, Snapshot> current = new IdentityHashMap<TileEntity, Snapshot>();
            for (TileEntity tile : world.loadedTileEntityList) {
                if (!isSemifluidGenerator(tile)) {
                    continue;
                }
                Object tank = findTank(tile);
                FluidStack fluid = getFluid(tank);
                if (fluid != null && fluid.getFluid() != null
                    && ModConfig.oilFluidName.equals(fluid.getFluid().getName())
                    && fluid.amount > 0) {
                    current.put(tile, new Snapshot(tank, fluid.copy(), fluid.amount));
                }
            }
            snapshots.put(world, current);
            return;
        }

        Map<TileEntity, Snapshot> current = snapshots.remove(world);
        if (current == null || current.isEmpty()) {
            return;
        }

        for (Map.Entry<TileEntity, Snapshot> entry : current.entrySet()) {
            TileEntity tile = entry.getKey();
            Snapshot snapshot = entry.getValue();
            if (tile.isInvalid() || tile.getWorld() != world) {
                continue;
            }

            int after = getAmount(snapshot.tank);
            int consumed = Math.max(0, snapshot.amount - after);
            if (consumed > 0) {
                FluidStack currentFluid = getFluid(snapshot.tank);
                if (currentFluid == null || currentFluid.getFluid() == snapshot.fluid.getFluid()) {
                    fill(snapshot.tank, new FluidStack(snapshot.fluid, consumed));
                }
            }

            if (isActive(tile, consumed > 0)) {
                OilWorldData data = OilWorldData.get(world);
                if (data != null && data.advanceGenerator(world, tile.getPos())) {
                    if (getAmount(snapshot.tank) > 0) {
                        drainOneMb(snapshot.tank);
                    }
                }
            }
        }
    }

    private static boolean isSemifluidGenerator(TileEntity tile) {
        return tile != null && GENERATOR_CLASS.equals(tile.getClass().getName());
    }

    private static Object findTank(TileEntity tile) {
        Class<?> type = tile.getClass();
        while (type != null) {
            for (Field field : type.getDeclaredFields()) {
                if ("fluidTank".equals(field.getName())) {
                    try {
                        field.setAccessible(true);
                        return field.get(tile);
                    } catch (Exception ignored) {
                        return null;
                    }
                }
            }
            type = type.getSuperclass();
        }
        return null;
    }

    private static FluidStack getFluid(Object tank) {
        Object value = invoke(tank, "getFluid", new Class<?>[0]);
        return value instanceof FluidStack ? (FluidStack) value : null;
    }

    private static int getAmount(Object tank) {
        Object value = invoke(tank, "getFluidAmount", new Class<?>[0]);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        FluidStack fluid = getFluid(tank);
        return fluid == null ? 0 : fluid.amount;
    }

    private static void fill(Object tank, FluidStack stack) {
        invoke(tank, "fill", new Class<?>[] { FluidStack.class, boolean.class }, stack, true);
    }

    private static void drainOneMb(Object tank) {
        invoke(tank, "drain", new Class<?>[] { int.class, boolean.class }, 1, true);
    }

    private static boolean isActive(TileEntity tile, boolean fallback) {
        Object active = invoke(tile, "getActive", new Class<?>[0]);
        if (!(active instanceof Boolean)) {
            active = invoke(tile, "isActive", new Class<?>[0]);
        }
        if (active instanceof Boolean) {
            return ((Boolean) active).booleanValue();
        }
        Class<?> type = tile.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField("active");
                field.setAccessible(true);
                Object value = field.get(tile);
                if (value instanceof Boolean) {
                    return ((Boolean) value).booleanValue();
                }
            } catch (Exception ignored) {
                // Continue through the IC2 superclass hierarchy.
            }
            type = type.getSuperclass();
        }
        return fallback;
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes,
                                 Object... arguments) {
        if (target == null) {
            return null;
        }
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Method method = type.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method.invoke(target, arguments);
            } catch (NoSuchMethodException ignored) {
                type = type.getSuperclass();
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    private static final class Snapshot {
        private final Object tank;
        private final FluidStack fluid;
        private final int amount;

        private Snapshot(Object tank, FluidStack fluid, int amount) {
            this.tank = tank;
            this.fluid = fluid;
            this.amount = amount;
        }
    }
}
