import com.google.gson.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Reads class files as data. No mod or mixin class is loaded into the VM. */
public class MatrixInspector {
    static final Map<String, String> MOD = Map.of("top","theoneprobe","ae2","appliedenergistics2",
            "hwyla","waila","rs","refinedstorage","gtceu","gregtech","lazyae2","threng",
            "mekanismenergistics","mekeng","notenoughenergistics","neenergistics");
    static final Map<String, String> DOMAINS = Map.of(
            "HUD", "theoneprobe waila jade",
            "Recipe Viewer", "jei emi roughlyenoughitems",
            "Storage/Terminal", "appliedenergistics2 refinedstorage integratedterminals projecte extracells betterp2p threng thaumicenergistics mekeng neenergistics ae2fc ae2wtlib ae2stuff nae2 wct ae2exttable",
            "Keybind Search", "controlling endermodpacktweaks",
            "Fluid Container/GUI", "gregtech thermalexpansion modularui extracells mekanism",
            "Dynamic Name Risk", "libvulpes deepmoblearning deepmob_evolution tconstruct storagedrawers");
    final Set<String> mods = new TreeSet<>();
    final Map<String, ZipFile> classes = new HashMap<>();
    final Map<ZipFile, List<String>> configs = new LinkedHashMap<>();
    final Map<String, List<Hook>> hooks = new HashMap<>();
    final Map<String,String> supers = new HashMap<>();
    final Set<String> controlOwners = new TreeSet<>(), dynamicOwners = new TreeSet<>(), fluidOwners = new TreeSet<>();
    int failures, checked;
    final String slotId;
    final JsonObject gaps;

    MatrixInspector(String slotId, JsonObject gaps) {
        this.slotId = slotId;
        this.gaps = gaps;
    }
    final Set<String> collisions = new HashSet<>();

    void fail(String message) { failures++; System.out.println("FAIL " + message); }
    record Hook(String target, String selector, String kind, String mixin) {
        boolean exclusive() { return kind.equals("Redirect") || kind.equals("Overwrite"); }
    }
    static JsonObject json(ZipFile jar, String name) throws IOException {
        try (InputStream stream = jar.getInputStream(jar.getEntry(name))) {
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    static String filename(ZipFile jar) { return Path.of(jar.getName()).getFileName().toString(); }
    static ClassNode node(ZipFile jar, String name, int flags) throws IOException {
        try (InputStream in = jar.getInputStream(jar.getEntry(name + ".class"))) {
            ClassNode c = new ClassNode();
            new ClassReader(in).accept(c, flags | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return c;
        }
    }

    // Persist class hierarchy and mod annotations by archive metadata so repeated scans read only target bytecode.
    static List<String> readIndex(ZipFile jar) throws IOException {
        Path file = Path.of(jar.getName());
        String identity = file.toRealPath() + ":" + Files.size(file) + ":" + Files.getLastModifiedTime(file);
        Path cache = Path.of(System.getProperty("java.io.tmpdir"), "pt-matrix-class-index-v3");
        Files.createDirectories(cache);
        Path index = cache.resolve(UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8)) + ".txt");
        List<String> rows = new ArrayList<>();
        if (Files.exists(index)) rows = Files.readAllLines(index);
        else {
            Set<String> metadata = new HashSet<>();
            for (ZipEntry e : Collections.list(jar.entries())) {
                String n = e.getName();
                if (n.toLowerCase(Locale.ROOT).contains("mixin") && n.endsWith(".json") && !n.contains("refmap")) rows.add("!"+n);
                if (!n.endsWith(".class") || n.startsWith("META-INF/")) continue;
                try (InputStream in = jar.getInputStream(e)) {
                    ClassReader r = new ClassReader(in);
                    rows.add(r.getClassName()+" "+Objects.toString(r.getSuperName(),""));
                    if (Arrays.asList(r.getInterfaces()).contains("net/minecraftforge/fluids/capability/IFluidHandlerItem")
                            || Arrays.asList(r.getInterfaces()).contains("net/minecraftforge/fluids/IFluidContainerItem"))
                        metadata.add("#fluid");
                    r.accept(new ClassVisitor(Opcodes.ASM9) {
                        public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                            if (!desc.equals("Lnet/minecraftforge/fml/common/Mod;")) return null;
                            return new AnnotationVisitor(Opcodes.ASM9) {
                                public void visit(String key,Object value) { if (key.equals("modid")) metadata.add("@"+value); }
                            };
                        }
                        public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions) {
                            if (name.equals("func_77653_i") || name.equals("getItemStackDisplayName")) metadata.add("#dynamic");
                            return null;
                        }
                    }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                }
            }
            rows.addAll(metadata);
            Path tmp = Files.createTempFile(cache, "index-", ".tmp");
            Files.write(tmp, rows);
            Files.move(tmp,index,StandardCopyOption.REPLACE_EXISTING);
        }
        return rows;
    }

