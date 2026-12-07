package com.garantibbva.processarchitecture.converter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Uretilecek projenin ayarlari. Alanlar bos birakilirsa surec adindan turetilir.
 *
 * <p><b>ark-bpm baglantisi.</b> Uretilen kjar ve service pom'lari {@code org.kie} / jBPM'e dogrudan
 * degil, ark-bpm deposundaki parent / BOM'a baglanir ({@link #kjarParent*}, {@link #serviceParent*}).
 * Gercek artifact koordinatlarini ark-bpm'in pom.xml dosyalarindan teyit edip burada verin.
 */
public final class ConverterOptions {

    // ---- uretilen proje kimligi
    public String groupId = "com.garantibbva.processarchitecture";
    /** Bos ise surec adindan (kebab-case). */
    public String artifactId = "";
    public String version = "1.0.0-SNAPSHOT";
    /** Bos ise {@code <groupId>.<surecadi-kucuk-harf>}. */
    public String basePackage = "";

    // ---- ark-bpm baglantisi
    /** true: pom'lar ark-bpm parent'larina baglanir. false: dogrudan KIE (yalnizca deneme / dogrulama icin). */
    public boolean useArkBpm = true;
    /** kjar modulunun parent'i (ark-bpm deposundaki kjar-parent). */
    public String kjarParentGroupId = "com.garantibbva.processarchitecture.springboot";
    public String kjarParentArtifactId = "kjar-parent";
    public String kjarParentVersion = "2.12.0-alpha.12";
    /** service modulunun parent'i (ark-bpm-starter-parent). */
    public String serviceParentGroupId = "com.garantibbva.processarchitecture.springboot";
    public String serviceParentArtifactId = "ark-bpm-starter-parent";
    public String serviceParentVersion = "2.12.0-alpha.12";
    /**
     * service modulune ek ark-bpm kutuphaneleri: "artifactId" ya da "groupId:artifactId" (virgulle).
     * Bos: tum kutuphaneler ark-bpm-starter-parent'tan gelir.
     */
    public String serviceDependencies = "";
    /** kjar'a eklenecek ark-bpm kutuphaneleri (orn. kjar-common). Bos olabilir. */
    public String kjarDependencies = "";

    // ---- servis cagrisi: ark-bpm-springboot-wih-rest / -wih-grpc work item handler'lari
    /** REST, GRPC ya da GRPC_ASYNC: hazir ayar (arayuzde secilir; ad ve sinifi doldurur). */
    public String serviceHandler = "REST";
    /** BPMN servis gorevinin drools:taskName degeri = ark-bpm handler'inin kayitli adi. */
    public String serviceTaskName = "Rest";
    /** Handler sinifi (kie-deployment-descriptor'a mvel ile yazilir). Bos: kaydi ark-bpm yapar, descriptor'a yazilmaz. */
    public String serviceHandlerClass = "com.garantibbva.processarchitecture.springboot.wih.rest.RestWorkitemhandler";
    /** Handler'a giden konteyner parametresinin / donen sonucun adi. */
    public String serviceDataParam = "Data";
    /** Handler'in teknik hata mesajini dondurdugu sonuc parametresi. */
    public String serviceErrorResult = "ServiceError";

    /** Hazir handler ayarlari: {tip, taskName, sinif}. */
    public static final String[][] HANDLER_PRESETS = {
        {"REST", "Rest", "com.garantibbva.processarchitecture.springboot.wih.rest.RestWorkitemhandler"},
        {"GRPC", "Grpc", "com.garantibbva.processarchitecture.springboot.wih.grpc.GrpcWorkitemhandler"},
        {"GRPC_ASYNC", "GrpcAsync", "com.garantibbva.processarchitecture.springboot.wih.grpc.GrpcAsyncWorkitemhandler"},
    };

    /** Secilen hazir ayari uygular (bilinmeyen tipte bir sey yapmaz). */
    public void applyHandlerPreset(String type) {
        for (String[] p : HANDLER_PRESETS) {
            if (p[0].equals(type)) {
                serviceHandler = p[0];
                serviceTaskName = p[1];
                serviceHandlerClass = p[2];
            }
        }
    }

    /** BPMN'e yazilacak taskName: ark modunda ark-bpm handler'i, dogrudan modda uretilen AvrasyaService. */
    public String effectiveTaskName() {
        return useArkBpm ? serviceTaskName.trim() : "AvrasyaService";
    }

    public String effectiveDataParam() {
        return useArkBpm && !serviceDataParam.isBlank() ? serviceDataParam.trim() : "Data";
    }

    public String effectiveErrorResult() {
        return useArkBpm && !serviceErrorResult.isBlank() ? serviceErrorResult.trim() : "ServiceError";
    }

    // ---- dogrudan KIE modu (useArkBpm=false)
    public String kieVersion = "7.74.1.Final";

    // ---- calisma zamani
    public String defaultGroup = "WQ_GENEL";
    public String errorGroup = "WQ_HATA";
    public String javaRelease = "21";

