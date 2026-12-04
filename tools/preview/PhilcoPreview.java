import com.android.ide.common.rendering.api.*;
import com.android.ide.common.rendering.api.SessionParams.RenderingMode;
import com.android.layoutlib.bridge.Bridge;
import com.android.layoutlib.bridge.android.DynamicRenderResources;
import com.android.layoutlib.bridge.impl.ParserFactory;
import com.android.resources.Density;
import com.android.resources.ScreenOrientation;
import com.android.resources.ScreenRound;
import com.android.resources.ScreenSize;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;

/**
 * Renderizador headless de layouts Android usando o MESMO motor do Android Studio
 * (layoutlib). Desenha a view real do PhilcoOS num BufferedImage e salva PNG â€”
 * sem device, sem ADB, sem instalar APK.
 *
 * Compilacao:
 *   javac -cp "<layoutlib-api>;<layoutlib>" PhilcoPreview.java
 * Execucao:
 *   java -cp "<layoutlib-api>;<layoutlib>;<app-classes>;<R.jar>;." PhilcoPreview <layout.xml> <saida.png> [largura] [altura]
 */
public class PhilcoPreview {

    static final class NopLog implements ILayoutLog {
        @Override public void warning(String tag, String message, Object d1, Object d2) {
            System.out.println("[layoutlib/" + tag + "] " + message);
        }
        @Override public void error(String tag, String message, Object d1, Object d2) {
            System.out.println("[layoutlib/" + tag + "] " + message);
        }
        @Override public void error(String tag, String message, Throwable t, Object d1, Object d2) {
            System.err.println("[layoutlib/" + tag + "] " + message);
            if (t != null) t.printStackTrace();
        }
        @Override public void fidelityWarning(String tag, String message, Throwable t, Object d1, Object d2) { }
        @Override public void logAndroidFramework(int priority, String tag, String message) { }
    }

    /** Callback minimo: carrega as classes do app e resolve IDs dinamicos. */
    static final class Callback extends LayoutlibCallback {
        private final ClassLoader loader;
        private final Map<String, Integer> synthetic = new HashMap<>();
        private Map<Integer, ResourceReference> idToRef;
        private Map<String, Integer> refToId;
        private int nextId = 0x7f000000;

        Callback(ClassLoader loader) { this.loader = loader; }

        /**
         * Le as constantes de R (app: com.philco.ultra777.home.R e framework:
         * android.R). Sem os ids REAIS o layoutlib nao liga nomes de atributos
         * ("app:demo", "android:layout_width") aos ids usados na compilacao, e
         * nenhum atributo resolve - todo wrap_content vem com altura 0.
         */
        private synchronized void ensureRealIds() {
            if (idToRef != null) return;
            idToRef = new HashMap<>();
            refToId = new HashMap<>();
            int[] skipped = {0};
            loadIds(loader, "com.philco.ultra777.home.R", ResourceNamespace.RES_AUTO, skipped);
            loadIds(loader, "android.R", ResourceNamespace.ANDROID, skipped);
            System.out.println("[R] " + idToRef.size() + " ids reais"
                    + (skipped[0] > 0 ? " (" + skipped[0] + " ignorados)" : ""));
        }

