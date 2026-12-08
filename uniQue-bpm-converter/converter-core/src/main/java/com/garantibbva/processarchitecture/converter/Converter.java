package com.garantibbva.processarchitecture.converter;

import com.garantibbva.processarchitecture.converter.gen.BpmnGenerator;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Act;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Mapping;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Scope;
import com.garantibbva.processarchitecture.converter.parse.AvrasyaParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Giris noktasi: Avrasya (Oracle Workflow) XML'i -> BAMOE 8 / jBPM 7 Maven projesi (kjar + service).
 *
 * <pre>
 * ConversionResult r = new Converter(options).convert(Files.readString(xmlPath));
 * r.writeTo(outDir);
 * </pre>
 */
public final class Converter {

    /** Uretilen projenin dokumantasyonu (proje kokunde). */
    public static final String DOCUMENTATION = "README.md";
    public static final String BUSINESS_DOCUMENTATION = "IS_ACIKLAMASI.md";
    /** ProgramID -> handler parametreleri (doldurulup donusturucuye geri verilir). */
    public static final String SERVICE_MAPPING = "servis-eslemesi.properties";

    private final ConverterOptions opt;

    public Converter(ConverterOptions options) {
        this.opt = options.copy();
    }

    public ConversionResult convert(Path xmlFile) throws IOException {
        return convert(new String(Files.readAllBytes(xmlFile), StandardCharsets.UTF_8));
    }