    /** Ayarlari ~/.uniQue-bpm-converter.properties gibi bir dosyaya yazar/okur (masaustu & IntelliJ). */
    public void save(OutputStream out) throws IOException {
        Properties p = new Properties();
        p.setProperty("groupId", groupId);
        p.setProperty("artifactId", artifactId);
        p.setProperty("version", version);
        p.setProperty("basePackage", basePackage);
        p.setProperty("useArkBpm", String.valueOf(useArkBpm));
        p.setProperty("kjarParentGroupId", kjarParentGroupId);
        p.setProperty("kjarParentArtifactId", kjarParentArtifactId);
        p.setProperty("kjarParentVersion", kjarParentVersion);
        p.setProperty("serviceParentGroupId", serviceParentGroupId);
        p.setProperty("serviceParentArtifactId", serviceParentArtifactId);
        p.setProperty("serviceParentVersion", serviceParentVersion);
        p.setProperty("serviceDependencies", serviceDependencies);
        p.setProperty("kjarDependencies", kjarDependencies);
        p.setProperty("serviceHandler", serviceHandler);
        p.setProperty("serviceTaskName", serviceTaskName);
        p.setProperty("serviceHandlerClass", serviceHandlerClass);
        p.setProperty("serviceDataParam", serviceDataParam);
        p.setProperty("serviceErrorResult", serviceErrorResult);
        p.setProperty("kieVersion", kieVersion);
        p.setProperty("defaultGroup", defaultGroup);
        p.setProperty("errorGroup", errorGroup);
        p.setProperty("javaRelease", javaRelease);
        p.store(new java.io.OutputStreamWriter(out, java.nio.charset.StandardCharsets.UTF_8), "uniQue-bpm-converter");
    }

    public static ConverterOptions load(Path file) {
        ConverterOptions o = new ConverterOptions();
        if (file == null || !Files.isRegularFile(file)) {
            return o;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file);
             java.io.Reader r = new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException e) {
            return o;
        }
        o.groupId = p.getProperty("groupId", o.groupId);
        o.artifactId = p.getProperty("artifactId", o.artifactId);
        o.version = p.getProperty("version", o.version);
        o.basePackage = p.getProperty("basePackage", o.basePackage);
        o.useArkBpm = Boolean.parseBoolean(p.getProperty("useArkBpm", String.valueOf(o.useArkBpm)));
        o.kjarParentGroupId = p.getProperty("kjarParentGroupId", o.kjarParentGroupId);
        o.kjarParentArtifactId = p.getProperty("kjarParentArtifactId", o.kjarParentArtifactId);
        o.kjarParentVersion = p.getProperty("kjarParentVersion", o.kjarParentVersion);
        o.serviceParentGroupId = p.getProperty("serviceParentGroupId", o.serviceParentGroupId);
        o.serviceParentArtifactId = p.getProperty("serviceParentArtifactId", o.serviceParentArtifactId);
        o.serviceParentVersion = p.getProperty("serviceParentVersion", o.serviceParentVersion);
        o.serviceDependencies = p.getProperty("serviceDependencies", o.serviceDependencies);
        o.kjarDependencies = p.getProperty("kjarDependencies", o.kjarDependencies);
        o.serviceHandler = p.getProperty("serviceHandler", o.serviceHandler);
        o.serviceTaskName = p.getProperty("serviceTaskName", o.serviceTaskName);
        o.serviceHandlerClass = p.getProperty("serviceHandlerClass", o.serviceHandlerClass);
        o.serviceDataParam = p.getProperty("serviceDataParam", o.serviceDataParam);
        o.serviceErrorResult = p.getProperty("serviceErrorResult", o.serviceErrorResult);
        o.kieVersion = p.getProperty("kieVersion", o.kieVersion);
        o.defaultGroup = p.getProperty("defaultGroup", o.defaultGroup);
        o.errorGroup = p.getProperty("errorGroup", o.errorGroup);
        o.javaRelease = p.getProperty("javaRelease", o.javaRelease);
        return o;
    }

    public ConverterOptions copy() {
        ConverterOptions o = new ConverterOptions();
        o.groupId = groupId; o.artifactId = artifactId; o.version = version; o.basePackage = basePackage;
        o.useArkBpm = useArkBpm;
        o.kjarParentGroupId = kjarParentGroupId; o.kjarParentArtifactId = kjarParentArtifactId; o.kjarParentVersion = kjarParentVersion;
        o.serviceParentGroupId = serviceParentGroupId; o.serviceParentArtifactId = serviceParentArtifactId; o.serviceParentVersion = serviceParentVersion;
        o.serviceDependencies = serviceDependencies; o.kjarDependencies = kjarDependencies;
        o.serviceHandler = serviceHandler; o.serviceTaskName = serviceTaskName; o.serviceHandlerClass = serviceHandlerClass;
        o.serviceDataParam = serviceDataParam; o.serviceErrorResult = serviceErrorResult;
        o.kieVersion = kieVersion; o.defaultGroup = defaultGroup; o.errorGroup = errorGroup; o.javaRelease = javaRelease;
        return o;
    }
}