    void index(ZipFile jar, List<String> rows) throws IOException {
        List<String> configsHere = configs.get(jar);
        for (String row : rows) {
            if (row.startsWith("!")) configsHere.add(row.substring(1));
            else if (row.startsWith("@")) mods.add(row.substring(1));
            else if (row.equals("#fluid")) fluidOwners.add(filename(jar));
            else if (row.equals("#dynamic")) dynamicOwners.add(filename(jar));
            else {
                int sep = row.indexOf(' ');
                String name = row.substring(0,sep);
                classes.putIfAbsent(name,jar);
                supers.putIfAbsent(name,row.substring(sep+1));
            }
        }
        for (String n : List.of("mcmod.info","fabric.mod.json","META-INF/mods.toml","META-INF/neoforge.mods.toml")) {
            if (jar.getEntry(n)==null) continue;
            try (InputStream in = jar.getInputStream(jar.getEntry(n))) {
                String text = new String(in.readAllBytes(),StandardCharsets.UTF_8);
                if (n.endsWith(".toml")) {
                    for (String block : text.split("(?m)^\\s*\\[\\[mods]]\\s*$")) {
                        Matcher m = Pattern.compile("(?m)^\\s*modId\\s*=\\s*[\"']([^\"']+)").matcher(block.split("(?m)^\\s*\\[",2)[0]);
                        if (m.find()) mods.add(m.group(1));
                    }
                } else if (n.startsWith("fabric")) mods.add(JsonParser.parseString(text).getAsJsonObject().get("id").getAsString());
                else {
                    Matcher m = Pattern.compile("\"modid\"\\s*:\\s*\"([\\w-]+)\"").matcher(text);
                    while (m.find()) mods.add(m.group(1));
                }
            }
        }
    }
    static List<Object> values(AnnotationNode a,String key) {
        if (a.values != null) for (int i=0;i<a.values.size();i+=2) if (a.values.get(i).equals(key)) {
            Object v = a.values.get(i+1);
            return v instanceof List<?> l ? new ArrayList<>(l) : List.of(v);
        }
        return List.of();
    }
    static List<AnnotationNode> annotations(List<AnnotationNode> a,List<AnnotationNode> b) {
        List<AnnotationNode> result = new ArrayList<>();
        if (a!=null) result.addAll(a);
        if (b!=null) result.addAll(b);
        return result;
    }
    static String simple(AnnotationNode a) { return a.desc.substring(a.desc.lastIndexOf('/')+1,a.desc.length()-1); }
    static String mapped(JsonObject ref,String mix,String text) {
        JsonObject table = ref.getAsJsonObject("mappings");
        if (table!=null && table.has(mix) && table.getAsJsonObject(mix).has(text))
            return table.getAsJsonObject(mix).get(text).getAsString();
        JsonObject data = ref.getAsJsonObject("data");
        if (data != null && data.has("searge")) {
            JsonObject searge = data.getAsJsonObject("searge").getAsJsonObject(mix);
            if (searge != null && searge.has(text)) return searge.get(text).getAsString();
        }
        return text;
    }
    static String member(String selector) {
        return selector.startsWith("L") && selector.contains(";") && selector.indexOf(';') < selector.indexOf('(')
                ? selector.substring(selector.indexOf(';')+1) : selector;
    }
    static boolean matches(String selector, MethodNode m) {
        return selector.equals(m.name) || selector.equals(m.name+m.desc);
    }
    void inspect(ZipFile jar,String cfg,boolean own) throws IOException {
        JsonObject config;
        try { config=json(jar,cfg); }
        catch (JsonParseException | IllegalStateException e) {
            if (own) throw e;
            System.out.println("UNREADABLE_CONFIG "+filename(jar)+" "+cfg); return;
        }
        if (!config.has("package")) return;
        if (own) {
            String id = cfg.split("\\.")[1];
            if (!mods.contains(MOD.getOrDefault(id,id))) return;
        }
        JsonObject ref = new JsonObject();
        if (config.has("refmap") && jar.getEntry(config.get("refmap").getAsString())!=null)
            ref=json(jar, config.get("refmap").getAsString());
        JsonObject injectors = config.getAsJsonObject("injectors");
        int defaultRequire = injectors != null && injectors.has("defaultRequire") ? injectors.get("defaultRequire").getAsInt() : 0;
        for (String side : List.of("mixins","client")) {
            if (!config.has(side)) continue;
            for (JsonElement entry : config.getAsJsonArray(side)) {
                String mix = (config.get("package").getAsString()+"."+entry.getAsString()).replace('.','/');
                if (own && cfg.equals("polyglottooltip.jei.mixins.json")) {
                    boolean hei=classes.containsKey("mezz/jei/search/ElementSearch");
                    if ((hei && mix.endsWith("/JeiFilterMixin")) || (!hei && entry.getAsString().startsWith("Hei"))) continue;
                }
                if (jar.getEntry(mix+".class")==null) {
                    if (own) fail("missing mixin "+mix);
                    continue;
                }
                inspectClass(jar, mix, ref, own, defaultRequire);
            }
        }
    }

