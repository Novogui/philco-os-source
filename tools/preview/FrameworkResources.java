import com.android.ide.common.rendering.api.RenderResources;
import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ResourceReference;
import com.android.ide.common.rendering.api.ResourceValue;
import com.android.ide.common.rendering.api.ResourceValueImpl;
import com.android.ide.common.rendering.api.StyleItemResourceValue;
import com.android.ide.common.rendering.api.StyleItemResourceValueImpl;
import com.android.ide.common.rendering.api.StyleResourceValue;
import com.android.ide.common.rendering.api.StyleResourceValueImpl;
import com.android.resources.ResourceType;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * [vibe] Resolve RECURSOS DE FRAMEWORK a partir de <sdk>/platforms/android-XX/data/res —
 * o mesmo material que o Android Studio usa para montar o resolver do layout render.
 * Sem isto, o layoutlib-bridge (arquitetura DynamicRenderResources) delega toda a
 * resolucao a um RenderResources vazio e qualquer inflate morre em
 * Resources$NotFoundException (ex.: config_scrollbarSize no ViewConfiguration).
 *
 * Cobre os tipos de valor simples (dimen/integer/bool/string/color/etc.), styles com
 * heranca (explicita por "parent" e implicita por nome pontuado), referencias
 * "@type/name" / "?attr/name" e drawables por caminho de arquivo.
 */
final class FrameworkResources extends RenderResources {

    private static final String DEFAULT_THEME = "Theme.Material";
    private static final int MAX_Deref_DEPTH = 32;

    private final File resDir;
    /** Tipos de valor simples: nome -> valor cru. */
    private final Map<ResourceType, Map<String, String>> simple = new HashMap<>();
    /** Styles: nome -> dados (parent + itens). */
    private final Map<String, StyleData> styles = new HashMap<>();
    private final Map<String, StyleResourceValue> styleCache = new HashMap<>();
    /** Drawables/arquivos: nome -> caminho absoluto (procurado sob demand). */
    private final Map<String, String> fileValues = new HashMap<>();
    private boolean loaded;
    private boolean loadFailed;

    private static final class StyleData {
        String parent;
        final Map<String, String> items = new LinkedHashMap<>();
    }

    FrameworkResources(String frameworkResDir) {
        this.resDir = new File(frameworkResDir);
    }

    // ---------------- carga ----------------

    private synchronized void ensureLoaded() {
        if (loaded || loadFailed) return;
        loaded = true;
        try {
            File values = new File(resDir, "values");
            File[] files = values.listFiles();
            if (files == null) { loadFailed = true; return; }
            Arrays.sort(files);
            XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
            factory.setNamespaceAware(false);
            for (File f : files) {
                if (!f.getName().endsWith(".xml")) continue;
                if (f.getName().equals("public.xml") || f.getName().equals("symbols.xml")
                        || f.getName().startsWith("attrs_manifest")) continue;
                parseValuesFile(f, factory);
            }
        } catch (Throwable t) {
            System.err.println("[framework-res] carga falhou: " + t);
            loadFailed = true;
        }
    }