        private void loadIds(ClassLoader loader, String rClass, ResourceNamespace ns, int[] skipped) {
            try {
                Class<?> r = loader.loadClass(rClass);
                for (Class<?> c : r.getDeclaredClasses()) {
                    String type = c.getSimpleName();
                    if (type.equals("styleable")) continue;
                    for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                        if (f.getType() != int.class) continue;
                        int mod = f.getModifiers();
                        if (!java.lang.reflect.Modifier.isStatic(mod)
                                || !java.lang.reflect.Modifier.isPublic(mod)) continue;
                        try {
                            f.setAccessible(true);
                            int id = f.getInt(null);
                            ResourceReference ref = new ResourceReference(
                                    ns,
                                    com.android.resources.ResourceType.fromXmlTagName(type),
                                    f.getName());
                            idToRef.put(id, ref);
                            refToId.put(ref.getNamespace() + ":" + ref.getResourceType().getName() + "/"
                                    + ref.getName(), id);
                        } catch (Throwable bad) { skipped[0]++; }
                    }
                }
            } catch (Throwable t) {
                System.err.println("[R] nao foi possivel ler " + rClass + ": " + t);
            }
        }
        @Override public Object loadView(String name, Class[] constructorSignature, Object[] constructorArgs)
                throws Exception {
            try {
                Class<?> clazz = loader.loadClass(name);
                if (constructorSignature == null || constructorSignature.length == 0) {
                    Constructor<?> c = clazz.getDeclaredConstructor(android.content.Context.class);
                    c.setAccessible(true);
                    return c.newInstance(constructorArgs[0]);
                }
                Constructor<?> c = clazz.getDeclaredConstructor(constructorSignature);
                c.setAccessible(true);
                return c.newInstance(constructorArgs);
            } catch (Throwable t) {
                System.err.println("[loadView FALHOU] " + name + " -> " + t);
                throw t instanceof Exception ? (Exception) t : new RuntimeException(t);
            }
        }

        @Override public ResourceReference resolveResourceId(int id) {
            ensureRealIds();
            return idToRef.get(id);
        }

        @Override public int getOrGenerateResourceId(ResourceReference ref) {
            ensureRealIds();
            String key = ref.getNamespace() + ":" + ref.getResourceType() + "/" + ref.getName();
            Integer v = refToId.get(key);
            if (v == null) {
                v = synthetic.get(key);
                if (v == null) { v = nextId++; synthetic.put(key, v); }
            }
            return v;
        }

        @Override public ILayoutPullParser getParser(ResourceValue value) { return null; }

        @Override public AdapterBinding getAdapterBinding(Object adapterParent, Map<String, String> map) { return null; }

        @Override public ActionBarCallback getActionBarCallback() { return null; }