    void inspectClass(ZipFile jar, String mix, JsonObject refmap, boolean own, int defaultRequire) throws IOException {
        ClassNode c = node(jar, mix, ClassReader.SKIP_CODE);
        for (AnnotationNode a : annotations(c.visibleAnnotations, c.invisibleAnnotations)) {
            if (!simple(a).equals("Mixin")) continue;
            List<Object> declared = new ArrayList<>(values(a, "targets"));
            declared.addAll(values(a, "value"));
            Map<String, ClassNode> targets = new LinkedHashMap<>();
            for (Object obj : declared) {
                String target = obj instanceof Type t ? t.getInternalName() : obj.toString().replace('.', '/');
                if (!own && !hooks.containsKey(target)) continue;
                targets.put(target, own && classes.containsKey(target) ? node(classes.get(target), target, 0) : null);
            }
            if (own && targets.values().stream().allMatch(Objects::isNull)) {
                String target = String.join(", ", targets.keySet());
                JsonObject gap = gaps.getAsJsonObject(target);
                if (targets.size() == 1 && acceptsMissingTarget(gap, mix))
                    System.out.println("KNOWN_ACCEPTED " + target + " " + gap.get("reason").getAsString());
                else fail(mix + " target class missing " + target);
                continue;
            }
            Map<String, Integer> variantHits = new TreeMap<>();
            for (MethodNode handler : c.methods) {
                for (AnnotationNode ann : annotations(handler.visibleAnnotations, handler.invisibleAnnotations)) {
                    String kind = simple(ann);
                    if (own && kind.equals("Accessor")) {
                        Type[] args = Type.getArgumentTypes(handler.desc);
                        String desc = args.length == 0 ? Type.getReturnType(handler.desc).getDescriptor() : args[0].getDescriptor();
                        for (Object field : values(ann, "value")) {
                            targets.forEach((name, tc) -> {
                                if (tc == null || tc.fields.stream().noneMatch(f -> f.name.equals(field) && f.desc.equals(desc)))
                                    fail(mix + " missing field " + name + "." + field + ":" + desc);
                            });
                        }
                        continue;
                    }
                    List<String> selectors = new ArrayList<>();
                    if (kind.equals("Overwrite")) selectors.add(handler.name + handler.desc);
                    if (kind.equals("Invoker"))
                        for (Object name : values(ann, "value")) selectors.add(name + handler.desc);
                    for (Object raw : values(ann, "method"))
                        selectors.add(member(mapped(refmap, mix, raw.toString())));
                    if (selectors.isEmpty()) continue;
                    if (own) {
                        int require = (int) values(ann, "require").stream().findFirst().orElse(-1);
                        boolean optional = (require < 0 ? defaultRequire : require) == 0 &&
                                !kind.equals("Invoker") && !kind.equals("Overwrite");
                        // TOP CE and TheOneSmeagle expose different signatures for the same render pass.
                        String family = null;
                        if (optional && mix.endsWith("/theoneprobe/TopOverlayMixin")) {
                            family = switch (handler.name) {
                                case "polyglot$begin", "polyglot$beginFading" -> "render HEAD";
                                case "polyglot$guard", "polyglot$guardFading" -> "render guard";
                                default -> null;
                            };
                        }
                        int hits = verifyHandler(targets, selectors, ann, refmap, mix, handler.name + handler.desc, optional, family != null);
                        if (family != null) variantHits.merge(family, hits, Integer::sum);
                    } else {
                        for (String target : targets.keySet()) for (String selector : selectors)
                            compare(jar, new Hook(target, selector, kind, mix));
                    }
                }
            }
            variantHits.forEach((family, hits) -> {
                System.out.println(mix + " " + family + " hits=" + hits);
                if (hits == 0) fail(mix + " " + family + " has no matching handler");
            });
        }
    }

