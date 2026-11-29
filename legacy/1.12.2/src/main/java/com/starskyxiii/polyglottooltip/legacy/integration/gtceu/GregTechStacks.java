package com.starskyxiii.polyglottooltip.legacy.integration.gtceu;

import java.lang.reflect.Method;
import java.util.function.Function;

import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;

import gregtech.api.fluids.GTFluid.GTMaterialFluid;
import gregtech.api.items.materialitem.MetaPrefixItem;
import gregtech.api.items.toolitem.IGTTool;
import gregtech.api.pipenet.block.material.BlockMaterialPipe;
import gregtech.api.pipenet.block.material.ItemBlockMaterialPipe;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.material.Material;
import gregtech.api.unification.material.properties.PropertyKey;
import gregtech.api.unification.ore.OrePrefix;
import gregtech.api.unification.stack.UnificationEntry;
import gregtech.common.blocks.BlockCompressed;
import gregtech.common.blocks.BlockFrame;
import gregtech.common.blocks.BlockMaterialBase;
import gregtech.common.blocks.BlockOre;
import gregtech.common.blocks.MaterialItemBlock;
import gregtech.common.blocks.OreItemBlock;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

final class GregTechStacks {
    private GregTechStacks() {}

    static boolean accepts(Item item) {
        return MetaPrefixItem.class.isInstance(item) || item instanceof OreItemBlock
                || item instanceof MaterialItemBlock || item instanceof ItemBlockMaterialPipe
                || IGTTool.class.isInstance(item);
    }

    static GregTechName item(ItemStack stack, String actual) {
        Item item = stack.func_77973_b();
        if (MetaPrefixItem.class.isInstance(item)) {
            return prefix((OrePrefix) invoke(ItemMethods.PREFIX, item),
                    (Material) invoke(ItemMethods.MATERIAL, item, stack));
        }
        if (IGTTool.class.isInstance(item)) {
            Material toolMaterial = (Material) invoke(ItemMethods.TOOL_MATERIAL, item, stack);
            return toolMaterial == null ? null : GregTechName.tool(item.func_77658_a(), toolMaterial.getUnlocalizedName());
        }
        Block block = ((ItemBlock) item).func_179223_d();
        if (item instanceof OreItemBlock && block instanceof BlockOre) {
            UnificationEntry entry = OreDictUnifier.getUnificationEntry(stack);
            GregTechName unified = entry == null ? null : prefix(entry.orePrefix, entry.material);
            if (unified != null && unified.matches(actual, GregTechName.PRIMARY)) {
                return unified;
            }
            BlockOre ore = (BlockOre) block;
            OrePrefix stone = ore.func_176203_a(stack.func_77952_i()).func_177229_b(ore.STONE_TYPE).processingPrefix;
            return prefix(stone, ore.field_149764_J);
        }
        if (item instanceof MaterialItemBlock && (block instanceof BlockCompressed || block instanceof BlockFrame)) {
            return prefix(block instanceof BlockFrame ? OrePrefix.frameGt : OrePrefix.block,
                    ((BlockMaterialBase) block).getGtMaterial(stack));
        }
        if (item instanceof ItemBlockMaterialPipe && block instanceof BlockMaterialPipe) {
            BlockMaterialPipe<?, ?, ?> pipe = (BlockMaterialPipe<?, ?, ?>) block;
            return prefix(pipe.getPrefix(), pipe.getItemMaterial(stack));
        }
        return null;
    }

    private static GregTechName prefix(OrePrefix prefix, Material material) {
        return prefix == null || material == null ? null : GregTechName.prefix(material.getUnlocalizedName(),
                prefix.name(), material.hasProperty(PropertyKey.POLYMER));
    }

    static Function<SecondaryDictionary, String> fluid(FluidStack stack, String actual) {
        if (!(stack.getFluid() instanceof GTMaterialFluid)) {
            return null;
        }
        TextComponentTranslation component = ((GTMaterialFluid) stack.getFluid()).toTextComponentTranslation();
        GregTechName name = language -> GregTechName.fluid(component, language);
        return name.matches(actual, GregTechName.PRIMARY) ? dictionary -> name.translate(dictionary::get) : null;
    }

    // These two item types inherit optional wrench and renderer APIs absent from the compile classpath.
    private static final class ItemMethods {
        static final Method PREFIX = ReflectionHelper.findMethod(MetaPrefixItem.class, "getOrePrefix", null);
        static final Method MATERIAL = ReflectionHelper.findMethod(MetaPrefixItem.class, "getMaterial", null, ItemStack.class);
        static final Method TOOL_MATERIAL = ReflectionHelper.findMethod(IGTTool.class, "getToolMaterial", null, ItemStack.class);
    }

    private static Object invoke(Method method, Object item, Object... args) {
        try {
            return method.invoke(item, args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not call " + method, error);
        }
    }
}
