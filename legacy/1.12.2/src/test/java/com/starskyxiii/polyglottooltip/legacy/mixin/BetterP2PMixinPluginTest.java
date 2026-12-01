package com.starskyxiii.polyglottooltip.legacy.mixin;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.tools.ToolProvider;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;

public class BetterP2PMixinPluginTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    @Test public void requiresTheTypeFilterEvenWhenBetterP2PIsLoaded() throws Exception {
        Path root = temp.getRoot().toPath();
        Path source = root.resolve("Loader.java");
        Files.write(source, Arrays.asList("package net.minecraftforge.fml.common;",
                "public class Loader { public static boolean isModLoaded(String id) { return id.equals(\"betterp2p\"); } }"),
                StandardCharsets.UTF_8);
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, "-proc:none",
                "-d", root.toString(), source.toString()));
        URL[] runtime = ((URLClassLoader) getClass().getClassLoader()).getURLs();
        URL[] fixture = new URL[runtime.length + 1];
        fixture[0] = root.toUri().toURL();
        System.arraycopy(runtime, 0, fixture, 1, runtime.length);
        String target = "com.projecturanus.betterp2p.client.gui.Filter$5";
        String pkg = "com.starskyxiii.polyglottooltip.legacy.mixin.betterp2p.";
        try (URLClassLoader loader = new URLClassLoader(fixture, null)) {
            Class<?> plugin = loader.loadClass(pkg + "BetterP2PMixinPlugin");
            Object instance = plugin.getDeclaredConstructor().newInstance();
            java.lang.reflect.Method apply = plugin.getMethod("shouldApplyMixin", String.class, String.class);
            assertEquals(false, apply.invoke(instance, target, pkg + "BetterP2PTypeSearchMixin"));
            Path marker = root.resolve(target.replace('.', '/') + ".class");
            Files.createDirectories(marker.getParent());
            Files.createFile(marker);
            assertEquals(true, apply.invoke(instance, target, pkg + "BetterP2PTypeSearchMixin"));
        }
    }
}
