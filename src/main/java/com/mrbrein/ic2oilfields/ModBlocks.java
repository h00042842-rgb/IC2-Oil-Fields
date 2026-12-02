package com.mrbrein.ic2oilfields;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = IC2OilFields.MODID)
public final class ModBlocks {
    public static final Block DEPLETED_OIL = new Block(Material.GROUND) {
        {
            setRegistryName(new ResourceLocation(IC2OilFields.MODID, "depleted_oil"));
            setUnlocalizedName(IC2OilFields.MODID + ".depleted_oil");
            setHardness(0.5F);
            setResistance(2.0F);
            setSoundType(SoundType.GROUND);
            setCreativeTab(null);
        }

        @Override
        public Item getItemDropped(net.minecraft.block.state.IBlockState state,
                                   java.util.Random random, int fortune) {
            return Items.AIR;
        }
    };

    private ModBlocks() { }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(DEPLETED_OIL);
    }
}