    public ConversionResult convert(String xml) {
        AvrasyaParser parser = new AvrasyaParser();
        AvrasyaProcess p = parser.parse(xml);

        String artifactId = opt.artifactId.isBlank() ? Names.kebab(p.name) : opt.artifactId.trim();
        String pkg = opt.basePackage.isBlank() ? opt.groupId + "." + Names.packagePart(p.name) : opt.basePackage.trim();
        String root = detectContainerRoot(p);
        ConversionResult res = new ConversionResult(p.name, artifactId);
        res.warnings.addAll(parser.warnings());

        BpmnGenerator gen = new BpmnGenerator(opt, p, pkg, root, res.warnings);
        Map<String, String> processes = gen.generate();

        String pkgPath = pkg.replace('.', '/');
        String kjar = artifactId + "-kjar/";
        String svc = artifactId + "-service/";
        String className = Names.pascal(p.name);
        String slug = Names.kebab(p.name);

        Map<String, String> v = new HashMap<>();
        v.put("pkg", pkg);
        v.put("artifactId", artifactId);
        v.put("processName", p.name);
        v.put("processId", p.name);
        v.put("containerRoot", root);
        v.put("defaultGroup", opt.defaultGroup);
        v.put("errorGroup", opt.errorGroup);
        v.put("className", className);
        v.put("slug", slug);
        v.put("kbase", Names.xmlId(className.substring(0, 1).toLowerCase() + className.substring(1)) + "KBase");
        v.put("ksession", Names.xmlId(className.substring(0, 1).toLowerCase() + className.substring(1)) + "KSession");
        v.put("programIds", gen.programIds().isEmpty() ? "-" : String.join(", ", gen.programIds()));
        List<String> keyPaths = keyPaths(p, root);
        v.put("keyPaths", keyPaths.isEmpty() ? "" : "\"" + String.join("\", \"", keyPaths) + "\"");
        v.put("keyDoc", keyPaths.isEmpty()
                ? "ProcessInfo'da surec anahtari (Attributes/RefNode) yok; anahtar rastgele uretilir, durum {@code pid-<id>} ile sorgulanir."
                : "anahtar = " + String.join(" : ", keyPaths));
        v.put("programProps", programProps(gen));
        boolean ark = opt.useArkBpm;
        String handlerExpr = ark ? opt.serviceHandlerExpr.trim() : "new " + pkg + ".handler.AvrasyaServiceWorkItemHandler()";
        v.put("taskName", opt.effectiveTaskName());
        v.put("dataParam", "Data");
        v.put("errorResult", "ServiceError");
        v.put("taskDisplay", "Avrasya Servis");
        v.put("taskDescription", "Avrasya ProgramID servisini REST ile cagirir (bkz. AvrasyaServiceWorkItemHandler)");
        v.put("defaultHandler", "    \"defaultHandler\" : \"mvel: " + handlerExpr + "\",\n");
        v.put("handlerClassDoc", handlerExpr.isEmpty() ? "ark-bpm tarafindan kaydedilir" : handlerExpr);
        v.put("workItemHandlers", workItemHandlers(opt.effectiveTaskName(), handlerExpr, gen));
        StringBuilder ok = new StringBuilder();
        for (String st : opt.successStatuses.split(",")) {
            if (!st.isBlank()) {
                ok.append(ok.length() > 0 ? ", " : "").append('"').append(st.trim().replace("\\", "").replace("\"", "")).append('"');
            }
        }
        v.put("successStatuses", ok.toString());
        StringBuilder eps = new StringBuilder();
        java.util.Set<String> seen = new java.util.TreeSet<>();
        for (String id : gen.programIds()) {
            String ep = gen.serviceMapping().get(id, "endpoint");
            if (!ep.isEmpty() && seen.add(ep)) {
                eps.append("#   ").append(ep).append('\n');
            }
        }
        v.put("endpointList", eps.length() == 0 ? "#   -\n" : eps.toString());
        v.put("paramDoc", "ProgramID, ActivityName, " + opt.param("ENDPOINT_NAME") + ", " + opt.param("GRPC_SERVICE_CLASS") + ", "
                + opt.param("METHOD") + ", " + opt.param("REQUEST_CLASS") + ", " + opt.param("RESPONSE_CLASS") + ", "
                + opt.param("CONTENT_DATA") + " (surec konteyneri) -> donus: " + opt.param("RESULT") + ", " + opt.param("STATUS")
                + ", " + opt.param("STATUS_MSG"));
        v.put("serviceParent", opt.serviceParentGroupId + ":" + opt.serviceParentArtifactId + ":" + opt.serviceParentVersion);
        v.put("kjarParent", opt.kjarParentGroupId + ":" + opt.kjarParentArtifactId + ":" + opt.kjarParentVersion);
        StringBuilder pl = new StringBuilder();
        for (String id : gen.programIds()) {
            pl.append("#   ").append(id).append("  ").append(gen.programNames().getOrDefault(id, "")).append('\n');
        }
        v.put("programList", pl.length() == 0 ? "#   -\n" : pl.toString());

        // ---- BPMN'ler
        for (Map.Entry<String, String> e : processes.entrySet()) {
            res.files.put(kjar + "src/main/resources/" + pkgPath + "/" + e.getKey() + ".bpmn", e.getValue());
        }
        if (!ark) {
            res.files.put(kjar + "src/main/resources/" + pkgPath + "/AvrasyaService.wid", Templates.render("AvrasyaService.wid.tpl", v));
        }
        res.files.put(kjar + "src/main/resources/META-INF/kmodule.xml", Templates.render("kmodule.xml.tpl", v));
        res.files.put(kjar + "src/main/resources/META-INF/kie-deployment-descriptor.xml",
                Templates.render("kie-deployment-descriptor.xml.tpl", v));
        // ---- kjar Java
        res.files.put(kjar + "src/main/java/" + pkgPath + "/model/AvrasyaContainer.java", Templates.render("AvrasyaContainer.java.tpl", v));
        res.files.put(kjar + "src/main/java/" + pkgPath + "/surec/Surec.java", Templates.render("Surec.java.tpl", v));
        if (ark) {
            // Servis cagrisi, surec motoru ve REST uclari ark-bpm-springboot'tan gelir: KIE kodu uretilmez.
            v.put("processApplicationClass", opt.processApplicationClass.trim());
            v.put("baseProcessApplicationClass", opt.baseProcessApplicationClass.trim());
            v.put("processApplicationSimple", simpleName(opt.processApplicationClass));
            v.put("baseProcessApplicationSimple", simpleName(opt.baseProcessApplicationClass));
            v.put("scanPackages", scanPackages(opt.scanPackages, v.get("pkg")));
            res.files.put(svc + "src/main/java/" + pkgPath + "/service/" + className + "Application.java",
                    Templates.render("Application-ark.java.tpl", v));
            // application.properties / application.yaml uretilmez: ark-bpm jar'indaki ayni adli dosyalari golgeler.
            v.put("appName", opt.applicationName.isBlank() ? artifactId : opt.applicationName.trim());
            v.put("grpcEndpoints", grpcEndpoints(gen, opt));
            v.put("userGroups", userGroups(p, opt));
            v.put("kieServer", kieServer(opt, artifactId, v.get("appName")));
            v.put("grpcServer", GRPC_SERVER);
            res.files.put(svc + "src/main/resources/application-default.yaml", Templates.render("application-default.yaml.tpl", v));
            res.files.put(svc + "src/main/resources/application-local.yaml", localYaml(opt, v, res.warnings));
            res.files.put("vm.options", "-DENV=local\n");
            // -DENV=local -> 'local' profili (application-local.yaml); ark-bpm ENV'i kendisi isliyorsa da zararsizdir
            res.files.put(svc + "src/main/java/" + pkgPath + "/service/EnvProfileEnvironmentPostProcessor.java",
                    Templates.render("EnvProfileEnvironmentPostProcessor.java.tpl", v));
            res.files.put(svc + "src/main/resources/META-INF/spring.factories", "org.springframework.boot.env.EnvironmentPostProcessor=\\\n"
                    + v.get("pkg") + ".service.EnvProfileEnvironmentPostProcessor\n");
            res.files.put(".run/" + className + "Application.run.xml", Templates.render("run-config.xml.tpl", v));
            res.files.put(SERVICE_MAPPING, gen.serviceMapping().render(gen.programIds(), gen.programNames()));
            if (handlerExpr.isEmpty()) {
                res.warnings.add("Handler mvel ifadesi bos: '" + opt.effectiveTaskName() + "' handler'inin ark-bpm tarafindan kaydedildigini dogrulayin.");
            }
        } else {
            res.files.put(kjar + "src/main/java/" + pkgPath + "/handler/AvrasyaServiceWorkItemHandler.java",
                    Templates.render("AvrasyaServiceWorkItemHandler.java.tpl", v));
            res.files.put(kjar + "src/main/java/" + pkgPath + "/handler/AvrasyaServiceConfig.java",
                    Templates.render("AvrasyaServiceConfig.java.tpl", v));
            // ---- service
            res.files.put(svc + "src/main/java/" + pkgPath + "/service/" + className + "Application.java", Templates.render("Application.java.tpl", v));
            res.files.put(svc + "src/main/java/" + pkgPath + "/service/AvrasyaServiceEnvironmentPostProcessor.java",
                    Templates.render("AvrasyaServiceEnvironmentPostProcessor.java.tpl", v));
            res.files.put(svc + "src/main/java/" + pkgPath + "/service/SurecEntegrasyonController.java",
                    Templates.render("SurecEntegrasyonController.java.tpl", v));
            res.files.put(svc + "src/main/java/" + pkgPath + "/service/AvrasyaGeriDonusController.java",
                    Templates.render("AvrasyaGeriDonusController.java.tpl", v));
            res.files.put(svc + "src/main/resources/application.properties", Templates.render("application.properties.tpl", v));
            res.files.put(svc + "src/main/resources/META-INF/spring.factories", Templates.render("spring.factories.tpl", v));
        }
        // ---- pom'lar
        res.files.put("pom.xml", PomWriter.aggregator(opt, artifactId, p.name));
        // bagimliliklar uretilen kodun import'larindan cikarilir ("package ... does not exist" olmasin)
        java.util.Set<String> kjarImports = DependencyScanner.imports(res.files, kjar + "src/main/java/");
        res.files.put(kjar + "pom.xml", PomWriter.kjar(opt, artifactId, p.name, DependencyScanner.jacksonArtifacts(kjarImports)));
        for (String u : DependencyScanner.unknown(kjarImports, pkg)) {
            res.warnings.add("kjar kodu '" + u + "' import ediyor ama bu kutuphane icin pom'a bagimlilik eklenmedi; "
                    + "ark-bpm kjar-parent'inda yoksa 'kjarDependencies' ayarina ekleyin.");
        }
        java.util.Set<String> svcImports = DependencyScanner.imports(res.files, svc + "src/main/java/");
        for (String u : DependencyScanner.unknown(svcImports, pkg)) {
            res.warnings.add("service kodu '" + u + "' import ediyor ama bu kutuphane icin pom'a bagimlilik eklenmedi; "
                    + "ark-bpm-starter-parent'ta yoksa 'serviceDependencies' ayarina ekleyin.");
        }
        res.files.put(svc + "pom.xml", PomWriter.service(opt, artifactId, p.name));
        // IntelliJ: acilista pom.xml Maven projesi olarak ice alinir, proje JDK'si / dil seviyesi ayarlanir
        // (yoksa klasorler duz klasor kalir, calistirma ayari "module not specified" der)
        java.util.Map<String, String> iv = new java.util.HashMap<>();
        iv.put("javaRelease", opt.javaRelease.trim());
        iv.put("ideaJdkName", opt.ideaJdkName == null || opt.ideaJdkName.isBlank() ? opt.javaRelease.trim() : opt.ideaJdkName.trim());
        res.files.put(".idea/misc.xml", Templates.render("idea-misc.xml.tpl", iv));
        res.ideaJdkName = iv.get("ideaJdkName");
        res.javaRelease = opt.javaRelease.trim();
        res.ideaGroupModules = opt.ideaGroupModules;
        res.files.put(".gitignore", "target/\n*.iml\n.idea/*\n!.idea/misc.xml\ntransaction-logs/\nObjectStore/\n");

        res.info.add(p.name + ": " + processes.size() + " BPMN, " + gen.serviceTasks() + " otomatik (servis) aktivite, "
                + gen.humanTasks() + " insan gorevi, " + gen.programIds().size() + " ProgramID");
        res.files.put("CONVERSION_REPORT.md", Report.build(p, opt, res, gen, processes, root, keyPaths));
        Docs.Ctx dc = new Docs.Ctx();
        dc.p = p;
        dc.o = opt;
        dc.res = res;
        dc.gen = gen;
        dc.processes = processes;
        dc.pkg = pkg;
        dc.root = root;
        dc.slug = slug;
        dc.className = className;
        dc.keyPaths = keyPaths;
        res.files.put(DOCUMENTATION, Docs.build(dc));
        res.files.put(BUSINESS_DOCUMENTATION, BusinessDocs.file(p, opt, gen.serviceMapping(), root));
        return res;
    }

