package com.starskyxiii.polyglottooltip.legacy.mixin;

import com.google.gson.*;
import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import static org.junit.Assert.*;

public class MixinInvariantsTest {
    private static final Path RESOURCES = Paths.get("src/main/resources");
    private static final Set<String> INJECTORS = new HashSet<>(Arrays.asList("Inject", "Redirect", "ModifyArg",
            "ModifyArgs", "ModifyConstant", "ModifyReceiver", "ModifyVariable", "ModifyReturnValue",
            "ModifyExpressionValue", "WrapMethod", "WrapOperation", "WrapWithCondition"));
    private static final Set<String> REDIRECTS = new HashSet<>(Arrays.asList(
            "theoneprobe.TopOverlayMixin#polyglot$render(Lmcjty/theoneprobe/apiimpl/ProbeInfo;"
                    + "Lmcjty/theoneprobe/api/IOverlayStyle;DDLmcjty/theoneprobe/api/IElement;"
                    + "Lmcjty/theoneprobe/api/ProbeMode;Lnet/minecraft/util/math/RayTraceResult;DD)V",
            "hwyla.HwylaTooltipMixin#polyglot$tip(Lmcp/mobius/waila/api/event/WailaTooltipEvent;)Ljava/util/List;",
            "jei.JeiTooltipStringsMixin#polyglot$searchTooltip(Lmezz/jei/api/ingredients/IIngredientRenderer;"
                    + "Lnet/minecraft/client/Minecraft;Ljava/lang/Object;Lnet/minecraft/client/util/ITooltipFlag;)Ljava/util/List;",
            "carbonconfig.CarbonConfigArraySaveMixin#polyglot$save(Ljava/util/List;ILjava/lang/Object;"
                    + "Ljava/lang/String;Ljava/lang/Object;)Ljava/lang/Object;"));

    @Test public void lateConfigsMatchResourcesAndRefmaps() throws Exception {
        Set<String> resources = new TreeSet<>();
        // This glob excludes the separate early core config, polyglottooltip.mixins.json.
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(RESOURCES, "polyglottooltip.*.mixins.json")) {
            for (Path path : paths) resources.add(path.getFileName().toString());
        }
        assertFalse(resources.isEmpty());
        assertEquals(resources, new TreeSet<>(new LateMixins().getMixinConfigs()));
        String gradle = new String(Files.readAllBytes(Paths.get("build.gradle")), StandardCharsets.UTF_8);
        Matcher block = Pattern.compile("renamer\\.enableMixinRefmaps\\s*\\{([^}]*)}").matcher(gradle);
        assertTrue(block.find());
        Matcher config = Pattern.compile("(?m)^\\s*config\\s+['\"]([^'\"]+)['\"]").matcher(block.group(1));
        Set<String> renamed = new TreeSet<>();
        while (config.find()) renamed.add(config.group(1));
        assertEquals(resources, renamed);
    }

    @Test public void configuredHandlersRespectAccessAndRedirectPolicy() throws Exception {
        for (String config : new LateMixins().getMixinConfigs()) {
            try (Reader reader = Files.newBufferedReader(RESOURCES.resolve(config))) {
                JsonObject json = new JsonParser().parse(reader).getAsJsonObject();
                for (String side : Arrays.asList("mixins", "client", "server")) {
                    if (!json.has(side)) continue;
                    for (JsonElement entry : json.getAsJsonArray(side)) {
                        String name = json.get("package").getAsString() + "." + entry.getAsString();
                        ClassNode node = new ClassNode();
                        try (InputStream stream = getClass().getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
                            assertNotNull(name, stream);
                            new ClassReader(stream).accept(node, ClassReader.SKIP_CODE);
                        }
                        for (MethodNode method : node.methods) {
                            List<AnnotationNode> annotations = new ArrayList<>();
                            if (method.visibleAnnotations != null) annotations.addAll(method.visibleAnnotations);
                            if (method.invisibleAnnotations != null) annotations.addAll(method.invisibleAnnotations);
                            String id = name.substring(LateMixins.class.getPackage().getName().length() + 1) + "#" + method.name + method.desc;
                            for (AnnotationNode annotation : annotations) {
                                String type = annotation.desc.substring(annotation.desc.lastIndexOf('/') + 1, annotation.desc.length() - 1);
                                if (INJECTORS.contains(type) && (method.access & Opcodes.ACC_STATIC) != 0)
                                    assertTrue(id + " must be private", (method.access & Opcodes.ACC_PRIVATE) != 0);
                                if (type.equals("Redirect")) assertTrue("Unregistered redirect " + id, REDIRECTS.contains(id));
                            }
                        }
                    }
                }
            }
        }
    }
}