        // --- XmlParserFactory ---
        // [vibe] Cria o KXmlParser DIRETO (kxml2.jar no classpath): chamar ParserFactory
        // aqui recursaria â€” ParserFactory.create delega de volta a esta fabrica.
        @Override public XmlPullParser createXmlParserForPsiFile(String content) {
            return createFromString(content);
        }
        @Override public XmlPullParser createXmlParserForFile(String path) {
            try {
                org.kxml2.io.KXmlParser parser = new org.kxml2.io.KXmlParser();
                // [vibe] Sem FEATURE_PROCESS_NAMESPACES o inflater nao encontra NENHUM attr
                // por URI ("android:layout_width" etc.) e o render sai em branco.
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
                parser.setInput(new FileInputStream(path), null);
                return parser;
            } catch (Exception e) { throw new RuntimeException(e); }
        }
        @Override public XmlPullParser createXmlParser() {
            try {
                org.kxml2.io.KXmlParser parser = new org.kxml2.io.KXmlParser();
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
                return parser;
            } catch (XmlPullParserException e) { throw new RuntimeException(e); }
        }
        private XmlPullParser createFromString(String content) {
            try {
                org.kxml2.io.KXmlParser parser = new org.kxml2.io.KXmlParser();
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
                parser.setInput(new java.io.StringReader(content));
                return parser;
            } catch (XmlPullParserException e) { throw new RuntimeException(e); }
        }
    }

    /** Envelopa o XmlPullParser do layoutlib para expor ILayoutPullParser. */
    static final class ParserWrapper implements ILayoutPullParser {
        private final XmlPullParser delegate;
        ParserWrapper(XmlPullParser delegate) { this.delegate = delegate; }

        @Override public Object getViewCookie() { return null; }
        // O RenderSessionImpl embrulha este parser num BridgeXmlBlockParser usando
        // justamente este namespace (namespace do arquivo, res-auto para layouts).
        @Override public ResourceNamespace getLayoutNamespace() { return ResourceNamespace.RES_AUTO; }

        @Override public void setFeature(String name, boolean state) throws XmlPullParserException { delegate.setFeature(name, state); }
        @Override public boolean getFeature(String name) { return delegate.getFeature(name); }
        @Override public void setProperty(String name, Object value) throws XmlPullParserException { delegate.setProperty(name, value); }
        @Override public Object getProperty(String name) { return delegate.getProperty(name); }
        @Override public void setInput(java.io.Reader in) throws XmlPullParserException { delegate.setInput(in); }
        @Override public void setInput(java.io.InputStream is, String enc) throws XmlPullParserException { delegate.setInput(is, enc); }
        @Override public String getInputEncoding() { return delegate.getInputEncoding(); }
        @Override public void defineEntityReplacementText(String e, String t) throws XmlPullParserException { delegate.defineEntityReplacementText(e, t); }
        @Override public int getNamespaceCount(int depth) throws XmlPullParserException { return delegate.getNamespaceCount(depth); }
        @Override public String getNamespacePrefix(int pos) throws XmlPullParserException { return delegate.getNamespacePrefix(pos); }
        @Override public String getNamespaceUri(int pos) throws XmlPullParserException { return delegate.getNamespaceUri(pos); }
        @Override public String getNamespace(String prefix) { return delegate.getNamespace(prefix); }
        @Override public int getDepth() { return delegate.getDepth(); }
        @Override public String getPositionDescription() { return delegate.getPositionDescription(); }
        @Override public int getLineNumber() { return delegate.getLineNumber(); }
        @Override public int getColumnNumber() { return delegate.getColumnNumber(); }
        @Override public boolean isWhitespace() throws XmlPullParserException { return delegate.isWhitespace(); }
        @Override public String getText() { return delegate.getText(); }
        @Override public char[] getTextCharacters(int[] holderForStartAndLength) { return delegate.getTextCharacters(holderForStartAndLength); }
        @Override public String getNamespace() { return delegate.getNamespace(); }
        @Override public String getName() { return delegate.getName(); }
        @Override public String getPrefix() { return delegate.getPrefix(); }
        @Override public boolean isEmptyElementTag() throws XmlPullParserException { return delegate.isEmptyElementTag(); }
        @Override public int getAttributeCount() { return delegate.getAttributeCount(); }
        @Override public String getAttributeNamespace(int index) { return delegate.getAttributeNamespace(index); }
        @Override public String getAttributeName(int index) { return delegate.getAttributeName(index); }
        @Override public String getAttributePrefix(int index) { return delegate.getAttributePrefix(index); }
        @Override public String getAttributeType(int index) { return delegate.getAttributeType(index); }
        @Override public boolean isAttributeDefault(int index) { return delegate.isAttributeDefault(index); }
        @Override public String getAttributeValue(int index) { return delegate.getAttributeValue(index); }
@Override public String getAttributeValue(String namespace, String name) {
            return delegate.getAttributeValue(namespace, name);
        }
        @Override public int getEventType() throws XmlPullParserException { return delegate.getEventType(); }
        @Override public int next() throws XmlPullParserException, java.io.IOException { return delegate.next(); }
        @Override public int nextToken() throws XmlPullParserException, java.io.IOException { return delegate.nextToken(); }
        @Override public void require(int type, String namespace, String name) throws XmlPullParserException, java.io.IOException { delegate.require(type, namespace, name); }
        @Override public String nextText() throws XmlPullParserException, java.io.IOException { return delegate.nextText(); }
        @Override public int nextTag() throws XmlPullParserException, java.io.IOException { return delegate.nextTag(); }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("uso: PhilcoPreview <layout.xml> <saida.png> [largura] [altura]");
            System.exit(2);
        }
        String layoutPath = args[0];
        String outPath = args[1];
        int width = args.length > 2 ? Integer.parseInt(args[2]) : 1280;
        int height = args.length > 3 ? Integer.parseInt(args[3]) : 720;

        String studio = System.getProperty("studio", "C:/PhilcoOS/.toolchain/android-studio/android-studio");
        File dataDir = new File(studio + "/plugins/design-tools/resources/layoutlib/data");
        // layoutlib monta o caminho da DLL como <icuDataPath>/libandroid_runtime.dll, entao esse
        // parametro precisa ser um DIRETORIO contendo libandroid_runtime.dll + icudt75l.dat.
        // Os tres arquivos sao "staged" juntos por tools/dev/preview.ps1.
        File nativeDir = new File(System.getProperty("nativeDir", "C:/PhilcoOS/tools/preview/native"));

        NopLog log = new NopLog();

        // ---- 1. init da ponte nativa ----
        Bridge bridge = new Bridge();
        // [vibe] _Original_Build.<clinit> faz split()/indice sobre essas propriedades:
        // mapa vazio = ArrayIndexOutOfBoundsException no createSession. Valores plausiveis
        // de TV Philco (RTD2851D); sdk/release acompanham a API do layoutlib empacotado.
        Map<String, String> platformProperties = new HashMap<>();
        platformProperties.put("ro.build.version.sdk", "35");
        platformProperties.put("ro.build.version.release", "15");
        platformProperties.put("ro.build.version.codename", "REL");
        platformProperties.put("ro.build.version.all_codenames", "REL");
        platformProperties.put("ro.build.version.incremental", "eng.philco.777");
        platformProperties.put("ro.build.version.security_patch", "2026-01-05");
        platformProperties.put("ro.build.id", "PHILCO777");
        platformProperties.put("ro.build.display.id", "PHILCOOS-ULTRA-777");
        platformProperties.put("ro.build.date.utc", "0");
        platformProperties.put("ro.build.host", "philco");
        platformProperties.put("ro.build.tags", "release-keys");
        platformProperties.put("ro.build.type", "user");
        platformProperties.put("ro.build.user", "philco");
        String fp = "philco/rtd2851/rtd2851:15/PHILCO777/777:user/release-keys";
        platformProperties.put("ro.build.fingerprint", fp);
        platformProperties.put("ro.bootimage.build.fingerprint", fp);
        platformProperties.put("ro.system.build.fingerprint", fp);
        platformProperties.put("ro.vendor.build.fingerprint", fp);
        platformProperties.put("ro.boot.qemu", "0");
        platformProperties.put("ro.boot.container", "0");
        platformProperties.put("ro.boot.hardware.sku", "PH42F10DSGWAVA");
        platformProperties.put("ro.bootloader", "unknown");
        platformProperties.put("ro.debuggable", "1");
        platformProperties.put("ro.hardware", "rtd2851");
        platformProperties.put("ro.treble.enabled", "false");
        platformProperties.put("ro.product.model", "PH42F10DSGWAVA");
        platformProperties.put("ro.product.brand", "Philco");
        platformProperties.put("ro.product.manufacturer", "Philco");
        platformProperties.put("ro.product.device", "rtd2851");
        platformProperties.put("ro.product.name", "philco_tv");
        platformProperties.put("ro.product.board", "rtd2851");
        // [vibe] _Original_Build faz abis[0] na lista da ABI do PROCESSO (JVM desktop = 64-bit):
        // abilist64 vazio -> ArrayIndexOutOfBounds. Valores coerentes com o processo de render.
        platformProperties.put("ro.product.cpu.abilist", "x86_64,armeabi-v7a");
        platformProperties.put("ro.product.cpu.abilist32", "armeabi-v7a");
        platformProperties.put("ro.product.cpu.abilist64", "x86_64");
        FrameworkResources frameworkRes = new FrameworkResources(new File(System.getProperty("platformValues",
                "C:/PhilcoOS/.toolchain/android-sdk/platforms/android-35/data/res/values")));
        boolean diag = Boolean.getBoolean("diag");
        boolean ok = bridge.init(
                platformProperties,
                new File(dataDir, "fonts"),
                nativeDir.getAbsolutePath(),
                new File(dataDir, "hyphen-data").getAbsolutePath(),
                nativeDir.getAbsolutePath(),
                new String[]{ new File(dataDir, "keyboards/Generic.kcm").getAbsolutePath() },
                buildEnumMap(),
                log);
        if (!ok) { System.err.println("Bridge.init falhou"); System.exit(3); }