    // ------------------------------------------------------------------ yardimcilar

    private static final Pattern FIRST_SEGMENT = Pattern.compile("(?<![A-Za-z0-9_/])([A-Za-z][A-Za-z0-9_]*)/[A-Za-z0-9_]");

    /** Konteyner kok adi (orn. sExport_sALL): yollarda en cok gecen ilk parca. */
    static String detectContainerRoot(AvrasyaProcess p) {
        Map<String, Integer> count = new LinkedHashMap<>();
        List<String> texts = new ArrayList<>(p.attributes.values());
        collect(p.root, texts);
        for (String t : texts) {
            Matcher m = FIRST_SEGMENT.matcher(t);
            while (m.find()) {
                count.merge(m.group(1), 1, Integer::sum);
            }
        }
        String best = "";
        int bestN = 0;
        for (Map.Entry<String, Integer> e : count.entrySet()) {
            boolean preferred = e.getKey().endsWith("_sALL") || e.getKey().endsWith("sALL");
            int n = e.getValue() + (preferred ? 1_000_000 : 0);
            if (n > bestN) {
                best = e.getKey();
                bestN = n;
            }
        }
        return best;
    }

    private static void collect(Scope s, List<String> out) {
        for (Act a : s.acts) {
            out.add(a.endCondition);
            out.add(a.wqFromContainer);
            for (Mapping m : a.maps) {
                out.add(m.srcNode);
                out.add(m.dstNode);
            }
            if (a.block != null) {
                collect(a.block, out);
            }
        }
        for (AvrasyaProcess.Conn c : s.conns) {
            out.add(c.condition);
        }
    }

