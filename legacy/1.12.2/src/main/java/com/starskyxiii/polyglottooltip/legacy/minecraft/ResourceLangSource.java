package com.starskyxiii.polyglottooltip.legacy.minecraft;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import com.starskyxiii.polyglottooltip.core.LanguageCodePolicy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

final class ResourceLangSource implements SecondaryDictionary.LangSource {
    private final IResourceManager manager;

    ResourceLangSource(IResourceManager manager) {
        this.manager = manager;
    }

    @Override
    public void read(String languageCode, BiConsumer<String, String> sink) {
        visitResources(languageCode, (location, resources) -> {
            for (int index = 0; index < resources.size(); index++) {
                readFile(location, index, resources.get(index), sink);
            }
        });
    }

    // The reloadable manager mutates its domain map in place. Resolve pack entries on
    // the client thread, then give the worker exclusive ownership of those open streams.
    Supplier<SecondaryDictionary.LangSource> prepare(List<String> languages) {
        Set<String> codes = new LinkedHashSet<>();
        for (String code : languages) {
            codes.addAll(LanguageCodePolicy.fallbackChain(code));
        }
        Map<String, Map<String, String>> entries = new LinkedHashMap<>();
        List<Runnable> reads = new ArrayList<>();
        for (String code : codes) {
            Map<String, String> translations = new LinkedHashMap<>();
            entries.put(code, translations);
            visitResources(code, (location, resources) -> reads.add(() -> {
                for (int index = 0; index < resources.size(); index++) {
                    readFile(location, index, resources.get(index), translations::put);
                }
            }));
        }
        return () -> {
            reads.forEach(Runnable::run);
            return (code, sink) -> entries.get(code).forEach(sink);
        };
    }

    private void visitResources(String languageCode, BiConsumer<ResourceLocation, List<IResource>> visit) {
        List<String> domains;
        try {
            domains = new ArrayList<>(manager.func_135055_a());
        } catch (RuntimeException error) {
            FailureLog.warn("domains|" + error.getClass().getName(),
                    "Could not list resource domains for language " + languageCode, error);
            return;
        }
        for (String domain : domains) {
            ResourceLocation location = new ResourceLocation(domain, "lang/" + languageCode + ".lang");
            List<IResource> resources;
            try {
                resources = manager.func_135056_b(location);
            } catch (FileNotFoundException missing) {
                continue;
            } catch (IOException | RuntimeException error) {
                FailureLog.warn(location + "|" + error.getClass().getName(),
                        "Could not list language files " + location, error);
                continue;
            }
            visit.accept(location, resources);
        }
    }

    private static void readFile(ResourceLocation location, int index, IResource resource,
                                 BiConsumer<String, String> sink) {
        Map<String, String> entries = new LinkedHashMap<>();
        try (IResource open = resource;
             Reader reader = new InputStreamReader(open.func_110527_b(), StandardCharsets.UTF_8)) {
            SecondaryDictionary.parse(reader, entries::put);
        } catch (IOException | RuntimeException error) {
            FailureLog.warn(location + "#" + index + "|" + error.getClass().getName(),
                    "Skipped unreadable language file " + location + " (pack entry " + index + ")", error);
            return;
        }
        entries.forEach(sink);
    }
}
