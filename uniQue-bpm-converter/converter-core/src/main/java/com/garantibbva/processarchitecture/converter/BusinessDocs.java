package com.garantibbva.processarchitecture.converter;

import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Act;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Conn;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Mapping;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Scope;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Surecin <b>is (business) aciklamasi</b>: "bu akis ne yapiyor?" sorusunun cevabi.
 *
 * <p>Avrasya XML'inde surec / aktivite {@code Description} ve {@code Documentation} alanlari, aktivite
 * turleri, ProgramID'ler, kuyruklar, kosullar ve veri eslemelerinden teknik olmayan bir anlatim
 * cikarir. Eslesme dosyasindaki {@code <ProgramID>.aciklama} degerleri de kullanilir. Uretilen metin
 * hem {@code IS_ACIKLAMASI.md} dosyasina hem de README'nin "Is aciklamasi" bolumune yazilir.
 */
public final class BusinessDocs {
    private BusinessDocs() {
    }

    static final int MAX_MAPPINGS = 8;

    /** Ayri dosya (IS_ACIKLAMASI.md). */
    static String file(AvrasyaProcess p, ConverterOptions o, ServiceMapping sm, String root) {
        StringBuilder md = new StringBuilder();
        md.append("# ").append(p.name).append(" - Is Aciklamasi\n\n");
        md.append("> Bu dokuman `uniQue-bpm-converter` tarafindan Avrasya XML'inden otomatik cikarilmistir. ")
                .append("Teknik ayrintilar icin [README.md](README.md).\n");
        body(md, p, o, sm, root, "##");
        return md.toString();
    }

    /** README icindeki bolum (baslik seviyesi {@code ###}). */
    static void section(StringBuilder md, AvrasyaProcess p, ConverterOptions o, ServiceMapping sm, String root) {
        body(md, p, o, sm, root, "###");
    }