    int verifyHandler(Map<String, ClassNode> targets, List<String> selectors, AnnotationNode ann,
                       JsonObject ref, String mix, String handler, boolean optional, boolean grouped) {
        List<String> misses = new ArrayList<>();
        List<String> invokes = new ArrayList<>();
        for (Object point : values(ann, "at")) {
            AnnotationNode at = (AnnotationNode) point;
            if (values(at, "value").contains("INVOKE"))
                invokes.add(mapped(ref, mix, values(at, "target").get(0).toString()));
        }
        int totalHits = 0;
        for (var target : targets.entrySet()) {
            ClassNode tc = target.getValue();
            if (tc == null) {
                misses.add("missing target class " + target.getKey());
                continue;
            }
            String source = filename(classes.get(tc.name)) + " " + tc.name + ".";
            boolean matched = false;
            for (MethodNode m : tc.methods) {
                if (selectors.stream().noneMatch(selector -> matches(selector, m))) continue;
                matched = true;
                checked++;
                String signature = m.name + m.desc;
                hooks.computeIfAbsent(tc.name, key -> new ArrayList<>()).add(new Hook(tc.name, signature, simple(ann), mix));
                if (invokes.isEmpty()) totalHits++;
                for (String call : invokes) {
                    int hits = 0;
                    for (AbstractInsnNode insn : m.instructions) {
                        if (insn instanceof MethodInsnNode i && (call.equals("L"+i.owner+";"+i.name+i.desc)
                                || call.equals(i.name+i.desc))) hits++;
                    }
                    totalHits += hits;
                    if (hits == 0) misses.add(source + signature + " INVOKE " + call + " hits=0");
                }
            }
            if (!matched) misses.add(source + " missing " + selectors);
        }
        // Optional handlers can cover alternative targets, but a completely unbound handler is a matrix gap.
        if (optional && !grouped && totalHits == 0) fail(mix + "#" + handler + " totalHits=0: " + String.join(", ", misses));
        if (!optional) for (String miss : misses) fail(mix + "#" + handler + " " + miss);
        return totalHits;
    }

