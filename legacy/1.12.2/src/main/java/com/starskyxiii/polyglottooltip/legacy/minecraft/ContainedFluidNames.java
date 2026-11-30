package com.starskyxiii.polyglottooltip.legacy.minecraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.starskyxiii.polyglottooltip.legacy.Settings;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.IFluidTankProperties;

final class ContainedFluidNames {
    private ContainedFluidNames() {}

    static List<String> titles(ItemStack stack, List<String> lines, SecondaryNames titles, Settings settings) {
        if (lines.size() < 2 || stack == null || stack.func_190926_b() || SecondaryLanguages.dictionaries().isEmpty()) {
            return titles.names();
        }
        try {
            List<SecondaryNames> visible = new ArrayList<>();
            for (FluidStack fluid : contents(stack)) {
                String primary = SecondaryNames.plain(fluid.getLocalizedName());
                if (!primary.isEmpty() && lines.subList(1, lines.size()).stream()
                        .anyMatch(line -> mentions(SecondaryNames.plain(line), primary, true))) {
                    SecondaryNames translated = FluidSecondaryNames.forContainer(fluid, primary, settings);
                    if (!translated.isEmpty()) {
                        visible.add(translated);
                    }
                }
            }
            return combine(lines.get(0), titles, visible, settings.displayLanguages());
        } catch (RuntimeException error) {
            FailureLog.debug("fluid-container|" + FailureLog.failureKey(stack.func_77973_b(), error),
                    "Could not resolve contained fluid names", error);
            return titles.names();
        }
    }

    static List<String> combine(String primary, SecondaryNames titles, List<SecondaryNames> fluids,
                                List<String> languages) {
        if (fluids.isEmpty()) {
            return titles.names();
        }
        Map<String, String> detailedTitles = new LinkedHashMap<>();
        Set<String> detailedBases = new LinkedHashSet<>();
        for (String language : languages) {
            String title = titles.byLanguage().get(language);
            String base = title == null ? SecondaryNames.plain(primary) : title;
            String plainBase = SecondaryNames.plain(base);
            Set<String> details = new LinkedHashSet<>();
            for (SecondaryNames fluid : fluids) {
                String name = fluid.byLanguage().get(language);
                if (name != null && !mentions(plainBase, SecondaryNames.plain(name), false)) {
                    details.add(name);
                }
            }
            if (!details.isEmpty()) {
                detailedTitles.put(language, base + " (" + String.join(", ", details) + ")");
                detailedBases.add(plainBase);
            }
        }
        Set<String> combined = new LinkedHashSet<>();
        for (String language : languages) {
            String detailed = detailedTitles.get(language);
            String title = titles.byLanguage().get(language);
            if (detailed != null) {
                combined.add(detailed);
            } else if (title != null && !detailedBases.contains(SecondaryNames.plain(title))) {
                combined.add(title);
            }
        }
        return new ArrayList<>(combined);
    }

    private static Iterable<FluidStack> contents(ItemStack stack) {
        Map<Fluid, FluidStack> fluids = new LinkedHashMap<>();
        if (stack.hasCapability(CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY, null)) {
            // Some handlers write to their stack even during inspection or simulated drains.
            ItemStack copy = stack.func_77946_l();
            copy.func_190920_e(1);
            IFluidHandlerItem handler = copy.getCapability(CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY, null);
            if (handler != null) {
                IFluidTankProperties[] tanks = handler.getTankProperties();
                if (tanks != null) {
                    for (IFluidTankProperties tank : tanks) {
                        if (tank != null) {
                            collect(fluids, tank.getContents());
                        }
                    }
                }
                if (fluids.isEmpty()) {
                    collect(fluids, handler.drain(Integer.MAX_VALUE, false));
                }
            }
        }
        if (fluids.isEmpty()) {
            NBTTagCompound tag = stack.func_77978_p();
            if (tag != null && tag.func_150297_b("Fluid", Constants.NBT.TAG_COMPOUND)) {
                collect(fluids, FluidStack.loadFluidStackFromNBT(tag.func_74775_l("Fluid").func_74737_b()));
            }
        }
        return fluids.values();
    }

    private static void collect(Map<Fluid, FluidStack> fluids, FluidStack stack) {
        if (stack != null && stack.amount > 0 && stack.getFluid() != null) {
            fluids.putIfAbsent(stack.getFluid(), stack);
        }
    }

    static boolean mentions(String text, String name, boolean body) {
        boolean ascii = name.chars().allMatch(c -> c < 128);
        boolean singleHan = body && name.codePointCount(0, name.length()) == 1 && Character.isIdeographic(name.codePointAt(0));
        if (!ascii && !singleHan) {
            return text.contains(name);
        }
        for (int i = 0; i <= text.length() - name.length(); i++) {
            if (!text.regionMatches(ascii, i, name, 0, name.length())) {
                continue;
            }
            int end = i + name.length();
            int left = i == 0 ? -1 : text.codePointBefore(i);
            int right = end == text.length() ? -1 : text.codePointAt(end);
            if (singleHan ? !Character.isIdeographic(left) && !Character.isIdeographic(right)
                    : !wordCharacter(left) && !wordCharacter(right)) {
                return true;
            }
        }
        return false;
    }

    private static boolean wordCharacter(int codePoint) {
        return Character.isLetterOrDigit(codePoint) || codePoint == '_';
    }
}