    private static List<String> keyPaths(AvrasyaProcess p, String root) {
        List<String> res = new ArrayList<>();
        for (String k : new String[] {"RefBranchNum", "RefCustomerNum", "RefTrxType", "RefSequenceNum"}) {
            String ref = p.attributes.get(k);
            if (ref != null && !ref.isBlank()) {
                String r = ref.trim();
                if (!root.isEmpty() && r.startsWith(root + "/")) {
                    r = r.substring(root.length() + 1);
                }
                res.add(r.replace("\\", "\\\\").replace("\"", "\\\""));
            }
        }
        return res;
    }

    /** ark.bpm.grpc altinda her servis (endpoint) adi icin yerel baglanti ayari. */
    static String grpcEndpoints(BpmnGenerator gen, ConverterOptions o) {
        java.util.Set<String> eps = new java.util.TreeSet<>();
        for (String id : gen.programIds()) {
            String ep = gen.serviceMapping().get(id, "endpoint");
            if (!ep.isEmpty()) {
                eps.add(ep);
            }
        }
        if (eps.isEmpty()) {
            return "      {}";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("      # Servis adresleri (host / port) ortama gore duzenlenmeli\n");
        for (String ep : eps) {
            sb.append("      ").append(yamlKey(ep)).append(":\n")
                    .append("        host: ").append(o.grpcHost.trim()).append('\n')
                    .append("        port: ").append(o.grpcPort.trim()).append('\n')
                    .append("        secure: ").append(o.grpcSecure).append('\n');
        }
        return sb.toString().replaceAll("\n$", "");
    }

    /**
     * KIE Server (ark-bpm'in altindaki kie-server-spring-boot) ayarlari. Otomatik yapilandirma kosullari
     * ({@code ${kieserver.dmn.enabled} || ${kieserver.drools.enabled}} vb.) bu anahtarlar olmadan SpEL hatasi verir;
     * kjar, classpath'ten container olarak yuklenir (surec baslatilabilsin diye).
     */
    static String simpleName(String fqcn) {
        String t = fqcn.trim();
        return t.substring(t.lastIndexOf('.') + 1);
    }

    /** ark-bpm paketleri + projenin kok paketi (zaten kapsanmiyorsa). */
    static String scanPackages(String list, String pkg) {
        java.util.LinkedHashSet<String> s = new java.util.LinkedHashSet<>();
        for (String x : list.split(",")) {
            if (!x.isBlank()) {
                s.add(x.trim());
            }
        }
        if (s.stream().noneMatch(x -> pkg.equals(x) || pkg.startsWith(x + "."))) {
            s.add(pkg);
        }
        StringBuilder b = new StringBuilder();
        for (String x : s) {
            b.append(b.length() == 0 ? "" : ",\n").append("        \"").append(x).append('"');
        }
        return b.toString();
    }

    /**
     * ark-bpm gRPC sunucusu kendi grpc.health.v1.Health servisini kaydeder; grpc-spring-boot-starter'in
     * varsayilan saglik servisi de acik kalirsa "Found duplicate service implementation: grpc.health.v1.Health".
     */
    static final String GRPC_SERVER = "# gRPC sunucusu: saglik servisi ark-bpm'den gelir (ikincisi \"duplicate service implementation\" hatasi verir)\n"
            + "grpc:\n  server:\n    health-service-enabled: false\n";

    static String kieServer(ConverterOptions o, String artifactId, String appName) {
        String cid = o.containerId.isBlank() ? artifactId : o.containerId.trim();
        return "# KIE Server: surec motoru ve kjar container'i (container id: " + cid + ")\n"
                + "kieserver:\n"
                + "  serverId: " + appName + "\n"
                + "  serverName: " + appName + "\n"
                + "  location: http://localhost:${server.port:8080}/rest/server\n"
                + "  drools:\n    enabled: true\n"
                + "  dmn:\n    enabled: false\n"
                + "  jbpm:\n    enabled: true\n"
                + "  jbpmui:\n    enabled: false\n"
                + "  casemgmt:\n    enabled: false\n"
                + "  optaplanner:\n    enabled: false\n"
                + "  prometheus:\n    enabled: false\n"
                + "  swagger:\n    enabled: false\n"
                + "  # kjar uygulamanin classpath'inde (service pom bagimliligi); Maven reposundan cekilmez\n"
                + "  classPathContainer: true\n"
                + "  deployments:\n"
                + "    - containerId: " + cid + "\n"
                + "      alias: " + cid + "\n"
                + "      groupId: " + o.groupId + "\n"
                + "      artifactId: " + artifactId + "-kjar\n"
                + "      version: " + o.version + "\n";
    }

    /** Yerel kullanicilara: surecin kuyruk gruplari + ark-bpm gorev yetkileri. */
    static String userGroups(AvrasyaProcess p, ConverterOptions o) {
        java.util.Set<String> groups = new java.util.LinkedHashSet<>();
        collectQueues(p.root, o, groups);
        for (String r : o.localUserRights.split(",")) {
            if (!r.isBlank()) {
                groups.add(r.trim());
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String u : o.localUsers.split(",")) {
            if (!u.isBlank()) {
                sb.append("        ").append(yamlKey(u.trim())).append(": ").append(String.join(", ", groups)).append('\n');
            }
        }
        return sb.length() == 0 ? "        {}" : sb.toString().replaceAll("\n$", "");
    }

    private static void collectQueues(AvrasyaProcess.Scope s, ConverterOptions o, java.util.Set<String> out) {
        for (AvrasyaProcess.Act a : s.acts) {
            if (a.block != null) {
                collectQueues(a.block, o, out);
            } else if (!a.isStart() && !a.isEnd()) {
                if ("S".equalsIgnoreCase(a.wqOption) && !a.wqId.isBlank()) {
                    out.add("WQ_" + a.wqId.trim());
                } else if (!"C".equalsIgnoreCase(a.wqOption)) {
                    out.add(a.isManual() ? o.defaultGroup : o.errorGroup);
                }
            }
        }
    }

    private static String yamlKey(String k) {
        return k.matches("[A-Za-z0-9_-]+") ? k : "\"[" + k.replace("\"", "") + "]\"";
    }

    /** application-local.yaml: ayarlardaki sablon dosyasi verildiyse o, yoksa yerlesik sablon. */
    private static String localYaml(ConverterOptions o, Map<String, String> v, List<String> warnings) {
        String f = o.localYamlFile == null ? "" : o.localYamlFile.trim();
        if (f.isEmpty()) {
            return Templates.render("application-local.yaml.tpl", v);
        }
        String text;
        try {
            text = java.nio.file.Files.readString(java.nio.file.Paths.get(f), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException | RuntimeException e) {
            warnings.add("Yerel YAML sablonu okunamadi (" + f + "): " + e.getMessage() + " - yerlesik sablon kullanildi.");
            return Templates.render("application-local.yaml.tpl", v);
        }
        if (!java.util.regex.Pattern.compile("(?m)^spring:").matcher(text).find()) {
            // ark-bpm'in yerel H2 adresi ${spring.application.name} ister
            text = "spring:\n  application:\n    name: " + v.get("appName") + "\n\n" + text;
        } else if (!java.util.regex.Pattern.compile("(?m)^  application:\\s*$\\n\\s+name:").matcher(text).find()) {
            warnings.add("Yerel YAML sablonunda 'spring.application.name' yok gibi: ark-bpm yerel H2 adresi icin gereklidir "
                    + "(spring: / application: / name: " + v.get("appName") + ").");
        }
        if (!java.util.regex.Pattern.compile("(?m)^kieserver:").matcher(text).find()) {
            // KIE Server otomatik yapilandirmasi bu anahtarlar olmadan acilmaz; kjar container'i da burada
            text = text + (text.endsWith("\n") ? "" : "\n") + "\n" + v.get("kieServer");
        }
        if (!java.util.regex.Pattern.compile("(?m)^grpc:").matcher(text).find()) {
            text = text + (text.endsWith("\n") ? "" : "\n") + "\n" + GRPC_SERVER;
        }
        return text;
    }

    private static String workItemHandlers(String name, String handlerExpr, BpmnGenerator gen) {
        String ids = gen.programIds().isEmpty() ? "-" : String.join(", ", gen.programIds());
        if (handlerExpr.isEmpty()) {
            return "  <!-- '" + name + "' work item handler'i ark-bpm tarafindan kaydedilir (ProgramID: " + ids + ") -->\n"
                    + "  <work-item-handlers/>\n";
        }
        return "  <work-item-handlers>\n"
                + "    <!-- Avrasya otomatik aktiviteleri (ProgramID: " + ids + ") -->\n"
                + "    <work-item-handler>\n"
                + "      <resolver>mvel</resolver>\n"
                + "      <identifier>" + Names.xmlEscape(handlerExpr) + "</identifier>\n"
                + "      <parameters/>\n"
                + "      <name>" + Names.xmlEscape(name) + "</name>\n"
                + "    </work-item-handler>\n"
                + "  </work-item-handlers>\n";
    }

    private static String programProps(BpmnGenerator gen) {
        StringBuilder sb = new StringBuilder();
        for (String id : gen.programIds()) {
            sb.append("# ").append(gen.programNames().getOrDefault(id, "")).append('\n');
            sb.append("#avrasya.service.program.").append(id).append(".url=http://servis-adresi/").append(id).append('\n');
            sb.append("#avrasya.service.program.").append(id).append(".mode=sync\n");
        }
        return sb.toString();
    }

    /** Siniftan yuklenen kaynak dosyasi okuyucu. */
    static final class Templates {
        private Templates() {
        }

        static String render(String name, Map<String, String> vars) {
            String t = read("/templates/" + name);
            for (Map.Entry<String, String> e : vars.entrySet()) {
                t = t.replace("@@" + e.getKey() + "@@", e.getValue());
            }
            if (t.contains("@@")) {
                int i = t.indexOf("@@");
                throw new IllegalStateException("Sablonda cozulmemis yer tutucu: " + name + " -> "
                        + t.substring(i, Math.min(t.length(), i + 30)).replace('\n', ' '));
            }
            return t;
        }

        private static String read(String path) {
            try (InputStream in = Converter.class.getResourceAsStream(path)) {
                if (in == null) {
                    throw new IllegalStateException("Sablon bulunamadi: " + path);
                }
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
