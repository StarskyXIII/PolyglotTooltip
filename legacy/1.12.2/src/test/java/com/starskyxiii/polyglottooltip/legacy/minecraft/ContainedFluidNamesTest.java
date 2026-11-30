package com.starskyxiii.polyglottooltip.legacy.minecraft;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.starskyxiii.polyglottooltip.legacy.Settings;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;

public class ContainedFluidNamesTest {
    private static Fluid oxygen;
    private static Fluid water;
    private static Fluid englishOxygen;

    @BeforeClass
    public static void translations() {
        Bootstrap.func_151354_b();
        oxygen = fluid("oxygen", "气态氧");
        water = fluid("water", "水");
        englishOxygen = fluid("english_oxygen", "Oxygen Gas");
        SecondaryLanguages.reloadAsync(Arrays.asList("en_us", "ja_jp", "zh_cn"), () -> (code, sink) -> {
            if (code.equals("en_us")) {
                sink.accept("气态氧", "Oxygen Gas");
                sink.accept("水", "Water");
            } else if (code.equals("ja_jp")) {
                sink.accept("气态氧", "酸素ガス");
            } else if (code.equals("zh_cn")) {
                sink.accept("Oxygen Gas", "气态氧");
            }
        }, Runnable::run, Runnable::run, () -> {});
    }

    private static Fluid fluid(String id, String primary) {
        ResourceLocation texture = new ResourceLocation("blocks/water_still");
        Fluid fluid = new Fluid("polyglot_test_" + id, texture, texture) {
            @Override
            public String getUnlocalizedName(FluidStack stack) {
                return primary;
            }

            @Override
            public String getLocalizedName(FluidStack stack) {
                return primary;
            }
        };
        FluidRegistry.registerFluid(fluid);
        return fluid;
    }

    private static ItemStack drum(Fluid fluid) {
        ItemStack stack = new ItemStack(Items.field_151045_i);
        NBTTagCompound tag = new NBTTagCompound();
        tag.func_74782_a("Fluid", new FluidStack(fluid, 1000).writeToNBT(new NBTTagCompound()));
        stack.func_77982_d(tag);
        return stack;
    }

    private static void check(ItemStack stack, String primary, String title, String body, String expected) {
        List<String> lines = new ArrayList<>(Arrays.asList(primary, body));
        TooltipLines listener = new TooltipLines(item -> SecondaryNames.of(primary, Collections.singletonList("en_us"),
                Collections.singletonMap("en_us", title), false, "zh_cn"));
        listener.onTooltip(new ItemTooltipEvent(stack, null, lines, ITooltipFlag.TooltipFlags.NORMAL));
        assertEquals(Arrays.asList(primary, "§7" + expected, body), lines);
    }

    @Test
    public void formatsVisibleTankDetailsAndPreservesTheOriginalLines() {
        ItemStack stack = drum(oxygen);
        check(stack, "量子缸 V", "Quantum Tank V", "内含流体:1,000 L 气态氧", "Quantum Tank V (Oxygen Gas)");
        check(stack, "钢桶", "Steel Drum", "含有1000 mB气态氧", "Steel Drum (Oxygen Gas)");
        check(stack, "气态氧单元", "气态氧 Cell", "1,000/1,000L 气态氧", "气态氧 Cell (Oxygen Gas)");
        check(drum(water), "水单元", "Water Cell", "1,000/1,000L 水", "Water Cell");
        check(stack, "便携储罐", "Portable Tank", "Press Shift for details", "Portable Tank");
        check(stack, "便携储罐", "Portable Tank", "流体: §f气态氧§7", "Portable Tank (Oxygen Gas)");
        check(stack, "储罐", "Fluid Tank", "1,000 mB 气态氧", "Fluid Tank (Oxygen Gas)");
        check(stack, "储罐", "Fluid Tank", "§b气态氧: §71000mB", "Fluid Tank (Oxygen Gas)");
        check(stack, "油桶", "Jerrycan", "气态氧: 1,000 mB", "Jerrycan (Oxygen Gas)");
        check(stack, "圆桶", "Drum", "Drum: 气态氧 (1,000 / 16,000)", "Drum (Oxygen Gas)");
        check(stack, "Tank", "Tank", "流体: 气态氧", "Tank (Oxygen Gas)");
    }

    @Test
    public void pairsOnlyOwnTranslationsAndPreservesStandaloneFluidFallback() {
        List<String> languages = Arrays.asList("en_us", "ja_jp");
        Settings settings = new Settings(languages, false, true, "", "");
        SecondaryNames titles = SecondaryNames.of("储罐", languages,
                Collections.singletonMap("ja_jp", "タンク"), false, "zh_cn");
        assertEquals(Arrays.asList("储罐 (Oxygen Gas)", "タンク (酸素ガス)"), ContainedFluidNames.titles(
                drum(oxygen), Arrays.asList("储罐", "流体: 气态氧"), titles, settings));
        assertEquals(Arrays.asList("储罐 (Water)", "タンク"), ContainedFluidNames.titles(
                drum(water), Arrays.asList("储罐", "流体: 水"), titles, settings));
        assertEquals("Water", FluidSecondaryNames.of(new FluidStack(water, 500)).get("ja_jp"));
    }