    private void parseValuesFile(File f, XmlPullParserFactory factory) throws Exception {
        try (InputStreamReader in = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            XmlPullParser p = factory.newPullParser();
            p.setInput(in);
            String styleName = null;
            StyleData style = null;
            String itemType = null;
            String itemName = null;
            StringBuilder text = new StringBuilder();
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev == XmlPullParser.START_TAG) {
                    String tag = p.getName();
                    text.setLength(0);
                    if (tag.equals("style")) {
                        styleName = attr(p, "name");
                        style = styles.computeIfAbsent(styleName, k -> new StyleData());
                        String parent = attr(p, "parent");
                        if (parent != null && parent.length() > 0) {
                            // "@*android:style/X" / "@android:style/X" / "X"
                            int slash = parent.lastIndexOf('/');
                            style.parent = slash >= 0 ? parent.substring(slash + 1) : parent;
                            if (style.parent.isEmpty()) style.parent = null;
                        }
                    } else if (tag.equals("item") && style != null) {
                        itemType = attr(p, "type");
                        itemName = attr(p, "name");
                    } else if (tag.equals("item")) {
                        itemType = attr(p, "type");
                        itemName = attr(p, "name");
                    } else if (tag.equals("declare-styleable")) {
                        styleName = null; // grupos de attrs: so guardamos os attrs crus
                    }
                } else if (ev == XmlPullParser.TEXT) {
                    text.append(p.getText());
                } else if (ev == XmlPullParser.END_TAG) {
                    String tag = p.getName();
                    if (tag.equals("style")) {
                        styleName = null;
                        style = null;
                    } else if (tag.equals("item")) {
                        if (itemName != null) {
                            String value = text.toString().trim();
                            if (style != null) {
                                style.items.put(itemName, value);
                            } else if (itemType != null) {
                                ResourceType t = ResourceType.getEnum(itemType);
                                if (t != null) {
                                    simple.computeIfAbsent(t, k -> new HashMap<>()).put(itemName, value);
                                }
                            }
                        }
                        itemType = null;
                        itemName = null;
                    } else if (!tag.equals("style") && styleName == null) {
                        ResourceType t = ResourceType.getEnum(tag);
                        if (t != null) {
                            String name = attr(p, "name");
                            if (name != null) {
                                simple.computeIfAbsent(t, k -> new HashMap<>())
                                        .put(name, text.toString().trim());
                            }
                        }
                    }
                }
            }
        }
    }

    private static String attr(XmlPullParser p, String name) {
        for (int i = 0; i < p.getAttributeCount(); i++) {
            if (name.equals(p.getAttributeName(i))) return p.getAttributeValue(i);
        }
        return null;
    }

    // ---------------- consulta ----------------

    @Override
    public ResourceValue getFrameworkResource(ResourceType type, String name) {
        ensureLoaded();
        if (type == ResourceType.STYLE) {
            return getStyle(ResourceReference.create(ResourceNamespace.ANDROID, ResourceType.STYLE, name));
        }
        Map<String, String> map = simple.get(type);
        if (map == null || !map.containsKey(name)) {
            // Recursos "arquivo" (drawable/raw/layout/anim/xml): procurar no disco.
            if (type == ResourceType.DRAWABLE || type == ResourceType.RAW
                    || type == ResourceType.LAYOUT || type == ResourceType.ANIM
                    || type == ResourceType.ANIMATOR || type == ResourceType.XML) {
                return fileResource(type, name);
            }
            return null;
        }
        ResourceValueImpl v = new ResourceValueImpl(ResourceNamespace.ANDROID, type, name, map.get(name));
        return resolveResValue(v);
    }

    private ResourceValue fileResource(ResourceType type, String name) {
        String cached = fileValues.get(type + "/" + name);
        if (cached == null) {
            String[] prefixes = {"drawable", "raw", "layout", "anim", "animator", "xml"};
            outer:
            for (String prefix : prefixes) {
                File base = new File(resDir, prefix);
                File[] dirs = base.getParentFile() == null ? null
                        : resDir.listFiles((d, n) -> n.startsWith(prefix));
                if (dirs == null) continue;
                Arrays.sort(dirs);
                for (File dir : dirs) {
                    File[] files = dir.listFiles();
                    if (files == null) continue;
                    Arrays.sort(files);
                    for (File file : files) {
                        String fn = file.getName();
                        if (fn.startsWith(name + ".")) {
                            cached = file.getAbsolutePath().replace('\\', '/');
                            break outer;
                        }
                    }
                }
            }
            if (cached == null) cached = "";
            fileValues.put(type + "/" + name, cached);
        }
        if (cached.isEmpty()) return null;
        return new ResourceValueImpl(ResourceNamespace.ANDROID, type, name, cached);
    }

    @Override
    public ResourceValue getResolvedResource(ResourceReference reference) {
        ensureLoaded();
        if (reference.getNamespace() != ResourceNamespace.ANDROID) return null;
        return getFrameworkResource(reference.getResourceType(), reference.getName());
    }

    @Override
    public ResourceValue getUnresolvedResource(ResourceReference reference) {
        ensureLoaded();
        if (reference.getNamespace() != ResourceNamespace.ANDROID) return null;
        return new ResourceValueImpl(reference, null);
    }

    @Override
    public StyleResourceValue getStyle(ResourceReference reference) {
        ensureLoaded();
        if (reference.getNamespace() != ResourceNamespace.ANDROID) return null;
        String name = reference.getName();
        StyleResourceValue cached = styleCache.get(name);
        if (cached != null) return cached;
        StyleData data = styles.get(name);
        if (data == null) return null;
        StyleResourceValueImpl srv =
                new StyleResourceValueImpl(ResourceNamespace.ANDROID, name, data.parent, null);
        for (Map.Entry<String, String> e : data.items.entrySet()) {
            srv.addItem(new StyleItemResourceValueImpl(
                    ResourceNamespace.ANDROID, e.getKey(), e.getValue(), null));
        }
        styleCache.put(name, srv);
        return srv;
    }

    @Override
    public StyleResourceValue getParent(StyleResourceValue style) {
        ensureLoaded();
        String parentName = style.getParentStyleName();
        if (parentName == null) {
            // Parent implicito: "Widget.Material.TextView" -> "Widget.Material"
            String name = style.getName();
            int dot = name.lastIndexOf('.');
            if (dot > 0 && styles.containsKey(name.substring(0, dot))) {
                parentName = name.substring(0, dot);
            } else {
                return null;
            }
        }
        return getStyle(ResourceReference.create(
                ResourceNamespace.ANDROID, ResourceType.STYLE, parentName));
    }

    @Override
    public ResourceValue findItemInStyle(StyleResourceValue style, ResourceReference ref) {
        ensureLoaded();
        StyleResourceValue current = style;
        int depth = 0;
        while (current != null && depth++ < MAX_Deref_DEPTH) {
            StyleItemResourceValue item = current.getItem(ref.getNamespace(), ref.getName());
            if (item == null) {
                item = current.getItem(ResourceNamespace.ANDROID, ref.getName());
            }
            if (item != null) {
                ResourceValueImpl v = new ResourceValueImpl(
                        ResourceNamespace.ANDROID, ref.getResourceType(), ref.getName(), item.getValue());
                return resolveResValue(v);
            }
            current = getParent(current);
        }
        return null;
    }

    @Override
    public ResourceValue findItemInTheme(ResourceReference ref) {
        return findItemInStyle(getDefaultTheme(), ref);
    }

    @Override
    public StyleResourceValue getDefaultTheme() {
        ensureLoaded();
        return getStyle(ResourceReference.create(
                ResourceNamespace.ANDROID, ResourceType.STYLE, DEFAULT_THEME));
    }

    @Override
    public ResourceValue findResValue(String reference, boolean forceFrameworkOnly) {
        ensureLoaded();
        if (reference == null || reference.isEmpty()) return null;
        char first = reference.charAt(0);
        if (first == '@') {
            ResourceValue v = parseAtReference(reference);
            return v == null ? null : resolveResValue(v);
        }
        if (first == '?') {
            String body = stripAttrPrefix(reference.substring(1));
            int slash = body.lastIndexOf('/');
            if (slash >= 0) body = body.substring(slash + 1);
            return findItemInTheme(ResourceReference.create(
                    ResourceNamespace.ANDROID, ResourceType.ATTR, body));
        }
        return null;
    }

    private ResourceValue parseAtReference(String ref) {
        String body = ref.substring(1);
        ResourceNamespace ns = ResourceNamespace.ANDROID;
        if (body.startsWith("android:")) {
            body = body.substring("android:".length());
        } else if (body.startsWith("*android:")) {
            body = body.substring("*android:".length());
        }
        int slash = body.indexOf('/');
        if (slash <= 0) return null;
        ResourceType type = ResourceType.getEnum(body.substring(0, slash));
        if (type == null) return null;
        String name = body.substring(slash + 1);
        return getFrameworkResource(type, name);
    }

    private static String stripAttrPrefix(String s) {
        if (s.startsWith("attr/")) return s.substring("attr/".length());
        return s;
    }

    @Override
    public ResourceValue resolveResValue(ResourceValue value) {
        ensureLoaded();
        if (value == null) return null;
        String v = value.getValue();
        if (v == null) return value;
        String trimmed = v.trim();
        char first = trimmed.isEmpty() ? ' ' : trimmed.charAt(0);
        if (first != '@' && first != '?') return value;
        return dereferenceRecursive(value, 0);
    }

    private ResourceValue dereferenceRecursive(ResourceValue value, int depth) {
        if (depth > MAX_Deref_DEPTH) return value;
        String v = value.getValue() == null ? "" : value.getValue().trim();
        if (v.isEmpty()) return value;
        char first = v.charAt(0);
        if (first == '@') {
            ResourceValue target = parseAtReference(v);
            if (target == null) return null;
            String tv = target.getValue();
            if (tv != null && !tv.isEmpty() && (tv.charAt(0) == '@' || tv.charAt(0) == '?')) {
                return dereferenceRecursive(target, depth + 1);
            }
            return target;
        }
        if (first == '?') {
            String body = stripAttrPrefix(v.substring(1));
            int slash = body.lastIndexOf('/');
            if (slash >= 0) body = body.substring(slash + 1);
            ResourceValue target = findItemInTheme(ResourceReference.create(
                    ResourceNamespace.ANDROID, ResourceType.ATTR, body));
            if (target == null) return null;
            String tv = target.getValue();
            if (tv != null && !tv.isEmpty() && (tv.charAt(0) == '@' || tv.charAt(0) == '?')) {
                return dereferenceRecursive(target, depth + 1);
            }
            return target;
        }
        return value;
    }
}
