package com.garantibbva.processarchitecture.converter;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Proje diske yazilirken IntelliJ'in kullanicinin makinesindeki ayarlarina bakar:
 * <ul>
 * <li>{@code options/jdk.table.xml}'deki SDK'lardan istenen surumu (or. 21.0.5) bulur ve onun IntelliJ'deki adini
 * {@code .idea/misc.xml}'e yazar; boylece proje acildiginda SDK secili gelir.</li>
 * <li>Maven penceresinde kjar ve service'in kok projenin altinda gorunmesi ("Group Modules") IntelliJ'de proje
 * klasorunde degil, IntelliJ config klasorunde ({@code workspace/<ProjectId>.xml}) tutulur; projeye bir ProjectId
 * verip bu ayari orada acar.</li>
 * </ul>
 * Hicbir adim donusumu bozmaz: IntelliJ bulunamazsa {@code .idea/misc.xml} oldugu gibi kalir.
 * Testlerde/baska makinelerde config kokunu {@code -Duniqueconverter.ideaConfigDir=...} ile degistirin
 * ("none": hic dokunma).
 */
final class IdeaSetup {
    private IdeaSetup() {
    }

    static final String CONFIG_PROPERTY = "uniqueconverter.ideaConfigDir";

    /** JetBrains config kok klasoru (icinde IntelliJIdea2024.3, IdeaIC2025.1 ...); yoksa null. */
    static Path jetbrainsConfigRoot() {
        String override = System.getProperty(CONFIG_PROPERTY);
        if (override != null && !override.isBlank()) {
            return "none".equalsIgnoreCase(override.trim()) ? null : Paths.get(override.trim());
        }
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home", "");
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return appData == null ? Paths.get(home, "AppData", "Roaming", "JetBrains") : Paths.get(appData, "JetBrains");
        }
        if (os.contains("mac")) {
            return Paths.get(home, "Library", "Application Support", "JetBrains");
        }
        String xdg = System.getenv("XDG_CONFIG_HOME");
        return xdg == null || xdg.isBlank() ? Paths.get(home, ".config", "JetBrains") : Paths.get(xdg, "JetBrains");
    }

    /** IntelliJ IDEA (Ultimate / Community) config klasorleri, en son kullanilan once. */
    static List<Path> ideaConfigDirs(Path root) {
        List<Path> dirs = new ArrayList<>();
        if (root == null || !Files.isDirectory(root)) {
            return dirs;
        }
        try (Stream<Path> s = Files.list(root)) {
            s.filter(Files::isDirectory)
                    .filter(d -> d.getFileName().toString().matches("(IntelliJIdea|IdeaIC|IdeaIE)\\d.*"))
                    .forEach(dirs::add);
        } catch (IOException e) {
            return dirs;
        }
        dirs.sort(Comparator.comparingLong(IdeaSetup::lastUsed).reversed());
        return dirs;
    }

    private static long lastUsed(Path dir) {
        long t = 0;
        for (Path p : new Path[] {dir.resolve("options"), dir.resolve("options/jdk.table.xml"), dir.resolve("options/recentProjects.xml"), dir}) {
            File f = p.toFile();
            if (f.exists()) {
                t = Math.max(t, f.lastModified());
            }
        }
        return t;
    }

    /** jdk.table.xml'deki bir Java SDK: IntelliJ'deki adi ve surum metni (or. "Oracle OpenJDK 21.0.5"). */
    static final class Sdk {
        final String name;
        final String version;

        Sdk(String name, String version) {
            this.name = name;
            this.version = version;
        }
    }

    static List<Sdk> sdks(Path ideaConfigDir) {
        List<Sdk> out = new ArrayList<>();
        Path table = ideaConfigDir.resolve("options").resolve("jdk.table.xml");
        if (!Files.isRegularFile(table)) {
            return out;
        }
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setExpandEntityReferences(false);
            Document d = f.newDocumentBuilder().parse(table.toFile());
            NodeList jdks = d.getElementsByTagName("jdk");
            for (int i = 0; i < jdks.getLength(); i++) {
                Element j = (Element) jdks.item(i);
                String name = child(j, "name");
                String type = child(j, "type");
                if (name == null || name.isBlank() || (type != null && !type.equals("JavaSDK"))) {
                    continue;
                }
                String version = child(j, "version");
                out.add(new Sdk(name, version == null ? "" : version));
            }
        } catch (Exception e) {
            // okunamayan tablo: SDK secimi elle yapilir
        }
        return out;
    }

    private static String child(Element e, String tag) {
        NodeList l = e.getChildNodes();
        for (int i = 0; i < l.getLength(); i++) {
            if (l.item(i) instanceof Element && ((Element) l.item(i)).getTagName().equals(tag)) {
                return ((Element) l.item(i)).getAttribute("value");
            }
        }
        return null;
    }

    /**
     * Istenen JDK'yi ({@code wanted}: IntelliJ SDK adi ya da surum, or. "21.0.5", "21", "corretto-21") SDK listesinde
     * arar; IntelliJ'deki adini dondurur. Oncelik: ayni ad &gt; surumu {@code wanted}'i iceren &gt; ayni ana surum
     * ({@code release}). Bulunamazsa null.
     */
    static String match(List<Sdk> sdks, String wanted, String release) {
        String w = wanted == null ? "" : wanted.trim();
        for (Sdk s : sdks) {
            if (s.name.equals(w)) {
                return s.name;
            }
        }
        if (w.matches("\\d+")) {
            release = w; // yalnizca ana surum ("21"): o surumun en yenisi
        } else if (!w.isEmpty() && Character.isDigit(w.charAt(0))) {
            Pattern exact = Pattern.compile("(?<![\\d.])" + Pattern.quote(w) + "(?![\\d])");
            for (Sdk s : sdks) {
                if (exact.matcher(s.version).find() || exact.matcher(s.name).find()) {
                    return s.name;
                }
            }
        }
        String major = release == null ? "" : release.trim();
        if (!major.isEmpty()) {
            Pattern p = Pattern.compile("(?<![\\d.])" + Pattern.quote(major) + "(?![\\d])");
            Sdk best = null;
            for (Sdk s : sdks) {
                if (p.matcher(s.version).find() || p.matcher(s.name).find()) {
                    if (best == null || compareVersions(s.version, best.version) > 0) {
                        best = s;
                    }
                }
            }
            if (best != null) {
                return best.name;
            }
        }
        return null;
    }

    private static int compareVersions(String a, String b) {
        int[] x = numbers(a);
        int[] y = numbers(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int c = Integer.compare(i < x.length ? x[i] : 0, i < y.length ? y[i] : 0);
            if (c != 0) {
                return c;
            }
        }
        return 0;
    }

    private static int[] numbers(String v) {
        Matcher m = Pattern.compile("(\\d+(?:\\.\\d+)*)").matcher(v == null ? "" : v);
        if (!m.find()) {
            return new int[0];
        }
        String[] p = m.group(1).split("\\.");
        int[] r = new int[p.length];
        for (int i = 0; i < p.length; i++) {
            try {
                r[i] = Integer.parseInt(p[i]);
            } catch (NumberFormatException e) {
                r[i] = 0;
            }
        }
        return r;
    }

    private static final Pattern PROJECT_ID = Pattern.compile("<component\\s+name=\"ProjectId\"\\s+id=\"([^\"]+)\"");
    private static final String NAVIGATOR = "  <component name=\"MavenProjectNavigator\">\n"
            + "    <option name=\"groupStructurally\" value=\"true\" />\n"
            + "  </component>\n";

    /**
     * Proje yazildiktan sonra cagrilir. {@code misc.xml}'deki SDK adini IntelliJ'deki gercek adla degistirir ve
     * (istenirse) Maven penceresinde modulleri kok projenin altinda gruplar. Yapilanlari {@code r.info}'ya yazar.
     */
    static void apply(Path projectRoot, ConversionResult r) {
        if (r.ideaJdkName == null) {
            return; // .idea uretilmedi
        }
        List<Path> dirs = ideaConfigDirs(jetbrainsConfigRoot());
        if (dirs.isEmpty()) {
            return;
        }
        try {
            String sdk = null;
            for (Path d : dirs) {
                sdk = match(sdks(d), r.ideaJdkName, r.javaRelease);
                if (sdk != null) {
                    break;
                }
            }
            Path misc = projectRoot.resolve(".idea/misc.xml");
            if (sdk != null && Files.isRegularFile(misc)) {
                String m = new String(Files.readAllBytes(misc), StandardCharsets.UTF_8);
                String n = m.replaceFirst("project-jdk-name=\"[^\"]*\"", Matcher.quoteReplacement("project-jdk-name=\"" + Names.xmlEscape(sdk) + "\""));
                Files.write(misc, n.getBytes(StandardCharsets.UTF_8));
                r.files.put(".idea/misc.xml", n);
                r.info.add("IntelliJ: proje SDK'si '" + sdk + "' (" + r.ideaJdkName + ") olarak ayarlandi.");
            } else if (sdk == null) {
                r.warnings.add("IntelliJ'de '" + r.ideaJdkName + "' (Java " + r.javaRelease + ") SDK'si bulunamadi; "
                        + "File > Project Structure > SDKs'tan ekleyin ya da 'IntelliJ proje JDK adi' ayarina SDK adini yazin.");
            }
            if (r.ideaGroupModules) {
                groupModules(projectRoot, dirs);
                r.info.add("IntelliJ: Maven penceresinde kjar ve service kok projenin altinda gruplanir (Group Modules).");
            }
        } catch (IOException | RuntimeException e) {
            r.warnings.add("IntelliJ ayarlari yazilamadi (" + e.getMessage() + "); proje yine de acilir.");
        }
    }

    /** .idea/workspace.xml'e ProjectId (yoksa) ve IntelliJ config/workspace/&lt;id&gt;.xml'e groupStructurally=true. */
    static void groupModules(Path projectRoot, List<Path> dirs) throws IOException {
        Path ws = projectRoot.resolve(".idea/workspace.xml");
        String id = null;
        if (Files.isRegularFile(ws)) {
            String w = new String(Files.readAllBytes(ws), StandardCharsets.UTF_8);
            Matcher m = PROJECT_ID.matcher(w);
            if (m.find()) {
                id = m.group(1);
            } else {
                id = newId();
                int end = w.lastIndexOf("</project>");
                if (end < 0) {
                    return; // tanimadigimiz bicim: dokunma
                }
                w = w.substring(0, end) + "  <component name=\"ProjectId\" id=\"" + id + "\" />\n" + w.substring(end);
                Files.write(ws, w.getBytes(StandardCharsets.UTF_8));
            }
        } else {
            id = newId();
            Files.createDirectories(ws.getParent());
            Files.write(ws, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<project version=\"4\">\n"
                    + "  <component name=\"ProjectId\" id=\"" + id + "\" />\n</project>\n").getBytes(StandardCharsets.UTF_8));
        }
        for (Path d : dirs) {
            Path f = d.resolve("workspace").resolve(id + ".xml");
            if (!Files.isRegularFile(f)) {
                Files.createDirectories(f.getParent());
                Files.write(f, ("<application>\n" + NAVIGATOR + "</application>\n").getBytes(StandardCharsets.UTF_8));
                continue;
            }
            String x = new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
            String y;
            if (x.contains("name=\"MavenProjectNavigator\"")) {
                if (x.contains("name=\"groupStructurally\"")) {
                    y = x.replaceFirst("(name=\"groupStructurally\"\\s+value=\")false(\")", "$1true$2");
                } else if (Pattern.compile("<component\\s+name=\"MavenProjectNavigator\"\\s*/>").matcher(x).find()) {
                    y = x.replaceFirst("<component\\s+name=\"MavenProjectNavigator\"\\s*/>", Matcher.quoteReplacement(NAVIGATOR.trim()));
                } else {
                    y = x.replaceFirst("(<component\\s+name=\"MavenProjectNavigator\"\\s*>)",
                            "$1\n    <option name=\"groupStructurally\" value=\"true\" />");
                }
            } else {
                int end = x.lastIndexOf("</");
                y = end < 0 ? x : x.substring(0, end) + NAVIGATOR + x.substring(end);
            }
            if (!y.equals(x)) {
                Files.write(f, y.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private static final String ID_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    /** IntelliJ'in urettigine benzer 27 karakterlik ProjectId. */
    static String newId() {
        SecureRandom r = new SecureRandom();
        StringBuilder b = new StringBuilder("2");
        for (int i = 0; i < 26; i++) {
            b.append(ID_CHARS.charAt(r.nextInt(ID_CHARS.length())));
        }
        return b.toString();
    }
}
