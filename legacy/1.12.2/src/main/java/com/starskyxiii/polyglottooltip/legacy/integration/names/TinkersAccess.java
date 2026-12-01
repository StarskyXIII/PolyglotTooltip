package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;

final class TinkersAccess {
    private final Class<?> part;
    private final Class<?> boltCore;
    private final Class<?> tool;
    private final Class<?> armor;
    private final Class<?> pattern;
    private final MethodHandle patternPart;
    private final MethodHandle armorRepairParts;
    private final MethodHandle materialOf;
    private final MethodHandle identifier;
    private final MethodHandle baseMaterials;
    private final MethodHandle materialsOf;
    private final MethodHandle repairParts;

    TinkersAccess(ClassLoader loader) throws ReflectiveOperationException {
        part = loader.loadClass("slimeknights.tconstruct.library.tools.IToolPart");
        pattern = loader.loadClass("slimeknights.tconstruct.library.tools.Pattern");
        boltCore = optionalClass(loader, "slimeknights.tconstruct.tools.ranged.item.BoltCore");
        armor = optionalClass(loader, "c4.conarm.lib.armor.ArmorCore");
        tool = loader.loadClass("slimeknights.tconstruct.library.tools.ToolCore");
        Class<?> material = loader.loadClass("slimeknights.tconstruct.library.materials.Material");
        Class<?> util = loader.loadClass("slimeknights.tconstruct.library.utils.TinkerUtil");
        Class<?> tags = loader.loadClass("slimeknights.tconstruct.library.utils.TagUtil");
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        patternPart = lookup.findStatic(pattern, "getPartFromTag", MethodType.methodType(Item.class, ItemStack.class));
        armorRepairParts = armor == null ? null : repairPartsOf(armor);
        materialOf = lookup.findStatic(util, "getMaterialFromStack", MethodType.methodType(material, ItemStack.class))
                .asType(MethodType.methodType(Object.class, ItemStack.class));
        identifier = lookup.findVirtual(material, "getIdentifier", MethodType.methodType(String.class))
                .asType(MethodType.methodType(String.class, Object.class));
        baseMaterials = lookup.findStatic(tags, "getBaseMaterialsTagList",
                MethodType.methodType(NBTTagList.class, ItemStack.class));
        materialsOf = lookup.findStatic(util, "getMaterialsFromTagList",
                MethodType.methodType(List.class, NBTTagList.class));
        repairParts = repairPartsOf(tool);
    }

    private static Class<?> optionalClass(ClassLoader loader, String name) {
        try {
            return loader.loadClass(name);
        } catch (ClassNotFoundException absent) {
            return null;
        }
    }

    private static MethodHandle repairPartsOf(Class<?> type) throws ReflectiveOperationException {
        return MethodHandles.publicLookup().findVirtual(type, "getRepairParts", MethodType.methodType(int[].class))
                .asType(MethodType.methodType(int[].class, Object.class));
    }

    boolean isPart(Item item) {
        return part.isInstance(item);
    }

    boolean isBoltCore(Item item) {
        return boltCore != null && boltCore.isInstance(item);
    }

    boolean isTool(Item item) {
        return tool.isInstance(item) || armor != null && armor.isInstance(item);
    }

    boolean isPattern(Item item) {
        return pattern.isInstance(item);
    }

    Item patternPart(ItemStack stack) throws Throwable {
        return (Item) patternPart.invokeExact(stack);
    }

    String partMaterial(ItemStack stack) throws Throwable {
        return (String) identifier.invokeExact(materialOf.invokeExact(stack));
    }

    private List<?> materials(ItemStack stack) throws Throwable {
        return (List<?>) materialsOf.invokeExact((NBTTagList) baseMaterials.invokeExact(stack));
    }

    List<String> boltMaterials(ItemStack stack) throws Throwable {
        List<?> all = materials(stack);
        List<String> ids = new ArrayList<>(2);
        for (int slot = 0; slot < Math.min(2, all.size()); slot++) {
            String id = (String) identifier.invokeExact((Object) all.get(slot));
            if (!"unknown".equals(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    List<String> toolMaterials(ItemStack stack) throws Throwable {
        List<?> all = materials(stack);
        Set<String> ids = new LinkedHashSet<>();
        Item item = stack.func_77973_b();
        MethodHandle indices = tool.isInstance(item) ? repairParts : armorRepairParts;
        for (int index : (int[]) indices.invokeExact((Object) item)) {
            if (index < all.size()) {
                ids.add((String) identifier.invokeExact((Object) all.get(index)));
            }
        }
        return new ArrayList<>(ids);
    }
}