System.out.println("[1/6] Bridge.init OK");
        DynamicRenderResources resources = new DynamicRenderResources(frameworkRes);
        resources.setLogger(log);
        System.out.println("[2/6] RenderResources pronto");

        // ---- 3. hardware: tela da TV (1280x720) ----
        HardwareConfig hw = new HardwareConfig(width, height, Density.XXXHIGH, 320f, 320f,
                ScreenSize.NORMAL, ScreenOrientation.LANDSCAPE, ScreenRound.NOTROUND, false);

        // ---- 4. callback ----
        // Fabrica de parsers do layoutlib (caminho canonico: ParserFactory cria o
        // LayoutParserWrapper sobre o XML de texto da fonte).
        LayoutlibCallback callback = new Callback(PhilcoPreview.class.getClassLoader());
        ParserFactory.setParserFactory(callback);

        // ---- 5. parser do XML ----
        // Le o arquivo primeiro: o preview aceita tanto o XML de TEXTO da fonte
        // quanto um XML ja compilado (binario AAPT2, como dentro do APK).
        byte[] raw = readAll(new FileInputStream(layoutPath));
        int p = 0;
        while (p < raw.length) {
            byte c = raw[p];
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r'
                    || c == (byte) 0xEF || c == (byte) 0xBB || c == (byte) 0xBF) p++;
            else break;
        }

        XmlPullParser rawParser;
        if (p < raw.length && raw[p] == '<') {
            System.out.println("[5/6] parser: XML de texto (KXml direto)");
            rawParser = callback.createXmlParserForFile(layoutPath);
        } else {
            System.out.println("[5/6] parser: XML compilado (" + raw.length + " bytes) -> XmlBlock");
            android.content.res.XmlBlock block = new android.content.res.XmlBlock(raw);
            rawParser = block.newParser();
        }

        // ---- 6. sessao + render ----
        SessionParams params = new SessionParams(new ParserWrapper(rawParser), RenderingMode.NORMAL,
                "philco-preview", hw, resources, callback, width, height, log);