    void compare(ZipFile jar, Hook other) {
        for (Hook ours : hooks.get(other.target)) {
            if (!other.exclusive() && !ours.exclusive()) continue;
            if (!ours.selector.equals(other.selector) && !ours.selector.startsWith(other.selector + "(")) continue;
            String risk = ours.target+" "+ours.selector+" "+ours.mixin+" "+filename(jar)+" "+other.mixin;
            if (collisions.add(risk)) System.out.println("COLLISION_RISK " + risk);
        }
    }
    boolean acceptsMissingTarget(JsonObject gap, String mix) throws IOException {
        if (gap == null || !gap.has("mixin") || !mix.equals(gap.get("mixin").getAsString())
                || !slotId.equals(gap.get("slot").getAsString())
                || classes.containsKey(gap.get("absentClass").getAsString())) return false;
        String jarName = gap.get("jar").getAsString();
        String marker = gap.get("marker").getAsString();
        for (ZipFile jar : configs.keySet()) {
            if (!filename(jar).equals(jarName) || jar.getEntry(marker) == null) continue;
            try {
                byte[] hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(jar.getName())));
                return HexFormat.of().formatHex(hash).equals(gap.get("sha256").getAsString());
            } catch (NoSuchAlgorithmException e) {
                throw new AssertionError(e);
            }
        }
        return false;
    }

    void report(JsonObject slot) {
        // Some forks omit or reuse metadata. Recognize the APIs the product actually targets.
        Map<String,String> markers = Map.of(
                "mcjty/theoneprobe/rendering/OverlayRenderer", "theoneprobe",
                "mcp/mobius/waila/overlay/OverlayRenderer", "waila",
                "mezz/jei/ingredients/IngredientFilter", "jei",
                "dev/emi/emi/api/EmiApi", "emi",
                "me/shedaniel/rei/api/client/REIRuntime", "roughlyenoughitems",
                "appeng/core/AppEng", "appliedenergistics2",
                "us/getfluxed/controlsearch/client/gui/GuiNewControls", "controlling",
                "io/enderdev/endermodpacktweaks/features/keybinds/GuiNewControls", "endermodpacktweaks");
        markers.forEach((name, id) -> { if (classes.containsKey(name)) mods.add(id); });
        for (String name : classes.keySet()) {
            String p=supers.get(name);
            while (p!=null && !p.isEmpty()) {
                if (p.equals("net/minecraft/client/gui/GuiControls")) {
                    String owner = filename(classes.get(name));
                    controlOwners.add(owner);
                    if (!Set.of("us/getfluxed/controlsearch/client/gui/GuiNewControls",
                            "io/enderdev/endermodpacktweaks/features/keybinds/GuiNewControls").contains(name)) {
                        JsonObject gap = gaps.getAsJsonObject(name);
                        if (gap != null && gap.has("unlessLoaded") && !mods.contains(gap.get("unlessLoaded").getAsString()))
                            System.out.println("KNOWN_ACCEPTED "+name+" "+gap.get("reason").getAsString());
                        else fail("UNSUPPORTED_GAP Keybind Search "+owner+" "+name);
                    }
                    break;
                }
                p=supers.get(p);
            }
        }
        for (String domain : new TreeSet<>(DOMAINS.keySet())) {
            Set<String> found=new TreeSet<>(Arrays.asList(DOMAINS.get(domain).split(" ")));
            found.retainAll(mods);
            if (domain.equals("HUD") && classes.containsKey("mcjty/theoneprobe/rendering/OverlayRenderer"))
                found.add(filename(classes.get("mcjty/theoneprobe/rendering/OverlayRenderer")));
            if (domain.equals("Recipe Viewer") && classes.containsKey("mezz/jei/search/ElementSearch")) found.add("HEI");
            if (domain.equals("Storage/Terminal") && classes.containsKey("appeng/core/AppEng"))
                found.add(filename(classes.get("appeng/core/AppEng")));
            if (domain.equals("Keybind Search")) found.addAll(controlOwners);
            if (domain.equals("Fluid Container/GUI")) found.addAll(fluidOwners);
            if (domain.equals("Dynamic Name Risk")) found.addAll(dynamicOwners);
            System.out.println(domain+" "+found);
            if (domain.equals("Recipe Viewer")) for (String id : List.of("emi", "roughlyenoughitems"))
                if (found.contains(id)) fail("UNSUPPORTED_GAP legacy recipe viewer "+id);
            if (domain.equals("HUD") && found.contains("jade")) fail("UNSUPPORTED_GAP legacy HUD jade");
            if (found.isEmpty()) fail("no domain coverage: "+domain);
        }
        for (JsonElement id : slot.getAsJsonArray("expectedMods")) if (!mods.contains(id.getAsString())) fail("missing expected mod "+id);
        gaps.entrySet().stream().filter(e->mods.contains(e.getKey())).forEach(e->System.out.println("KNOWN_ACCEPTED "+e.getKey()+" "+e.getValue().getAsJsonObject().get("reason").getAsString()));
    }

    public static void main(String[] args) throws Exception {
        try (ZipFile product=new ZipFile(args[0]); var files=Files.list(Path.of(args[1]))) {
            MatrixInspector scan=new MatrixInspector(args[3], JsonParser.parseString(Files.readString(Path.of(args[4]))).getAsJsonObject());
            try {
                Map<ZipFile, Future<List<String>>> pending = new LinkedHashMap<>();
                ExecutorService pool = Executors.newFixedThreadPool(Math.min(6, Runtime.getRuntime().availableProcessors()));
                try {
                    for (Path file : files.filter(p -> p.toString().endsWith(".jar")).sorted().toList()) {
                        String name = file.getFileName().toString();
                        if (name.startsWith("polyglottooltip-") || name.startsWith("polyglot-devbridge-")) continue;
                        ZipFile jar = new ZipFile(file.toFile());
                        scan.configs.put(jar, new ArrayList<>());
                        pending.put(jar, pool.submit(() -> readIndex(jar)));
                    }
                    for (var job : pending.entrySet()) scan.index(job.getKey(), job.getValue().get());
                } finally {
                    pool.shutdownNow();
                }
                scan.report(JsonParser.parseString(Files.readString(Path.of(args[2]))).getAsJsonObject().getAsJsonObject(args[3]));
                for (ZipEntry e : Collections.list(product.entries())) if (e.getName().matches("polyglottooltip\\..+\\.mixins\\.json"))
                    scan.inspect(product,e.getName(),true);
                for (var item : scan.configs.entrySet()) for (String cfg : item.getValue()) scan.inspect(item.getKey(),cfg,false);
                if (scan.checked==0) scan.fail("no target methods checked");
                System.out.println("methods="+scan.checked+" failures="+scan.failures+" collisionWarnings="+scan.collisions.size());
            } finally { for (ZipFile jar : scan.configs.keySet()) jar.close(); }
            if (scan.failures>0) System.exit(1);
        }
    }
}
