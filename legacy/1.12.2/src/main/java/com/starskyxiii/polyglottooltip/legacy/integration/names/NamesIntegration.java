package com.starskyxiii.polyglottooltip.legacy.integration.names;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IllegalFormatException;
import java.util.Locale;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import com.starskyxiii.polyglottooltip.legacy.integration.Integration;
import com.starskyxiii.polyglottooltip.legacy.integration.IntegrationGuard;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ConsistencyCheck;
import com.starskyxiii.polyglottooltip.legacy.minecraft.ResolvedName;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SecondaryDictionary;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolver;
import com.starskyxiii.polyglottooltip.legacy.minecraft.SpecialItemNameResolvers;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class NamesIntegration implements Integration {
    public static final String FORESTRY_ID = "names-forestry";
    public static final String FORESTRY_MODID = "forestry";
    public static final String IC2_ID = "names-ic2";
    public static final String IC2_MODID = "ic2";
    public static final String MICROBLOCK_ID = "names-microblock";
    public static final String MICROBLOCK_MODID = "microblockcbe";
    public static final String EXTRACELLS_ID = "names-extracells";
    public static final String EXTRACELLS_MODID = "extracells";
    public static final String POTION_ID = "names-potion";
    public static final String BANNER_ID = "names-banner";
    public static final String UB_ID = "names-undergroundbiomes";
    public static final String UB_MODID = "undergroundbiomes";
    public static final String ALCHEMISTRY_ID = "names-alchemistry";
    public static final String ALCHEMISTRY_MODID = "alchemistry";
    public static final String ABYSSALCRAFT_ID = "names-abyssalcraft";
    public static final String ABYSSALCRAFT_MODID = "abyssalcraft";
    public static final String AA_ID = "names-actuallyadditions";
    public static final String AA_MODID = "actuallyadditions";
    public static final String EXTRAUTILS2_ID = "names-extrautils2";
    public static final String EXTRAUTILS2_MODID = "extrautils2";
    public static final String ENDERIO_ID = "names-enderio";
    public static final String ENDERIO_MODID = "enderio";
    public static final String OPENBLOCKS_ID = "names-openblocks";
    public static final String OPENBLOCKS_MODID = "openblocks";
    public static final String TWILIGHTFOREST_ID = "names-twilightforest";
    public static final String TWILIGHTFOREST_MODID = "twilightforest";
    public static final String BLOODMAGIC_ID = "names-bloodmagic";
    public static final String BLOODMAGIC_MODID = "bloodmagic";
    public static final String IE_ID = "names-immersiveengineering";
    public static final String IE_MODID = "immersiveengineering";
    public static final String TCONSTRUCT_ID = "names-tconstruct";
    public static final String TCONSTRUCT_MODID = "tconstruct";
    public static final String AE2_ID = "names-ae2";
    public static final String AE2_MODID = "appliedenergistics2";
    public static final String THERMAL_ID = "names-thermaldynamics";
    public static final String THERMAL_MODID = "thermaldynamics";
    public static final String CHISELSANDBITS_ID = "names-chiselsandbits";
    public static final String CHISELSANDBITS_MODID = "chiselsandbits";
    public static final String GUIDEAPI_ID = "names-guideapi";
    public static final String GUIDEAPI_MODID = "guideapi";
    public static final String RELIQUARY_ID = "names-reliquary";
    public static final String RELIQUARY_MODID = "xreliquary";

    public static final String LIBVULPES_ID = "names-libvulpes";
    public static final String LIBVULPES_MODID = "libvulpes";
    public static final String DME_ID = "names-deepmobevolution";
    public static final String DME_MODID = "deepmoblearning";

    private final String id;
    private final String modid;
    private final List<SpecialItemNameResolver> resolvers;

    private NamesIntegration(String id, String modid, SpecialItemNameResolver... resolvers) {
        this.id = id;
        this.modid = modid;
        this.resolvers = Collections.unmodifiableList(Arrays.asList(resolvers));
    }

    public static NamesIntegration forestry(IntegrationGuard guard) {
        return new NamesIntegration(FORESTRY_ID, FORESTRY_MODID, new ForestryContainerNameResolver(guard),
                new ForestryWoodNameResolver(guard), new ForestryGeneticNameResolver(guard));
    }

    public static NamesIntegration ic2(IntegrationGuard guard) {
        return new NamesIntegration(IC2_ID, IC2_MODID, new Ic2NameResolver(guard));
    }

    public static NamesIntegration microblock(IntegrationGuard guard) {
        try {
            return new NamesIntegration(MICROBLOCK_ID, MICROBLOCK_MODID, new MicroblockNameResolver(guard));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("ForgeMultipart microblock API not found", error);
        }
    }

    public static NamesIntegration extracells(IntegrationGuard guard) {
        return new NamesIntegration(EXTRACELLS_ID, EXTRACELLS_MODID, new ExtraCellsNameResolver(guard));
    }

    public static NamesIntegration tconstruct(IntegrationGuard guard) {
        try {
            return new NamesIntegration(TCONSTRUCT_ID, TCONSTRUCT_MODID, new TinkersNameResolver(guard));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Tinkers' Construct material API not found", error);
        }
    }

    public static NamesIntegration ae2(IntegrationGuard guard) {
        try {
            ClassLoader loader = NamesIntegration.class.getClassLoader();
            return new NamesIntegration(AE2_ID, AE2_MODID, new Ae2FacadeNameResolver(guard),
                    new Ae2VariantNameResolver(guard, Class.forName("appeng.items.parts.ItemPart", false, loader),
                            Class.forName("appeng.items.misc.ItemPaintBall", false, loader)));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("AE2 item variant API not found", error);
        }
    }

    public static NamesIntegration thermalDynamics(IntegrationGuard guard) {
        try {
            return new NamesIntegration(THERMAL_ID, THERMAL_MODID, new ThermalDynamicsNameResolver(guard));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Thermal Dynamics duct API not found", error);
        }
    }

    public static NamesIntegration chiselsandbits(IntegrationGuard guard) {
        try {
            return new NamesIntegration(CHISELSANDBITS_ID, CHISELSANDBITS_MODID, new ChiselsAndBitsNameResolver(guard));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Chisels & Bits bit API not found", error);
        }
    }

    public static NamesIntegration guideapi(IntegrationGuard guard) {
        return new NamesIntegration(GUIDEAPI_ID, GUIDEAPI_MODID, new GuideApiNameResolver(guard));
    }

    public static NamesIntegration reliquary(IntegrationGuard guard) {
        return new NamesIntegration(RELIQUARY_ID, RELIQUARY_MODID, new ReliquaryNameResolver(guard));
    }

    public static NamesIntegration libVulpes(IntegrationGuard guard) {
        return new NamesIntegration(LIBVULPES_ID, LIBVULPES_MODID, new LibVulpesNameResolver(guard));
    }

    public static NamesIntegration deepMobEvolution(IntegrationGuard guard) {
        return new NamesIntegration(DME_ID, DME_MODID, new DeepMobEvolutionNameResolver(guard));
    }

    public static NamesIntegration potion(IntegrationGuard guard) {
        return new NamesIntegration(POTION_ID, null, new PotionNameResolver(guard));
    }

    public static NamesIntegration banner(IntegrationGuard guard) {
        return new NamesIntegration(BANNER_ID, null, new BannerNameResolver(guard));
    }

    public static NamesIntegration undergroundBiomes(IntegrationGuard guard) {
        return reflective(UB_ID, UB_MODID, guard, UndergroundBiomesNameResolver::new);
    }

    public static NamesIntegration actuallyAdditions(IntegrationGuard guard) {
        return reflective(AA_ID, AA_MODID, guard, ActuallyAdditionsNameResolver::new);
    }

    public static NamesIntegration extraUtils2(IntegrationGuard guard) {
        return reflective(EXTRAUTILS2_ID, EXTRAUTILS2_MODID, guard, ExtraUtils2NameResolver::new);
    }

    public static NamesIntegration enderIo(IntegrationGuard guard) {
        return reflective(ENDERIO_ID, ENDERIO_MODID, guard, EnderIoUpgradeNameResolver::new);
    }

    public static NamesIntegration alchemistry(IntegrationGuard guard) {
        return reflective(ALCHEMISTRY_ID, ALCHEMISTRY_MODID, guard, AlchemistryNameResolver::new);
    }

    public static NamesIntegration abyssalCraft(IntegrationGuard guard) {
        return reflective(ABYSSALCRAFT_ID, ABYSSALCRAFT_MODID, guard, AbyssalCraftNameResolver::new);
    }

    public static NamesIntegration openBlocks(IntegrationGuard guard) {
        return reflective(OPENBLOCKS_ID, OPENBLOCKS_MODID, guard, OpenBlocksNameResolver::new);
    }

    public static NamesIntegration twilightForest(IntegrationGuard guard) {
        return reflective(TWILIGHTFOREST_ID, TWILIGHTFOREST_MODID, guard, TwilightForestNameResolver::new);
    }

    public static NamesIntegration bloodMagic(IntegrationGuard guard) {
        return reflective(BLOODMAGIC_ID, BLOODMAGIC_MODID, guard, BloodMagicNameResolver::new);
    }

    public static NamesIntegration immersiveEngineering(IntegrationGuard guard) {
        return reflective(IE_ID, IE_MODID, guard, ImmersiveEngineeringNameResolver::new);
    }

    private interface Factory {
        CheckedResolver create(IntegrationGuard guard) throws ReflectiveOperationException;
    }

    private static NamesIntegration reflective(String id, String modid, IntegrationGuard guard, Factory factory) {
        try {
            return new NamesIntegration(id, modid, factory.create(guard));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot bind " + modid + " item API", error);
        }
    }

    static abstract class CheckedResolver implements SpecialItemNameResolver {
        private final IntegrationGuard guard;
        private final Predicate<Item> matches;

        CheckedResolver(IntegrationGuard guard, Predicate<Item> matches) {
            this.guard = guard;
            this.matches = matches;
        }

        @Override
        public boolean accepts(ItemStack stack) {
            return guard.active() && matches.test(stack.func_77973_b()) && !stack.func_82837_s();
        }

        @Override
        public final String resolve(ItemStack stack, ConsistencyCheck.Result result, String language,
                                    SecondaryDictionary dict) {
            ResolvedName resolved = resolveName(stack, result, language, dict);
            return resolved == null ? null : resolved.name();
        }

        @Override
        public final ResolvedName resolveName(ItemStack stack, ConsistencyCheck.Result result, String language,
                                              SecondaryDictionary dict) {
            if (!accepts(stack)) {
                return null;
            }
            try {
                return name(stack, result.primary(), NameParts.PRIMARY, dict);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                IllegalStateException failure = new IllegalStateException("Cannot resolve " + guard.id(), error);
                // Count the failure and let the dispatcher log its first occurrence.
                guard.run(() -> { throw failure; });
                throw failure;
            }
        }

        abstract ResolvedName name(ItemStack stack, String shown, Function<String, String> primary,
                                   SecondaryDictionary dict) throws ReflectiveOperationException;

        static Class<?> modClass(String name) throws ClassNotFoundException {
            return Class.forName(name, false, NamesIntegration.class.getClassLoader());
        }

        static String render(String format, Object argument) {
            if (format == null || argument == null) {
                return null;
            }
            try {
                return String.format(Locale.ROOT, format, argument);
            } catch (IllegalFormatException error) {
                return null;
            }
        }

        static ResolvedName formatted(String shown, String template, Object child, Object translated,
                                      Function<String, String> primary, SecondaryDictionary dict) {
            String name = NameParts.checked(shown, render(primary.apply(template), child),
                    () -> render(dict.get(template), translated));
            if (name == null) {
                return null;
            }
            return dict.hasOwnKey(template) ? ResolvedName.of(name) : ResolvedName.of(name, Collections.singletonList(name));
        }

        static ResolvedName formattedKey(String shown, String template, String key, String fallback,
                                         Function<String, String> primary, SecondaryDictionary dict) {
            String child = primary.apply(key);
            if (child == null || key.equals(child)) {
                child = fallback;
            }
            String translated = dict.get(key);
            if (translated == null || key.equals(translated)) {
                translated = fallback == null ? child : fallback;
            }
            ResolvedName name = formatted(shown, template, child, translated, primary, dict);
            if (name == null || dict.hasOwnKey(key) || (fallback != null && dict.get(key) == null)) {
                return name;
            }
            List<String> missing = new ArrayList<>(name.untranslated());
            missing.add(translated);
            return ResolvedName.of(name.name(), missing);
        }

        static ResolvedName translation(String key, SecondaryDictionary dict) {
            String value = dict.get(key);
            if (value == null) {
                return null;
            }
            value = NameParts.normalize(value);
            return dict.hasOwnKey(key) ? ResolvedName.of(value) : ResolvedName.of(value, Collections.singletonList(value));
        }

        static ResolvedName checkedKey(String shown, String expected, String key, SecondaryDictionary dict) {
            return NameParts.checked(shown, expected, () -> dict.get(key)) == null ? null : translation(key, dict);
        }
    }

    List<SpecialItemNameResolver> resolvers() {
        return resolvers;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String modid() {
        return modid;
    }

    @Override
    public void start() {
        for (SpecialItemNameResolver resolver : resolvers) {
            SpecialItemNameResolvers.register(resolver);
        }
    }

    @Override
    public void invalidate() {
        if (IC2_ID.equals(id)) {
            Ic2NameResolver.invalidate();
        }
    }
}