RenderSession session = bridge.createSession(params);
        // ATENCAO (NAO PORTATIL): neste build especifico do layoutlib
        // (Android Studio Otter 2024.3.1.13, plugins/design-tools/lib/layoutlib.jar),
        // Bridge.createSession() JA executa init + inflate + render(true) internamente e
        // faz release() antes de retornar. Por isso lemos session.getResult() e NAO
        // chamamos session.render(): depois do createSession a sessao esta liberada
        // (mViewRoot nulo) e session.render() devolve ERROR_NOT_INFLATED null/null.
        // Se o layoutlib for atualizado, REVALIE este comportamento antes de confiar.
        // internamente e faz release() antes de retornar. Chamar session.render() depois
        // roda numa sessao liberada (mViewRoot nulo) -> ERROR_NOT_INFLATED null/null.
        // O resultado/imagem da renderizacao de criacao ficam guardados no BridgeRenderSession.
        Result result = session.getResult();
        if (!result.isSuccess()) {
            System.err.println("render falhou: " + result.getStatus() + " " + result.getErrorMessage()
                    + " / " + result.getException());
            // [vibe] stack completo para diagnosticar falhas de init/estaticos.
            Throwable t = result.getException();
            while (t != null) { t.printStackTrace(); t = t.getCause(); }
            System.exit(4);
        }
        BufferedImage image = session.getImage();
        if (image == null) { System.err.println("imagem nula"); System.exit(5); }
        ImageIO.write(image, "PNG", new File(outPath));
        System.out.println("[6/6] renderizado -> " + outPath + " (" + image.getWidth() + "x" + image.getHeight() + ")");

        // [diag] hierarquia realmente inflada + amostra de pixels do PNG
        if (diag) {
            for (ViewInfo vi : session.getRootViews()) printTree(vi, "");
            BufferedImage chk = ImageIO.read(new File(outPath));
            System.out.println("[diag] png type=" + chk.getType()
                    + " (10,10)=#" + Integer.toHexString(chk.getRGB(10, 10))
                    + " (640,60)=#" + Integer.toHexString(chk.getRGB(640, 60))
                    + " (640,360)=#" + Integer.toHexString(chk.getRGB(640, 360)));
        }

        session.dispose();
        bridge.dispose();
    }

    /**
     * Recursos de framework (@android:dimen/config_scrollbarSize etc.) exigidos pelo
     * construtor de View, ViewConfiguration, TextView, widgets etc. Sem eles o inflate
     * morre imediatamente. Fonte: platforms/android-XX/data/res/values/*.xml do prprio
     * SDK - nao ha dependencia externa.
     */
    static final class FrameworkResources extends RenderResources {
        private final Map<String, String> raw = new HashMap<>();
        private final Map<String, Map<String, Integer>> enums = new HashMap<>();

        FrameworkResources(File valuesDir) {
            File[] files = valuesDir.listFiles(new java.io.FilenameFilter() {
                @Override public boolean accept(File d, String n) { return n.endsWith(".xml"); }
            });
            if (files == null) return;
            java.util.Arrays.sort(files);
            for (File f : files) load(f);
            System.out.println("[2/6] framework resources: " + raw.size()
                    + " valores lidos de " + valuesDir);
        }

        private void load(File file) {
            try {
                javax.xml.parsers.DocumentBuilderFactory f =
                        javax.xml.parsers.DocumentBuilderFactory.newInstance();
                f.setNamespaceAware(false);
                f.setValidating(false);
                setFeature(f, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
                setFeature(f, "http://xml.org/sax/features/validation", false);
                org.w3c.dom.Document doc = f.newDocumentBuilder().parse(file);
                org.w3c.dom.NodeList children = doc.getDocumentElement().getChildNodes();
                for (int i = 0; i < children.getLength(); i++) {
                    org.w3c.dom.Node n = children.item(i);
                    if (n.getNodeType() != org.w3c.dom.Node.ELEMENT_NODE) continue;
                    org.w3c.dom.Element e = (org.w3c.dom.Element) n;
                    String type = e.getTagName();
                    String name = e.getAttribute("name");
                    if (e.hasAttribute("type")) type = e.getAttribute("type");
                    if (name == null || name.isEmpty()) continue;
                    if (type.equals("java-symbol") || type.equals("enum") || type.equals("flag")
                            || type.equals("style") || type.equals("declare-styleable")
                            || type.equals("plurals") || type.equals("string-array")
                            || type.equals("integer-array") || type.equals("array")
                            || type.equals("attr")) continue;   // tipos complexos: nao aplicaveis aqui
                    String value = e.getTextContent();
                    if (value == null) continue;
                    value = value.trim();
                    if (value.isEmpty()) continue;
                    raw.put(type + "/" + name, value);
                }
            } catch (Exception ignored) {
                // um values/ opcional nao pode derrubar o render
            }
        }

        private static void setFeature(javax.xml.parsers.DocumentBuilderFactory f,
                String name, boolean value) {
            try { f.setFeature(name, value); } catch (Exception ignored) { }
        }

        Map<String, Map<String, Integer>> enumMap() { return enums; }

        private ResourceValue forRef(ResourceReference ref) {
            String v = raw.get(ref.getResourceType().getName() + "/" + ref.getName());
            return v == null ? null : new ResourceValueImpl(ref, v);
        }

        @Override public ResourceValue getUnresolvedResource(ResourceReference ref) { return forRef(ref); }

        // O BridgeContext chama resolveResValue() sobre o UnresolvedResourceValue criado
        // a partir do valor encontrado no XML. A implementacao base devolve null -> o
        // valor nunca chega ao TypedArray. Aqui devolvemos o proprio valor.
@Override public ResourceValue resolveResValue(ResourceValue value) {
            if (value == null) return null;
            String v = value.getValue();
            if (v != null && (v.startsWith("@") || v.startsWith("?"))) {
                ResourceValue ref = findResValue(v, value.isFramework());
                return ref == null ? null : resolveResValue(ref);
            }
            return value;
        }

        @Override public ResourceValue getResolvedResource(ResourceReference ref) { return forRef(ref); }

        @Override public ResourceValue findResValue(String url, boolean isFramework) {
            if (url == null) return null;
            String k = url.trim();
            if (k.startsWith("@")) k = k.substring(1);
            int colon = k.indexOf(':');
            if (colon >= 0) k = k.substring(colon + 1);
            if (!raw.containsKey(k)) return null;
            int slash = k.indexOf('/');
            String type = slash > 0 ? k.substring(0, slash) : "string";
            String name = slash > 0 ? k.substring(slash + 1) : k;
            return new ResourceValueImpl(new ResourceReference(ResourceNamespace.ANDROID,
                    com.android.resources.ResourceType.fromXmlTagName(type), name), raw.get(k));
        }
    }

/**
     * Compila um XML de layout em TEXTO para o formato binario que o layoutlib
     * exige (o parser do inflate so funciona sobre XML compilado AAPT2, senao
     * nenhum atributo resolve e as views vem com altura 0).
     *
     * Faz o mesmo que o Gradle: aapt2 compile + aapt2 link, usando os recursos
     * REAIS do app (res/ + src/debug/res) e o manifest do modulo. Cacheia pelo
     * mtime dos recursos: se nada mudou, reusa o APK linkado.
     */
    static File compileToBinary(File layoutXml) throws Exception {
        String module  = System.getProperty("module", "C:/PhilcoOS/source/philco-home");
        String aapt2   = System.getProperty("aapt2", "C:/PhilcoOS/.toolchain/android-sdk/build-tools/35.0.0/aapt2.exe");
        String androidJar = System.getProperty("androidJar", "C:/PhilcoOS/.toolchain/android-sdk/platforms/android-35/android.jar");
        File cache = new File(System.getProperty("aaptCache", "C:/PhilcoOS/tools/preview/tmp/aapt"));

        java.util.List<File> resRoots = java.util.Arrays.asList(new File(module, "res"),
                new File(module, "src/debug/res"));
        StringBuilder keyB = new StringBuilder();
        for (File r : resRoots) collectKey(r, keyB);
        collectKey(new File(module, "AndroidManifest.xml"), keyB);
        collectKey(layoutXml, keyB);
        String key = Integer.toHexString(keyB.toString().hashCode());

        File work = new File(cache, key);
        File apk = new File(work, "preview.apk");
        File merged = new File(work, "res");
        if (!apk.isFile()) {
            deleteRec(work);
            merged.mkdirs();
            for (File r : resRoots) mergeRes(r, merged);
            File compiled = new File(work, "compiled.zip");
            run(aapt2, "compile", "--dir", merged.getAbsolutePath(), "-o", compiled.getAbsolutePath());

            File man = new File(work, "AndroidManifest.xml");
            patchManifest(new File(module, "AndroidManifest.xml"), man);
            run(aapt2, "link", "-o", apk.getAbsolutePath(),
                    "-R", compiled.getAbsolutePath(),
                    "--manifest", man.getAbsolutePath(),
                    "-I", androidJar,
                    "--auto-add-overlay", "--no-version-vectors",
                    "--min-sdk-version", "19", "--target-sdk-version", "19",
                    "--java", new File(work, "gen").getAbsolutePath());
        }

        String entry = "res/layout/" + layoutXml.getName();
        File out = new File(cache, layoutXml.getName() + "." + key + ".bin.xml");
        if (!out.isFile()) {
            try (java.util.zip.ZipFile zf = new java.util.zip.ZipFile(apk)) {
                java.util.zip.ZipEntry e = zf.getEntry(entry);
                if (e == null) throw new RuntimeException("layout " + entry + " nao esta no APK de preview");
                out.getParentFile().mkdirs();
                try (InputStream is = zf.getInputStream(e)) {
                    java.nio.file.Files.copy(is, out.toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        return out;
    }

    static void collectKey(File f, StringBuilder sb) {
        if (f.isDirectory()) {
            sb.append('D').append(f.getName()).append(';');
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) collectKey(k, sb);
        } else {
            sb.append('F').append(f.getName()).append(':')
              .append(f.lastModified()).append(':').append(f.length()).append(';');
        }
    }

    static void mergeRes(File src, File dst) throws Exception {
        if (src.isDirectory()) {
            File[] kids = src.listFiles();
            if (kids != null) for (File k : kids) mergeRes(k, new File(dst, k.getName()));
        } else {
            File d = new File(dst.getParentFile(), src.getName());
            if (d.isFile() && d.length() == src.length() && d.lastModified() == src.lastModified()) return;
            d.getParentFile().mkdirs();
            try (InputStream in = new FileInputStream(src)) {
                java.nio.file.Files.copy(in, d.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    static void patchManifest(File src, File dst) throws Exception {
        String raw = new String(readAll(new FileInputStream(src)), "UTF-8");
        if (!raw.contains("package=")) {
            raw = raw.replace("<manifest", "<manifest package=\"com.philco.ultra777.home\"");
        }
        try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(dst), "UTF-8")) {
            w.write(raw);
        }
    }

    static void run(String... cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.redirectErrorStream(true);
        Process pr = pb.start();
        String log = new String(readAll(pr.getInputStream()), "UTF-8");
        int code = pr.waitFor();
        if (code != 0) throw new RuntimeException(cmd[0] + " falhou (" + code + "): " + log);
    }
    static void deleteRec(File f) {
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRec(k);
        }
        f.delete();
    }

    /**
         * Mapa de enums/flags dos atributos (ex.: orientation=vertical) exigido
         * como 7o parametro do Bridge.init. Sem ele o layoutlib nao converte
         * "match_parent" em -1 e todo layout_width/height "desaparece".
         */
        static Map<String, Map<String, Integer>> buildEnumMap() {
            Map<String, Map<String, Integer>> out = new HashMap<>();
            String[] files = { "attrs.xml", "attrs_manifest.xml" };
            for (String fn : files) {
                File f = new File("C:/PhilcoOS/.toolchain/android-sdk/platforms/android-35/data/res/values/" + fn);
                if (!f.isFile()) continue;
                try {
                    javax.xml.parsers.DocumentBuilderFactory dbf =
                            javax.xml.parsers.DocumentBuilderFactory.newInstance();
                    dbf.setNamespaceAware(false);
                    dbf.setValidating(false);
                    try { dbf.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false); } catch (Exception ignored) { }
                    try { dbf.setFeature("http://xml.org/sax/features/validation", false); } catch (Exception ignored) { }
                    org.w3c.dom.Document doc = dbf.newDocumentBuilder().parse(f);
                    org.w3c.dom.NodeList attrs = doc.getElementsByTagName("attr");
                    for (int i = 0; i < attrs.getLength(); i++) {
                        org.w3c.dom.Element attr = (org.w3c.dom.Element) attrs.item(i);
                        String attrName = attr.getAttribute("name");
                        if (attrName == null || attrName.isEmpty()) continue;
                        org.w3c.dom.NodeList kids = attr.getChildNodes();
                        Map<String, Integer> m = null;
                        for (int j = 0; j < kids.getLength(); j++) {
                            org.w3c.dom.Node n = kids.item(j);
                            if (n.getNodeType() != org.w3c.dom.Node.ELEMENT_NODE) continue;
                            org.w3c.dom.Element e = (org.w3c.dom.Element) n;
                            String tag = e.getTagName();
                            if (!tag.equals("enum") && !tag.equals("flag")) continue;
                            try {
                                if (m == null) m = new HashMap<>();
                                m.put(e.getAttribute("name"), Integer.decode(e.getAttribute("value")));
                            } catch (NumberFormatException bad) { }
                        }
                        if (m != null) out.put(attrName, m);
                    }
                } catch (Exception ignored) { }
            }
            System.out.println("[framework] " + out.size() + " attrs com enum/flag");
            return out;
        }

        
    static void printTree(ViewInfo vi, String indent) {
        System.out.println(indent + "[view] " + vi.getClassName()
                + "  (" + vi.getLeft() + "," + vi.getTop() + ")-(" + vi.getRight() + "," + vi.getBottom() + ")");
        for (ViewInfo c : vi.getChildren()) printTree(c, indent + "  ");
    }

    static byte[] readAll(InputStream is) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) out.write(buf, 0, n);
        is.close();
        return out.toByteArray();
    }
}
