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
    /**
     * ark modunda kjar'a {@code provided} olarak eklenen jackson-annotations surumu (AvrasyaContainer icin).
     * Bos: eklenmez (kjar-parent saglamali).
     */
    public String kjarJacksonVersion = "2.15.0";
    /**
     * true: service pom'unda parent'tan gelen git-commit-id-maven-plugin yalnizca proje git deposunda ve en az
     * bir commit varken calisir; aksi halde atlanir (git deposu / commit yokken build kirilmaz).
     */
    public boolean gitCommitIdLenient = true;

    // ---- yerel calistirma (ark modu, 'local' profili)
    /** spring.application.name; bos ise artifactId. ark-bpm yerel H2 adresi bu adi kullanir. */
    public String applicationName = "";
    /** application-local.yaml'da yetki verilen yerel kullanicilar (virgulle). */
    public String localUsers = "local-user";
    /** Yerel kullanicilara surecin kuyruk gruplarina ek verilen ark-bpm gorev yetkileri (virgulle). */
    public String localUserRights = DEFAULT_LOCAL_RIGHTS;
    public static final String DEFAULT_LOCAL_RIGHTS = "BPMA-TASK-CLAIM,BPMA-TASK-RELEASE,BPMA-TASK-CANCEL,BPMA-TASK-FORWARD,"
            + "BPMA-TASK-START,BPMA-TASK-COMPLETE,BPMA-TASK-STOP,BPMA-TASK-SUSPEND,BPMA-TASK-RESUME,BPMA-TASK-FAIL";
    /** ark.bpm.grpc.<endpoint> baglanti ayarlari (her iki profil). */
    public String grpcHost = "localhost";
    public String grpcPort = "443";
    public boolean grpcSecure = true;
    /** Verilirse application-local.yaml bu dosyadan kopyalanir (orn. calisan bir projenin application-local.yaml'i). */
    public String localYamlFile = "";
    /** KIE Server container id (surec baslatma URL'lerinde kullanilir); bos ise artifactId. */
    public String containerId = "";
    /** ark-bpm surec uygulamasi: ana sinifin anotasyonu, arayuzu ve taranacak paketler (virgullu; projenin paketi eklenir). */
    public String processApplicationClass = "com.garantibbva.processarchitecture.springboot.app.ProcessApplication";
    public String baseProcessApplicationClass = "com.garantibbva.processarchitecture.springboot.app.BaseProcessApplication";
    public String scanPackages = "com.garantibbva.processarchitecture, com.garantibbva.processarchitecture.springboot";

    // ---- servis cagrisi: ark-bpm work item handler'lari (com.garanti.ark.process.kie.workitemhandler)
    /** GRPC, GRPC_ASYNC ya da REST: hazir ayar (arayuzde secilir; ad ve mvel ifadesini doldurur). */
    public String serviceHandler = "GRPC";
    /** BPMN servis gorevinin drools:taskName degeri = handler'in @Wid name degeri. */
    public String serviceTaskName = "grpc";
    /** kie-deployment-descriptor'a yazilan mvel ifadesi. Bos: kaydi ark-bpm yapar, descriptor'a yazilmaz. */
    public String serviceHandlerExpr = "new com.garanti.ark.process.kie.workitemhandler.GrpcWorkitemhandler(classLoader)";
    /**
     * Handler parametre sabitlerinin (InputParameters / OutputParameters) gercek adlari.
     * Ark-bpm'deki sabit degerleriyle ayni olmali.
     */
    public String serviceParamNames = DEFAULT_PARAM_NAMES;
    public static final String DEFAULT_PARAM_NAMES = "ENDPOINT_NAME=EndpointName,GRPC_SERVICE_CLASS=GrpcServiceClass,METHOD=Method,"
            + "REQUEST_CLASS=RequestClass,RESPONSE_CLASS=ResponseClass,CONTENT_DATA=ContentData,"
            + "RESULT=Result,STATUS=Status,STATUS_MSG=StatusMsg";
    /** Her servis gorevine eklenecek sabit parametreler: "Ad=deger;Ad2=deger2". */
    public String serviceExtraParams = "";
    /** Basarili sayilan Status degerleri (virgullu, buyuk/kucuk harf duyarsiz). Bos Status da basarili sayilir. */
    public String successStatuses = "OK,SUCCESS,0,200";
    /** ProgramID eslesme dosyasi (properties: {@code <ProgramID>.endpoint=...}); bos olabilir. */
    public String programMappingFile = "";
    /** Eslesme dosyasinda olmayan ProgramID'ler icin varsayilanlar; {programId} yer tutucusu kullanilabilir. */
    public String defaultEndpoint = "avrasya";
    public String defaultGrpcServiceClass = "";
    public String defaultMethod = "";
    public String defaultRequestClass = "";
    public String defaultResponseClass = "";

    /** Hazir handler ayarlari: {tip, taskName, mvel}. REST degerleri dogrulanmadi. */
    public static final String[][] HANDLER_PRESETS = {
        {"GRPC", "grpc", "new com.garanti.ark.process.kie.workitemhandler.GrpcWorkitemhandler(classLoader)"},
        {"GRPC_ASYNC", "asyncGrpc", "new com.garanti.ark.process.kie.workitemhandler.GrpcAsyncWorkitemhandler()"},
        {"REST", "rest", "new com.garanti.ark.process.kie.workitemhandler.RestWorkitemhandler()"},
    };

    /** Secilen hazir ayari uygular (bilinmeyen tipte bir sey yapmaz). */
    public void applyHandlerPreset(String type) {
        for (String[] p : HANDLER_PRESETS) {
            if (p[0].equals(type)) {
                serviceHandler = p[0];
                serviceTaskName = p[1];
                serviceHandlerExpr = p[2];
            }
        }
    }

    /** BPMN'e yazilacak taskName: ark modunda ark-bpm handler'i, dogrudan modda uretilen AvrasyaService. */
    public String effectiveTaskName() {
        return useArkBpm ? serviceTaskName.trim() : "AvrasyaService";
    }

    /** Handler parametresinin gercek adi (sabit adi bilinmiyorsa sabitin kendisi). */
    public String param(String constant) {
        java.util.Map<String, String> m = ServiceMapping.paramNames(DEFAULT_PARAM_NAMES);
        m.putAll(ServiceMapping.paramNames(serviceParamNames));
        return m.getOrDefault(constant, constant);
    }

    // ---- dogrudan KIE modu (useArkBpm=false)
    public String kieVersion = "7.74.1.Final";

    // ---- calisma zamani
    public String defaultGroup = "WQ_GENEL";
    public String errorGroup = "WQ_HATA";
    public String javaRelease = "21";
    /**
     * IntelliJ proje JDK'si: SDK adi ya da surumu (or. "21.0.5"). Proje yazilirken IntelliJ'in jdk.table.xml'inde bu
     * surumdeki SDK aranir ve onun adi .idea/misc.xml'e yazilir; bulunamazsa bu deger oldugu gibi yazilir.
     */
    public String ideaJdkName = "21.0.5";
    /** IntelliJ Maven penceresinde kjar ve service kok projenin altinda gruplansin ("Group Modules"). */
    public boolean ideaGroupModules = true;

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
        p.setProperty("kjarJacksonVersion", kjarJacksonVersion);
        p.setProperty("gitCommitIdLenient", String.valueOf(gitCommitIdLenient));
        p.setProperty("applicationName", applicationName);
        p.setProperty("localUsers", localUsers);
        p.setProperty("localUserRights", localUserRights);
        p.setProperty("grpcHost", grpcHost);
        p.setProperty("grpcPort", grpcPort);
        p.setProperty("grpcSecure", String.valueOf(grpcSecure));
        p.setProperty("localYamlFile", localYamlFile);
        p.setProperty("containerId", containerId);
        p.setProperty("processApplicationClass", processApplicationClass);
        p.setProperty("baseProcessApplicationClass", baseProcessApplicationClass);
        p.setProperty("scanPackages", scanPackages);
        p.setProperty("serviceHandler", serviceHandler);
        p.setProperty("serviceTaskName", serviceTaskName);
        p.setProperty("serviceHandlerExpr", serviceHandlerExpr);
        p.setProperty("serviceParamNames", serviceParamNames);
        p.setProperty("serviceExtraParams", serviceExtraParams);
        p.setProperty("successStatuses", successStatuses);
        p.setProperty("programMappingFile", programMappingFile);
        p.setProperty("defaultEndpoint", defaultEndpoint);
        p.setProperty("defaultGrpcServiceClass", defaultGrpcServiceClass);
        p.setProperty("defaultMethod", defaultMethod);
        p.setProperty("defaultRequestClass", defaultRequestClass);
        p.setProperty("defaultResponseClass", defaultResponseClass);
        p.setProperty("kieVersion", kieVersion);
        p.setProperty("defaultGroup", defaultGroup);
        p.setProperty("errorGroup", errorGroup);
        p.setProperty("javaRelease", javaRelease);
        p.setProperty("ideaJdkName", ideaJdkName);
        p.setProperty("ideaGroupModules", String.valueOf(ideaGroupModules));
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
        o.kjarJacksonVersion = p.getProperty("kjarJacksonVersion", o.kjarJacksonVersion);
        o.gitCommitIdLenient = Boolean.parseBoolean(p.getProperty("gitCommitIdLenient", String.valueOf(o.gitCommitIdLenient)));
        o.applicationName = p.getProperty("applicationName", o.applicationName);
        o.localUsers = p.getProperty("localUsers", o.localUsers);
        o.localUserRights = p.getProperty("localUserRights", o.localUserRights);
        o.grpcHost = p.getProperty("grpcHost", o.grpcHost);
        o.grpcPort = p.getProperty("grpcPort", o.grpcPort);
        o.grpcSecure = Boolean.parseBoolean(p.getProperty("grpcSecure", String.valueOf(o.grpcSecure)));
        o.localYamlFile = p.getProperty("localYamlFile", o.localYamlFile);
        o.containerId = p.getProperty("containerId", o.containerId);
        o.processApplicationClass = p.getProperty("processApplicationClass", o.processApplicationClass);
        o.baseProcessApplicationClass = p.getProperty("baseProcessApplicationClass", o.baseProcessApplicationClass);
        o.scanPackages = p.getProperty("scanPackages", o.scanPackages);
        o.serviceHandler = p.getProperty("serviceHandler", o.serviceHandler);
        o.serviceTaskName = p.getProperty("serviceTaskName", o.serviceTaskName);
        o.serviceHandlerExpr = p.getProperty("serviceHandlerExpr", o.serviceHandlerExpr);
        o.serviceParamNames = p.getProperty("serviceParamNames", o.serviceParamNames);
        o.serviceExtraParams = p.getProperty("serviceExtraParams", o.serviceExtraParams);
        o.successStatuses = p.getProperty("successStatuses", o.successStatuses);
        o.programMappingFile = p.getProperty("programMappingFile", o.programMappingFile);
        o.defaultEndpoint = p.getProperty("defaultEndpoint", o.defaultEndpoint);
        o.defaultGrpcServiceClass = p.getProperty("defaultGrpcServiceClass", o.defaultGrpcServiceClass);
        o.defaultMethod = p.getProperty("defaultMethod", o.defaultMethod);
        o.defaultRequestClass = p.getProperty("defaultRequestClass", o.defaultRequestClass);
        o.defaultResponseClass = p.getProperty("defaultResponseClass", o.defaultResponseClass);
        o.kieVersion = p.getProperty("kieVersion", o.kieVersion);
        o.defaultGroup = p.getProperty("defaultGroup", o.defaultGroup);
        o.errorGroup = p.getProperty("errorGroup", o.errorGroup);
        o.javaRelease = p.getProperty("javaRelease", o.javaRelease);
        o.ideaJdkName = p.getProperty("ideaJdkName", o.ideaJdkName);
        o.ideaGroupModules = Boolean.parseBoolean(p.getProperty("ideaGroupModules", String.valueOf(o.ideaGroupModules)));
        return o;
    }

    public ConverterOptions copy() {
        ConverterOptions o = new ConverterOptions();
        o.groupId = groupId; o.artifactId = artifactId; o.version = version; o.basePackage = basePackage;
        o.useArkBpm = useArkBpm;
        o.kjarParentGroupId = kjarParentGroupId; o.kjarParentArtifactId = kjarParentArtifactId; o.kjarParentVersion = kjarParentVersion;
        o.serviceParentGroupId = serviceParentGroupId; o.serviceParentArtifactId = serviceParentArtifactId; o.serviceParentVersion = serviceParentVersion;
        o.serviceDependencies = serviceDependencies; o.kjarDependencies = kjarDependencies; o.kjarJacksonVersion = kjarJacksonVersion; o.gitCommitIdLenient = gitCommitIdLenient;
        o.applicationName = applicationName; o.localUsers = localUsers; o.localUserRights = localUserRights;
        o.grpcHost = grpcHost; o.grpcPort = grpcPort; o.grpcSecure = grpcSecure; o.localYamlFile = localYamlFile; o.containerId = containerId; o.ideaJdkName = ideaJdkName; o.ideaGroupModules = ideaGroupModules;
        o.processApplicationClass = processApplicationClass; o.baseProcessApplicationClass = baseProcessApplicationClass;
        o.scanPackages = scanPackages;
        o.serviceHandler = serviceHandler; o.serviceTaskName = serviceTaskName; o.serviceHandlerExpr = serviceHandlerExpr; o.serviceParamNames = serviceParamNames; o.serviceExtraParams = serviceExtraParams; o.successStatuses = successStatuses; o.programMappingFile = programMappingFile; o.defaultEndpoint = defaultEndpoint; o.defaultGrpcServiceClass = defaultGrpcServiceClass; o.defaultMethod = defaultMethod; o.defaultRequestClass = defaultRequestClass; o.defaultResponseClass = defaultResponseClass;
        o.kieVersion = kieVersion; o.defaultGroup = defaultGroup; o.errorGroup = errorGroup; o.javaRelease = javaRelease;
        return o;
    }
}
