package com.starskyxiii.polyglottooltip.legacy.minecraft;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Supplier;

import com.starskyxiii.polyglottooltip.core.ReloadRequests;
import com.starskyxiii.polyglottooltip.legacy.Config;
import com.starskyxiii.polyglottooltip.legacy.integration.Integrations;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.resources.Language;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@SuppressWarnings("deprecation")
public final class SecondaryLanguages implements IResourceManagerReloadListener {
    private static final SecondaryLanguages LISTENER = new SecondaryLanguages();
    private static final ReloadRequests REQUESTS = new ReloadRequests();
    private static volatile int searchGeneration;
    private static String observedLanguage;
    private static final List<Runnable> INVALIDATION = new CopyOnWriteArrayList<>();
    private static volatile Snapshot current = new Snapshot(Collections.emptyMap(), 0);

    static final class Snapshot {
        final Map<String, SecondaryDictionary> dictionaries;
        final int generation;

        Snapshot(Map<String, SecondaryDictionary> dictionaries, int generation) {
            this.dictionaries = dictionaries;
            this.generation = generation;
        }
    }

    private SecondaryLanguages() {}

    public static void register() {
        observedLanguage = currentLanguage();
        MinecraftForge.EVENT_BUS.register(LISTENER);
        IResourceManager manager = Minecraft.func_71410_x().func_110442_L();
        if (manager instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) manager).func_110542_a(LISTENER);
        } else {
            rebuild();
        }
    }

    @Override
    public void func_110549_a(IResourceManager manager) {
        observedLanguage = currentLanguage();
        rebuild(manager);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            observeLanguage(currentLanguage());
        }
    }

    static void observeLanguage(String language) {
        if (!language.equals(observedLanguage)) {
            observedLanguage = language;
            // The configured dictionaries still apply when only the primary language changed.
            current = new Snapshot(current.dictionaries, current.generation + 1);
            invalidateSearch();
        }
    }

    public static void rebuild() {
        rebuild(Minecraft.func_71410_x().func_110442_L());
    }

    private static void rebuild(IResourceManager manager) {
        rebuild(new ResourceLangSource(manager));
    }

    public static void reloadAsync(Runnable onApplied) {
        Minecraft client = Minecraft.func_71410_x();
        List<String> languages = Config.settings().displayLanguages();
        Supplier<SecondaryDictionary.LangSource> files = new ResourceLangSource(client.func_110442_L()).prepare(languages);
        reloadAsync(languages, files, ForkJoinPool.commonPool(), client::func_152344_a, onApplied);
    }

    static void reloadAsync(List<String> languages, Supplier<SecondaryDictionary.LangSource> files,
                            Executor worker, Executor client, Runnable onApplied) {
        long request = REQUESTS.begin();
        CompletableFuture.supplyAsync(() -> load(languages, files.get()), worker)
                .thenAcceptAsync(loaded -> REQUESTS.apply(request, () -> {
                    publish(loaded);
                    onApplied.run();
                }), client)
                .exceptionally(error -> {
                    REQUESTS.apply(request, () -> FailureLog.warn("load", "Could not reload secondary dictionaries", error));
                    return null;
                });
    }

    static void rebuild(SecondaryDictionary.LangSource source) {
        long request = REQUESTS.begin();
        try {
            Map<String, SecondaryDictionary> loaded = load(Config.settings().displayLanguages(), source);
            REQUESTS.apply(request, () -> publish(loaded));
        } catch (RuntimeException error) {
            FailureLog.warn("load", "Could not build secondary dictionaries", error);
        }
    }

    private static Map<String, SecondaryDictionary> load(List<String> languages, SecondaryDictionary.LangSource source) {
        Map<String, SecondaryDictionary> loaded = new LinkedHashMap<>();
        for (String code : languages) {
            loaded.put(code, SecondaryDictionary.load(code, source));
        }
        return Collections.unmodifiableMap(loaded);
    }

    private static void publish(Map<String, SecondaryDictionary> loaded) {
        current = new Snapshot(loaded, current.generation + 1);
        ++searchGeneration;
        for (Runnable callback : INVALIDATION) {
            try {
                callback.run();
            } catch (RuntimeException error) {
                FailureLog.warn("invalidate|" + FailureLog.failureKey(callback, error),
                        "Invalidation callback " + callback.getClass().getName() + " failed", error);
            }
        }
    }

    public static void addInvalidationListener(Runnable callback) {
        if (callback != null) {
            INVALIDATION.add(callback);
        }
    }

    public static void removeInvalidationListener(Runnable callback) {
        INVALIDATION.remove(callback);
    }

    static Snapshot snapshot() {
        return current;
    }

    public static Map<String, SecondaryDictionary> dictionaries() {
        return current.dictionaries;
    }

    public static void invalidateSearch() {
        ++searchGeneration;
        Integrations.invalidateSearch();
    }

    public static int searchGeneration() {
        return searchGeneration;
    }

    public static int generation() {
        return current.generation;
    }

    public static String currentLanguage() {
        Minecraft minecraft = Minecraft.func_71410_x();
        if (minecraft == null) {
            return "";
        }
        Language language = minecraft.func_135016_M() == null ? null : minecraft.func_135016_M().func_135041_c();
        String code = language == null ? minecraft.field_71474_y.field_74363_ab : language.func_135034_a();
        return code == null ? "" : code.toLowerCase(Locale.ROOT);
    }
}