    /** Surecin tek paragraflik ozeti (BPMN dokumantasyonu ve README ozeti icin). */
    public static String summary(AvrasyaProcess p, ServiceMapping sm) {
        StringBuilder sb = new StringBuilder();
        String own = text(p.description, p.documentation, p.name);
        if (!own.isEmpty()) {
            sb.append(sentence(own)).append(' ');
        }
        List<Act> steps = ordered(p.root);
        int auto = 0;
        int manual = 0;
        int blocks = 0;
        for (Act a : steps) {
            if (a.isBlock()) {
                blocks++;
            } else if (a.isManual()) {
                manual++;
            } else {
                auto++;
            }
        }
        sb.append("Surec ").append(steps.size()).append(" adimdan olusur");
        List<String> parts = new ArrayList<>();
        if (auto > 0) {
            parts.add(auto + " otomatik sistem islemi");
        }
        if (manual > 0) {
            parts.add(manual + " kullanici gorevi");
        }
        if (blocks > 0) {
            parts.add(blocks + " alt surec");
        }
        if (!parts.isEmpty()) {
            sb.append(" (").append(String.join(", ", parts)).append(')');
        }
        sb.append('.');
        if (!steps.isEmpty()) {
            List<String> what = new ArrayList<>();
            for (Act a : steps) {
                String d = actText(a, sm);
                what.add(d.isEmpty() ? "**" + a.name + "**" : "**" + a.name + "** (" + lowerFirst(stripDot(d)) + ")");
            }
            sb.append(" Sirasiyla: ").append(String.join(" -> ", what)).append('.');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ govde

    private static void body(StringBuilder md, AvrasyaProcess p, ConverterOptions o, ServiceMapping sm, String root, String h) {
        md.append('\n').append(h).append(" Surec ne yapar?\n\n").append(summary(p, sm)).append('\n');

        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, String> e : p.attributes.entrySet()) {
            if (!e.getValue().isBlank()) {
                keys.add("`" + e.getKey() + "` (" + field(e.getValue()) + ")");
            }
        }
        if (!keys.isEmpty()) {
            md.append("\nHer surec ornegi su is referanslariyla izlenir: ").append(String.join(", ", keys)).append(".\n");
        }
        if (!root.isEmpty()) {
            md.append("\nSurec boyunca tasinan is verisi `").append(root).append("` konteyneridir; adimlar bu veriyi okur ve gunceller.\n");
        }

        md.append('\n').append(h).append(" Adim adim akis\n");
        scope(md, p.root, p.name, o, sm, h + "#", true);

        List<String> decisions = new ArrayList<>();
        decisions(p.root, decisions);
        if (!decisions.isEmpty()) {
            md.append('\n').append(h).append(" Karar noktalari\n\n");
            for (String d : decisions) {
                md.append("- ").append(d).append('\n');
            }
        }

        md.append('\n').append(h).append(" Hata durumlari\n\n");
        md.append("- Otomatik bir adimin servisi hata donerse ya da adimin basari kosulu saglanmazsa is, o adimin ")
                .append("kuyrugunda bir **Hata Kuyrugu** gorevine duser. Yetkili kullanici sorunu giderip adimi ")
                .append("**tekrar calistirir** (`TEKRAR`) ya da adimi **atlayarak** akisi devam ettirir (`ATLA`).\n");
        md.append("- Kullanici gorevinde basari kosulu saglanmazsa gorev ayni kuyruga yeniden acilir.\n");

        md.append("\n---\n*Bu aciklama XML'deki aktivite adlari, aciklamalari, kosullar ve veri eslemelerinden uretilmistir; ")
                .append("is birimince gozden gecirilmelidir. Zenginlestirmek icin Avrasya'da aktivitelerin `Documentation` alanini ")
                .append("doldurun ya da `").append(Converter.SERVICE_MAPPING).append("` dosyasinda `<ProgramID>.aciklama=...` verin.*\n");
    }

    private static void scope(StringBuilder md, Scope s, String title, ConverterOptions o, ServiceMapping sm, String h, boolean main) {
        if (!main) {
            md.append('\n').append(h).append(" Alt surec: ").append(title).append("\n\n");
        } else {
            md.append('\n');
        }
        if (s.connectionsInferred) {
            md.append("> Not: bu akisin baglantilari XML'de yoktu; sira veri eslemelerinden tahmin edildi.\n\n");
        }
        List<Act> steps = ordered(s);
        if (steps.isEmpty()) {
            md.append("Bu akista is adimi yok.\n");
            return;
        }
        Act start = s.start();
        md.append("1. **Baslangic** - surec").append(main ? " baslatilir" : " ust surecten cagrilir").append(" ve ")
                .append(nextText(s, start)).append(".\n");
        int n = 2;
        for (Act a : steps) {
            md.append(n++).append(". **").append(a.name).append("** - _").append(kind(a)).append("_\n");
            String d = actText(a, sm);
            if (!d.isEmpty()) {
                md.append("   - Ne yapar: ").append(sentence(d)).append('\n');
            } else {
                md.append("   - Ne yapar: ").append(defaultWhat(a)).append('\n');
            }
            String who = who(a, o);
            if (!who.isEmpty()) {
                md.append("   - Kim: ").append(who).append('\n');
            }
            List<String> data = mappings(a);
            if (!data.isEmpty()) {
                md.append("   - Veri: ").append(String.join("; ", data)).append('\n');
            }
            String endc = a.endCondition == null ? "" : a.endCondition.trim();
            if (!a.isBlock() && !endc.isEmpty() && !"TRUE".equalsIgnoreCase(endc)) {
                md.append("   - Basari kosulu: ").append(humanize(endc))
                        .append(a.isManual() ? " (saglanmazsa gorev yeniden acilir)" : " (saglanmazsa Hata Kuyruguna duser)").append('\n');
            }
            md.append("   - Sonra: ").append(nextText(s, a)).append('\n');
        }
        md.append(n).append(". **Bitis** - surec tamamlanir.\n");
        for (Act a : steps) {
            if (a.block != null) {
                scope(md, a.block, a.name, o, sm, h, false);
            }
        }
    }

    // ------------------------------------------------------------------ parcalar

    private static String kind(Act a) {
        if (a.isBlock()) {
            return "alt surec";
        }
        if (a.isManual()) {
            return "kullanici gorevi";
        }
        return a.programId.isBlank() ? "otomatik islem" : "otomatik sistem islemi, program " + a.programId;
    }

    private static String defaultWhat(Act a) {
        if (a.isBlock()) {
            return "\"" + a.name + "\" alt surecini calistirir (asagida).";
        }
        if (a.isManual()) {
            return "Kullanici is verisini inceler / tamamlar ve gorevi bitirir.";
        }
        return a.programId.isBlank() ? "Sistem tarafinda otomatik calisir."
                : "Avrasya programi **" + a.programId + "** sistem tarafinda otomatik calistirilir.";
    }

    private static String who(Act a, ConverterOptions o) {
        if (a.isBlock()) {
            return "";
        }
        String q;
        if ("S".equalsIgnoreCase(a.wqOption) && !a.wqId.isBlank()) {
            q = "`WQ_" + a.wqId + "` kuyrugu";
        } else if ("C".equalsIgnoreCase(a.wqOption)) {
            q = "is verisindeki " + field(a.wqFromContainer) + " alaninda yazan kuyruk";
        } else {
            q = "`" + (a.isManual() ? o.defaultGroup : o.errorGroup) + "` kuyrugu";
        }
        return a.isManual() ? q + " kullanicilari" : "sistem; hata olursa " + q;
    }

    /** Aktivitenin kendi aciklamasi (Documentation > Description > eslesme dosyasindaki aciklama). */
    private static String actText(Act a, ServiceMapping sm) {
        String t = text(a.documentation, a.description, a.name);
        if (t.isEmpty() && sm != null && !a.programId.isBlank()) {
            t = sm.description(a.programId);
        }
        return t;
    }

    private static List<String> mappings(Act a) {
        List<String> res = new ArrayList<>();
        int total = 0;
        for (Mapping m : a.maps) {
            if (!m.isInput()) {
                continue;
            }
            String dst = m.dstNode == null ? "" : m.dstNode.trim();
            String src = m.srcNode == null ? "" : m.srcNode.trim();
            String line;
            if ("S".equalsIgnoreCase(m.valueType)) {
                line = field(dst) + " = " + (src.isEmpty() ? "bos" : "'" + src + "'");
            } else if ("C".equalsIgnoreCase(m.valueType)) {
                List<String> ps = new ArrayList<>();
                for (String part : src.split("\\+")) {
                    ps.add(field(part.trim()));
                }
                line = field(dst) + " = " + String.join(" + ", ps) + " birlesimi";
            } else if (src.equals(dst) && !src.contains("/")) {
                String from = m.srcActivity == null || m.srcActivity.isBlank() ? "" : " (" + ("Start".equalsIgnoreCase(m.srcActivity)
                        ? "surec girdisinden" : "\"" + m.srcActivity + "\" adimindan") + ")";
                line = "is verisinin tamamini alir" + from;
            } else {
                line = field(dst) + " <- " + field(src);
            }
            total++;
            if (res.size() < MAX_MAPPINGS) {
                res.add(line);
            }
        }
        if (total > res.size()) {
            res.add("... ve " + (total - res.size()) + " esleme daha");
        }
        return res;
    }

    private static String nextText(Scope s, Act a) {
        if (a == null) {
            return "akis baslar";
        }
        List<String> res = new ArrayList<>();
        List<Conn> outs = new ArrayList<>();
        for (Conn c : s.conns) {
            if (c.src.equals(a.index)) {
                outs.add(c);
            }
        }
        boolean parallel = outs.size() > 1 && outs.stream().allMatch(c -> "TRUE".equalsIgnoreCase(c.condition));
        for (Conn c : outs) {
            Act d = s.byIndex(c.dst);
            if (d == null) {
                continue;
            }
            String target = d.isEnd() ? "surec biter" : "**" + d.name + "** adimina gecilir";
            if ("TRUE".equalsIgnoreCase(c.condition)) {
                res.add(target);
            } else {
                res.add(humanize(c.condition) + " ise " + target);
            }
        }
        if (res.isEmpty()) {
            return a.isStart() ? "akis baslar" : "surec biter";
        }
        if (parallel) {
            return "ayni anda (paralel): " + String.join("; ", res);
        }
        return String.join("; ", res);
    }

    private static void decisions(Scope s, List<String> out) {
        for (Act a : s.acts) {
            int conditional = 0;
            for (Conn c : s.conns) {
                if (c.src.equals(a.index) && !"TRUE".equalsIgnoreCase(c.condition)) {
                    conditional++;
                }
            }
            if (conditional > 0) {
                out.add("**" + (a.isStart() ? "Baslangic" : a.name) + "** sonrasi: " + nextText(s, a) + ".");
            }
            if (a.block != null) {
                decisions(a.block, out);
            }
        }
    }

    /** Baslangictan baglantilari izleyerek (genislik oncelikli) is adimlari; ulasilamayanlar sona eklenir. */
    static List<Act> ordered(Scope s) {
        Set<Act> seen = new LinkedHashSet<>();
        Deque<Act> q = new ArrayDeque<>();
        Act st = s.start();
        if (st != null) {
            q.add(st);
        }
        while (!q.isEmpty()) {
            Act a = q.poll();
            if (!seen.add(a)) {
                continue;
            }
            for (Conn c : s.conns) {
                if (c.src.equals(a.index)) {
                    Act d = s.byIndex(c.dst);
                    if (d != null && !seen.contains(d)) {
                        q.add(d);
                    }
                }
            }
        }
        seen.addAll(s.acts);
        List<Act> res = new ArrayList<>();
        for (Act a : seen) {
            if (!a.isStart() && !a.isEnd()) {
                res.add(a);
            }
        }
        return res;
    }

    // ------------------------------------------------------------------ kosullari okunur hale getirme

    private static final Pattern PATH = Pattern.compile("\"?<%\\s*([^%]*?)\\s*%>\"?");
    private static final Pattern NOT_EMPTY = Pattern.compile("(\\{\\{F\\d+}})\\s*(?:!=|<>)\\s*\"\"");
    private static final Pattern EMPTY = Pattern.compile("(\\{\\{F\\d+}})\\s*=\\s*\"\"");
    private static final Pattern CMP = Pattern.compile("(\\{\\{F\\d+}})\\s*(!=|<>|<=|>=|=|<|>)\\s*(\"[^\"]*\"|-?\\d+(?:\\.\\d+)?|\\{\\{F\\d+}})");

    /** {@code ("<%a/b/return_code%>"="00") AND ...} -> {@code return_code = '00' ve ...} */
    static String humanize(String cond) {
        if (cond == null || cond.isBlank() || "TRUE".equalsIgnoreCase(cond.trim())) {
            return "her zaman";
        }
        List<String> fields = new ArrayList<>();
        Matcher m = PATH.matcher(cond.trim());
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            fields.add(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement("{{F" + (fields.size() - 1) + "}}"));
        }
        m.appendTail(sb);
        String s = sb.toString();
        s = NOT_EMPTY.matcher(s).replaceAll("$1 dolu");
        s = EMPTY.matcher(s).replaceAll("$1 bos");
        Matcher c = CMP.matcher(s);
        sb = new StringBuilder();
        while (c.find()) {
            String op;
            switch (c.group(2)) {
                case "=": op = "="; break;
                case "!=":
                case "<>": op = "farkli"; break;
                default: op = c.group(2);
            }
            String v = c.group(3);
            if (v.startsWith("\"")) {
                v = "'" + v.substring(1, v.length() - 1) + "'";
            }
            String rep = "farkli".equals(op) ? c.group(1) + " " + v + " degil" : c.group(1) + " " + op + " " + v;
            c.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        c.appendTail(sb);
        s = sb.toString()
                .replaceAll("(?i)\\s+(AND|VE|&&)\\s+", " ve ")
                .replaceAll("(?i)\\s+(OR|VEYA|\\|\\|)\\s+", " veya ")
                .replaceAll("(?i)\\bNOT\\s+", "degil ")
                .replaceAll("\\(\\s*(\\{\\{F\\d+}}[^()]*?)\\s*\\)", "$1");
        for (int i = 0; i < fields.size(); i++) {
            s = s.replace("{{F" + i + "}}", field(fields.get(i)));
        }
        return s.trim();
    }

    /** {@code sExport_sALL/sExport_sWIP/return_code} -> {@code `return_code`} (tam yol ipucuyla). */
    static String field(String path) {
        String p = path == null ? "" : path.trim();
        if (p.isEmpty()) {
            return "``";
        }
        int i = p.lastIndexOf('/');
        return "`" + (i < 0 ? p : p.substring(i + 1)) + "`";
    }

    // ------------------------------------------------------------------ metin

    /** Ilk anlamli metin (aktivite adinin aynisi olan aciklamalar atlanir). */
    private static String text(String first, String second, String name) {
        for (String t : new String[] {first, second}) {
            String x = t == null ? "" : t.replaceAll("\\s+", " ").trim();
            if (!x.isEmpty() && !x.equalsIgnoreCase(name == null ? "" : name.trim())) {
                return x;
            }
        }
        return "";
    }

    private static String sentence(String s) {
        String t = s.trim();
        if (t.isEmpty()) {
            return t;
        }
        t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
        return t.matches(".*[.!?]$") ? t : t + ".";
    }

    private static String stripDot(String s) {
        return s.trim().replaceAll("[.!?]+$", "");
    }

    private static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