    @Test
    public void omitsSharedBareTitleAfterTheTranslatedFluid() {
        assertSharedTitle(Arrays.asList("en_us", "ja_jp"));
    }

    @Test
    public void omitsSharedBareTitleBeforeTheTranslatedFluid() {
        assertSharedTitle(Arrays.asList("ja_jp", "en_us"));
    }

    private static void assertSharedTitle(List<String> languages) {
        Map<String, String> translations = new HashMap<>();
        translations.put("en_us", "Portable Tank");
        translations.put("ja_jp", "Portable Tank");
        SecondaryNames titles = SecondaryNames.of("便携储罐", languages, translations, false, "zh_cn");
        assertEquals(Collections.singletonList("Portable Tank (Water)"), ContainedFluidNames.titles(
                drum(water), Arrays.asList("便携储罐", "流体: 水"), titles,
                new Settings(languages, false, true, "", "")));
    }

    @Test
    public void recognizesTheEnglishQuantumTankBody() {
        List<String> languages = Collections.singletonList("zh_cn");
        SecondaryNames titles = SecondaryNames.of("Quantum Tank V", languages,
                Collections.singletonMap("zh_cn", "量子缸 V"), false, "en_us");
        assertEquals(Collections.singletonList("量子缸 V (气态氧)"), ContainedFluidNames.titles(drum(englishOxygen),
                Arrays.asList("Quantum Tank V", "§dFluid Stored: §fOxygen Gas, 1,000 L"), titles,
                new Settings(languages, false, true, "", "")));
    }

    @Test
    public void ignoresTitleOnlyBucketsEmptyTanksAndFlorbStrings() {
        check(drum(water), "水桶", "Water Bucket", "Minecraft", "Water Bucket");
        check(drum(oxygen), "气态氧桶", "Universal Bucket", "Forge", "Universal Bucket");
        check(drum(water), "储罐", "Tank", "防水外壳", "Tank");
        check(new ItemStack(Items.field_151045_i), "储罐", "Tank", "流体: 水", "Tank");
        ItemStack florb = drum(water);
        florb.func_77978_p().func_74778_a("Fluid", water.getName());
        check(florb, "流体球", "Florb", "流体: 水", "Florb");
    }

    @Test
    public void shortNamesRequireBoundariesInTheBody() {
        assertFalse(ContainedFluidNames.mentions("Boiled", "Oil", true));
        assertFalse(ContainedFluidNames.mentions("Repair", "Air", true));
        assertFalse(ContainedFluidNames.mentions("防水外壳", "水", true));
        assertTrue(ContainedFluidNames.mentions("含有1000 mB水", "水", true));
        assertTrue(ContainedFluidNames.mentions("Stored: OIL", "Oil", true));
        assertTrue(ContainedFluidNames.mentions("水タンク", "水", false));
    }

    @Test
    public void readsPropertiesOrSimulatesDrainOnASingleCopy() {
        for (boolean drainOnly : Arrays.asList(false, true)) {
            Item item = new Item() {
                @Override
                public ICapabilityProvider initCapabilities(ItemStack stack, NBTTagCompound nbt) {
                    return new FluidHandlerItemStack(stack, 1000) {
                        @Override
                        @SuppressWarnings("unchecked")
                        public <T> T getCapability(Capability<T> capability, EnumFacing side) {
                            assertEquals(1, stack.func_190916_E());
                            stack.func_77978_p().func_74757_a("read", true);
                            return (T) this;
                        }

                        @Override
                        public IFluidTankProperties[] getTankProperties() {
                            if (drainOnly) {
                                return new IFluidTankProperties[0];
                            }
                            return new IFluidTankProperties[]{
                                    new FluidTankProperties(new FluidStack(water, 0), 1000),
                                    new FluidTankProperties(new FluidStack(oxygen, 500), 1000),
                                    new FluidTankProperties(new FluidStack(water, 500), 1000),
                                    new FluidTankProperties(new FluidStack(oxygen, 100), 1000)};
                        }

                        @Override
                        public FluidStack drain(int maxDrain, boolean doDrain) {
                            assertTrue(drainOnly);
                            assertEquals(Integer.MAX_VALUE, maxDrain);
                            assertFalse(doDrain);
                            return new FluidStack(water, 500);
                        }
                    };
                }
            };
            ItemStack stack = new ItemStack(item, 6);
            stack.func_77982_d(new NBTTagCompound());
            NBTTagCompound before = stack.func_77978_p().func_74737_b();
            check(stack, "储罐", "Tank", "气态氧 / 水", drainOnly ? "Tank (Water)" : "Tank (Oxygen Gas, Water)");
            assertEquals(before, stack.func_77978_p());
            assertEquals(6, stack.func_190916_E());
        }
    }
}
