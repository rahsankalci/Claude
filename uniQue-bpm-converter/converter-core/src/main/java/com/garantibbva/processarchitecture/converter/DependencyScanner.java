package com.garantibbva.processarchitecture.converter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Uretilen Java dosyalarinin {@code import} satirlarindan hangi kutuphanelerin gerektigini cikarir.
 * Boylece pom'daki bagimliliklar bir ayara degil, uretilen koda baglidir ("package ... does not exist" hatasi olmaz).
 */
final class DependencyScanner {

    private static final Pattern IMPORT = Pattern.compile("(?m)^import\\s+(?:static\\s+)?([\\w.]+?)(?:\\.\\*)?;");

    /** Paket oneki -> gerekli Jackson artifact'i. */
    private static final Map<String, String> JACKSON = new LinkedHashMap<>();

    static {
        JACKSON.put("com.fasterxml.jackson.annotation.", "jackson-annotations");
        JACKSON.put("com.fasterxml.jackson.core.", "jackson-core");
        JACKSON.put("com.fasterxml.jackson.databind.", "jackson-databind");
    }

    /** ark-bpm parent'larinin sagladigi ya da JDK'dan gelen paketler: uyari uretmez. */
    private static final String[] KNOWN = {"java.", "javax.", "org.kie.", "org.jbpm.", "org.drools.", "org.slf4j.",
        "org.springframework.", "com.fasterxml.jackson.", "org.optaplanner.", "org.mvel2.", "org.apache.commons."};

    private DependencyScanner() {
    }

    /** Dosya yolu {@code prefix} ile baslayan {@code .java} dosyalarindaki import'lar. */
    static Set<String> imports(Map<String, String> files, String prefix) {
        Set<String> out = new LinkedHashSet<>();
        for (Map.Entry<String, String> e : files.entrySet()) {
            if (e.getKey().startsWith(prefix) && e.getKey().endsWith(".java")) {
                Matcher m = IMPORT.matcher(e.getValue());
                while (m.find()) {
                    out.add(m.group(1));
                }
            }
        }
        return out;
    }

    /** Import'lardan gereken Jackson artifact'lari (jackson-annotations, jackson-core, jackson-databind). */
    static Set<String> jacksonArtifacts(Set<String> imports) {
        Set<String> out = new LinkedHashSet<>();
        for (String i : imports) {
            for (Map.Entry<String, String> e : JACKSON.entrySet()) {
                if (i.startsWith(e.getKey())) {
                    out.add(e.getValue());
                }
            }
        }
        return out;
    }

    /** Bilinmeyen (ne JDK, ne ark-bpm parent'i, ne projenin kendi paketi) kutuphaneler: kullaniciya uyari. */
    static List<String> unknown(Set<String> imports, String ownPackage) {
        List<String> out = new ArrayList<>();
        outer:
        for (String i : imports) {
            if (i.startsWith(ownPackage + ".") || i.startsWith("com.garantibbva.processarchitecture.")) {
                continue;
            }
            for (String k : KNOWN) {
                if (i.startsWith(k)) {
                    continue outer;
                }
            }
            out.add(i);
        }
        return out;
    }
}
