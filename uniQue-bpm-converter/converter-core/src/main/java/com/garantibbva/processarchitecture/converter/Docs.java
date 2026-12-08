package com.garantibbva.processarchitecture.converter;

import com.garantibbva.processarchitecture.converter.gen.BpmnGenerator;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Act;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Conn;
import com.garantibbva.processarchitecture.converter.model.AvrasyaProcess.Scope;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Uretilen projenin dokumantasyonu ({@code README.md}): proje yapisi, Maven / ark-bpm baglantisi,
 * surec akislari, servis entegrasyonu (ProgramID'ler), REST uclari, kuyruk gruplari, ayarlar,
 * derleme / calistirma. Her donusumde projeyle birlikte uretilir.
 */
final class Docs {
    private Docs() {
    }

    static final class Ctx {
        AvrasyaProcess p;
        ConverterOptions o;
        ConversionResult res;
        BpmnGenerator gen;
        Map<String, String> processes;
        String pkg;
        String root;
        String slug;
        String className;
        List<String> keyPaths;
    }

    static String build(Ctx c) {
        StringBuilder md = new StringBuilder();
        String a = c.res.artifactId;
        boolean ark = c.o.useArkBpm;
        md.append("# ").append(c.p.name).append('\n');
        if (!c.p.description.isBlank()) {
            md.append("\n> ").append(c.p.description.replaceAll("\\s+", " ").trim()).append('\n');
        }
        md.append("\nAvrasya (Oracle Workflow) sureci **").append(c.p.name).append("** (ACLID ").append(c.p.aclId)
                .append(", CategoryID ").append(c.p.categoryId).append(") icin BAMOE 8 / jBPM projesi. ")
                .append("Bu dokuman `uniQue-bpm-converter` tarafindan uretildi; donusum ayrintilari ve uyarilar icin ")
                .append("[CONVERSION_REPORT.md](CONVERSION_REPORT.md).\n");

        // ------------------------------------------------------------------ icindekiler
        md.append("\n## Icindekiler\n\n");
        String[] toc = {"Ozet", "Is aciklamasi", "Proje yapisi", "Maven ve ark-bpm baglantisi", "Surecler ve akis", "Servis entegrasyonu",
            "REST uclari", "Kuyruk gruplari (yetkiler)", "Ayarlar", "Derleme ve calistirma", "Uyarilar"};
        for (int i = 0; i < toc.length; i++) {
            md.append(i + 1).append(". [").append(toc[i]).append("](#").append(anchor(toc[i])).append(")\n");
        }

        // ------------------------------------------------------------------ ozet
        md.append("\n## Ozet\n\n| | |\n|---|---|\n");
        row(md, "Ana surec", "`" + c.p.name + "`");
        row(md, "BPMN sayisi", String.valueOf(c.processes.size()) + " (ana surec + " + (c.processes.size() - 1) + " blok)");
        row(md, "Otomatik (servis) aktivite", String.valueOf(c.gen.serviceTasks()));
        row(md, "Insan gorevi", String.valueOf(c.gen.humanTasks()));
        row(md, "ProgramID", c.gen.programIds().isEmpty() ? "-" : String.join(", ", c.gen.programIds()));
        row(md, "Konteyner", "`" + (c.root.isEmpty() ? "?" : c.root) + "` (Avrasya konteyner " + c.p.containerId + ")");
        row(md, "Surec anahtari", c.keyPaths.isEmpty() ? "yok (process instance id ile izlenir)" : "`" + String.join(" : ", c.keyPaths) + "`");
        row(md, "Java", c.o.javaRelease);
        row(md, "Java paketi", "`" + c.pkg + "`");

        // ------------------------------------------------------------------ is aciklamasi
        md.append("\n## Is aciklamasi\n\nBu akisin is (business) tarafindan ne yaptigi; ayri dosya olarak da ")
                .append("[").append(Converter.BUSINESS_DOCUMENTATION).append("](").append(Converter.BUSINESS_DOCUMENTATION).append(").\n");
        BusinessDocs.section(md, c.p, c.o, c.gen.serviceMapping(), c.root);

        // ------------------------------------------------------------------ yapi
        String pp = c.pkg.replace('.', '/');
        md.append("\n## Proje yapisi\n\n```\n");
        md.append(a).append("/\n");
        md.append("├── pom.xml                                   aggregator (").append(a).append("-kjar, ").append(a).append("-service)\n");
        md.append("├── README.md                                 bu dokuman\n");
        md.append("├── IS_ACIKLAMASI.md                          is aciklamasi: surec ne yapar, adim adim akis\n");
        md.append("├── CONVERSION_REPORT.md                      donusum raporu, uyarilar\n");
        md.append("├── ").append(a).append("-kjar/                    BPM surecleri (packaging kjar)\n");
        md.append("│   └── src/main/\n");
        md.append("│       ├── resources/").append(pp).append("/\n");
        for (String id : c.processes.keySet()) {
            md.append("│       │   ├── ").append(id).append(".bpmn\n");
        }
        md.append("│       │   └── ").append(Names.pascal(c.o.effectiveTaskName())).append(".wid  servis gorevi tanimi (").append(c.o.effectiveTaskName()).append(")\n");
        md.append("│       ├── resources/META-INF/              kmodule.xml, kie-deployment-descriptor.xml\n");
        md.append("│       └── java/").append(pp).append("/\n");
        md.append("│           ├── model/AvrasyaContainer.java  surec konteyneri (").append(c.root).append(")\n");
        if (!ark) {
            md.append("│           ├── surec/Surec.java             kosul / esleme yardimcilari\n");
        }
        if (ark) {
            md.append("│           └── surec/Surec.java             kosul / esleme yardimcilari (KIE import'u yok)\n");
            md.append("└── ").append(a).append("-service/                 calisma zamani (ark-bpm-starter)\n");
            md.append("    └── src/main/\n");
            md.append("        ├── java/").append(pp).append("/service/").append(c.className).append("Application.java  @ProcessApplication + BaseProcessApplication\n");
            md.append("        └── resources/application-default.yaml, application-local.yaml (H2, Kafka kapali)\n");
            md.append("vm.options                                    -DENV=local\n");
            md.append(".run/").append(c.className).append("Application.run.xml   IntelliJ calistirma / debug ayari (local profil)\n");
        } else {
            md.append("│           └── handler/                     AvrasyaServiceWorkItemHandler, AvrasyaServiceConfig\n");
            md.append("└── ").append(a).append("-service/                 calisma zamani (Spring Boot)\n");
            md.append("    └── src/main/\n");
            md.append("        ├── java/").append(pp).append("/service/\n");
            md.append("        │   ├── ").append(c.className).append("Application.java\n");
            md.append("        │   ├── SurecEntegrasyonController.java   /api/").append(c.slug).append("/...\n");
            md.append("        │   ├── AvrasyaGeriDonusController.java   /api/avrasya/geri-donus/...\n");
            md.append("        │   └── AvrasyaServiceEnvironmentPostProcessor.java\n");
            md.append("        └── resources/                         application.properties, META-INF/spring.factories\n");
        }
        md.append("```\n");

        // ------------------------------------------------------------------ maven
        md.append("\n## Maven ve ark-bpm baglantisi\n\n");
        md.append("| Modul | Koordinat | Parent |\n|---|---|---|\n");
        String kp = c.o.useArkBpm ? "`" + c.o.kjarParentGroupId + ":" + c.o.kjarParentArtifactId + ":" + c.o.kjarParentVersion + "`" : "- (dogrudan KIE " + c.o.kieVersion + ")";
        String sp = c.o.useArkBpm ? "`" + c.o.serviceParentGroupId + ":" + c.o.serviceParentArtifactId + ":" + c.o.serviceParentVersion + "`" : "- (dogrudan KIE " + c.o.kieVersion + ")";
        md.append("| kjar | `").append(c.o.groupId).append(':').append(a).append("-kjar:").append(c.o.version).append("` | ").append(kp).append(" |\n");
        md.append("| service | `").append(c.o.groupId).append(':').append(a).append("-service:").append(c.o.version).append("` | ").append(sp).append(" |\n\n");
        if (c.o.useArkBpm) {
            md.append("Projede **KIE / jBPM'e dogrudan hicbir bagimlilik ve `org.kie` / `org.jbpm` import'u yoktur**. Surec motoru, ")
                    .append("REST uclari, guvenlik, kjar paketlemesi (`kie-maven-plugin`) ve servis cagrilarini yapan work item handler'lar ")
                    .append("(`ark-bpm-springboot-wih-rest`, `ark-bpm-springboot-wih-grpc`) ark-bpm parent'larindan gelir. Surum yukseltmesi ")
                    .append("yalnizca parent surumu degistirilerek yapilir; eksik bir yetenek gerekirse ark-bpm'e eklenir.\n");
            if (!c.o.serviceDependencies.isBlank() || !c.o.kjarDependencies.isBlank()) {
                md.append("\nEk ark-bpm bagimliliklari: ");
                if (!c.o.kjarDependencies.isBlank()) {
                    md.append("kjar `").append(c.o.kjarDependencies).append("` ");
                }
                if (!c.o.serviceDependencies.isBlank()) {
                    md.append("service `").append(c.o.serviceDependencies).append('`');
                }
                md.append('\n');
            }
        } else {
            md.append("ark-bpm baglantisi **kapali**: pom'lar KIE ").append(c.o.kieVersion)
                    .append("'a dogrudan baglidir. Bu mod yalnizca deneme / dogrulama icindir.\n");
        }

        // ------------------------------------------------------------------ surecler
        md.append("\n## Surecler ve akis\n\n");
        md.append("Her Avrasya blogu ayri bir BPMN surecidir ve ust surecten **call activity** ile cagrilir; ")
                .append("konteyner (`container` degiskeni) alt surece gider ve geri doner.\n");
        processDocs(md, c, c.p.root, c.p.name);
        md.append("\n### Gorev turleri\n\n");
        md.append("- **Servis (otomatik)**: `").append(c.o.effectiveTaskName()).append("` gorevi ProgramID servisini cagirir. Servis hata dondururse ya da ")
                .append("bitis kosulu saglanmazsa is **Hata Kuyrugu** insan gorevine duser (aktivitenin kuyrugu). ")
                .append("Gorev `karar` ciktisiyla tamamlanir: `TEKRAR` (varsayilan, servis tekrar cagrilir) ya da `ATLA` (akis devam eder).\n");
        md.append("- **Insan gorevi**: kuyruk grubuna (`GroupId`) duser. Tamamlanirken konteyner (`Data`) guncellenir; ")
                .append("bitis kosulu saglanmazsa gorev yeniden acilir.\n");
        md.append("- **Blok**: call activity (ayri BPMN).\n");

        // ------------------------------------------------------------------ servisler
        md.append("\n## Servis entegrasyonu\n\n");
        if (c.gen.programIds().isEmpty()) {
            md.append("Bu surecte otomatik (servis) aktivite yok.\n");
        } else {
            if (ark) {
                ServiceMapping sm = c.gen.serviceMapping();
                String expr = c.o.serviceHandlerExpr.isBlank() ? "ark-bpm tarafindan kaydedilir" : "`" + c.o.serviceHandlerExpr.trim() + "`";
                md.append("Servis gorevleri ark-bpm'in work item handler'i ile calisir; bu projede handler kodu yoktur.\n\n");
                md.append("| | |\n|---|---|\n");
                row(md, "Handler tipi", c.o.serviceHandler);
                row(md, "taskName", "`" + c.o.effectiveTaskName() + "`");
                row(md, "Handler", expr);
                row(md, "Kayit", c.o.serviceHandlerExpr.isBlank() ? "ark-bpm (descriptor'da yok)" : "`kie-deployment-descriptor.xml` (mvel)");
                md.append("\nHer servis gorevinin parametreleri:\n\n| Yon | Ad | Deger |\n|---|---|---|\n");
                md.append("| girdi | `").append(c.o.param("ENDPOINT_NAME")).append("` | servis adi; host/port `ark.bpm.grpc.<ad>` (application-*.yaml) |\n");
                md.append("| girdi | `").append(c.o.param("GRPC_SERVICE_CLASS")).append("`, `").append(c.o.param("METHOD")).append("`, `")
                        .append(c.o.param("REQUEST_CLASS")).append("`, `").append(c.o.param("RESPONSE_CLASS")).append("` | ProgramID eslemesinden |\n");
                md.append("| girdi | `").append(c.o.param("CONTENT_DATA")).append("` | surec konteyneri (`container`) |\n");
                md.append("| girdi | `ProgramID`, `ActivityName` | Avrasya bilgisi (izleme) |\n");
                if (!c.o.serviceExtraParams.isBlank()) {
                    md.append("| girdi | sabit | `").append(esc(c.o.serviceExtraParams)).append("` |\n");
                }
                md.append("| cikti | `").append(c.o.param("RESULT")).append("` | yanit; konteynere birlestirilir (`Surec.sonucuYaz`) |\n");
                md.append("| cikti | `").append(c.o.param("STATUS")).append("`, `").append(c.o.param("STATUS_MSG"))
                        .append("` | `").append(c.o.successStatuses).append("` disindaki Status -> Hata Kuyrugu |\n\n");
                md.append("ProgramID eslemesi ([").append(Converter.SERVICE_MAPPING).append("](").append(Converter.SERVICE_MAPPING).append(")):\n\n");
                md.append("| ProgramID | Aktivite(ler) | Endpoint | Servis sinifi | Metot | Request | Response |\n|---|---|---|---|---|---|---|\n");
                for (String id : c.gen.programIds()) {
                    md.append("| ").append(id).append(" | ").append(esc(c.gen.programNames().getOrDefault(id, "")));
                    for (String k : ServiceMapping.KEYS) {
                        String val = sm.get(id, k);
                        md.append(" | ").append(val.isEmpty() ? (sm.required(k) ? "**eksik**" : "-") : "`" + esc(val) + "`");
                    }
                    md.append(" |\n");
                }
                md.append("\nEksik degerler icin `").append(Converter.SERVICE_MAPPING).append("` dosyasini doldurun, donusturucude ")
                        .append("*Servis eslesme dosyasi* olarak verin ve yeniden Convert edin.\n");
            } else {
                md.append("| ProgramID | Aktivite(ler) | Adres ayari |\n|---|---|---|\n");
                for (String id : c.gen.programIds()) {
                    md.append("| ").append(id).append(" | ").append(esc(c.gen.programNames().getOrDefault(id, ""))).append(" | `avrasya.service.program.")
                            .append(id).append(".url` (yoksa `avrasya.service.base-url`/").append(id).append(") |\n");
                }
                md.append("\nCagri sozlesmesi (`AvrasyaServiceWorkItemHandler`):\n\n```http\nPOST <adres>\nContent-Type: application/json\n")
                        .append("X-Correlation-Id: <processInstanceId>-<workItemId>\nAuthorization: <avrasya.service.auth-header>   (tanimliysa)\n\n")
                        .append("{\"programId\":\"").append(c.gen.programIds().iterator().next())
                        .append("\",\"activityName\":\"...\",\"processInstanceId\":1,\"workItemId\":7,\n")
                        .append(" \"callbackUrl\":\".../api/avrasya/geri-donus/1/7\",\"data\":{ ...konteyner... }}\n```\n\n");
                md.append("- **Senkron** (varsayilan): `2xx` yanit; govde `{\"data\":{...}}` ya da dogrudan konteyner. Donen konteyner surece yazilir.\n");
                md.append("- **Asenkron** (mainframe'e gidip geri donen programlar): `avrasya.service.program.<id>.mode=async` ya da servis `202` doner. ")
                        .append("Work item acik kalir; sonuc `callbackUrl`'e `{\"data\":{...}}` veya `{\"serviceError\":\"...\"}` olarak POST edilir.\n");
                md.append("- Handler istisna firlatmaz; teknik hata `ServiceError` olarak doner ve is Hata Kuyruguna duser.\n");
            }

            }
        // ------------------------------------------------------------------ REST
        String base = "/api/" + c.slug;
        String ref = c.keyPaths.isEmpty() ? "pid-1" : String.join(":", sampleKey(c.keyPaths));
        md.append("\n## REST uclari\n\n");
        if (ark) {
            md.append("Surec baslatma, durum sorgulama ve gorev tamamlama uclari ark-bpm-springboot tarafindan saglanir. ")
                    .append("Bu surec icin gereken bilgiler:\n\n| | |\n|---|---|\n");
            row(md, "Container (kjar)", "`" + c.o.groupId + ":" + a + "-kjar:" + c.o.version + "`");
            row(md, "Surec kimligi", "`" + c.p.name + "`");
            row(md, "Surec degiskeni", "`container` (`" + c.pkg + ".model.AvrasyaContainer`)");
            row(md, "Surec anahtari", c.keyPaths.isEmpty() ? "yok" : "`" + String.join(" : ", c.keyPaths) + "`");
            md.append("\nOrnek `container` degeri:\n\n```json\n").append(sampleJson(c.keyPaths)).append("\n```\n");
        } else {
            md.append("| Metot | Yol | Aciklama |\n|---|---|---|\n");
            md.append("| POST | `").append(base).append("/surecler` | Sureci baslatir. Govde: konteyner JSON |\n");
            md.append("| GET | `").append(base).append("/surecler/{ref}` | Durum, aktif gorevler (alt surecler dahil), konteyner |\n");
            md.append("| POST | `").append(base).append("/surecler/{ref}/gorevler/{gorevAdi}/tamamla` | Bekleyen gorevi tamamlar. Govde: `{\"values\":{\"yol\":\"deger\"}}` |\n");
            md.append("| POST | `/api/avrasya/geri-donus/{processInstanceId}/{workItemId}` | Mainframe / asenkron servis geri donusu |\n\n");
            md.append("`{ref}`: ").append(c.keyPaths.isEmpty() ? "`pid-<processInstanceId>`"
                    : "surec anahtari degerleri `:` ile (`" + String.join(" : ", c.keyPaths) + "`) ya da `pid-<processInstanceId>`").append(".\n\n");
            md.append("```bash\n# baslat\ncurl -u <kullanici>:<sifre> -H 'Content-Type: application/json' \\\n  -d '")
                    .append(sampleJson(c.keyPaths)).append("' \\\n  http://localhost:8090").append(base).append("/surecler\n\n");
            md.append("# durum\ncurl -u <kullanici>:<sifre> http://localhost:8090").append(base).append("/surecler/").append(ref).append("\n");
            String firstHuman = firstHuman(c.p.root);
            if (firstHuman != null) {
                md.append("\n# gorev tamamla\ncurl -u <kullanici>:<sifre> -H 'Content-Type: application/json' -d '{\"values\":{}}' \\\n  \"http://localhost:8090")
                        .append(base).append("/surecler/").append(ref).append("/gorevler/").append(firstHuman.replace(" ", "%20")).append("/tamamla\"\n");
            }
            md.append("```\n");

        }

        // ------------------------------------------------------------------ kuyruklar
        md.append("\n## Kuyruk gruplari (yetkiler)\n\n");
        md.append("jBPM, kullanicinin yetkilerini (authority) gorev gruplari olarak kullanir. Gorevleri gorecek kullanicilara ")
                .append("asagidaki gruplar kimlik saglayicida verilmelidir.\n\n");
        md.append("| Grup | Gorev(ler) |\n|---|---|\n");
        Map<String, TreeSet<String>> groups = new LinkedHashMap<>();
        collectGroups(c.p.root, c.o, groups);
        for (Map.Entry<String, TreeSet<String>> e : groups.entrySet()) {
            md.append("| ").append(esc(e.getKey())).append(" | ").append(esc(String.join(", ", e.getValue()))).append(" |\n");
        }
        if (!ark) {
            md.append("\nMainframe geri donus ucunu cagiran teknik kullaniciya `mainframe` (veya `admin`) yetkisi verilmelidir.\n");
        }

        // ------------------------------------------------------------------ ayarlar
        if (ark) {
            String appName = c.o.applicationName.isBlank() ? a : c.o.applicationName.trim();
            md.append("\n## Ayarlar\n\nSurec motoru, veritabani, guvenlik ve servis cagri ayarlari ark-bpm'dedir; projede yalnizca profil ")
                    .append("dosyalari vardir (`application.properties` bilerek uretilmez: ark-bpm jar'indaki ayni adli dosyayi golgeler).\n\n");
            md.append("| Dosya | Profil | Icerik |\n|---|---|---|\n");
            md.append("| `application-default.yaml` | varsayilan (sunucu, Oracle) | `spring.application.name=").append(appName)
                    .append("`, `ark.bpm.grpc` servis adresleri |\n");
            md.append("| `application-local.yaml` | `local` (H2) | `spring.application.name`, yetki kapali + yerel kullanici gruplari, ")
                    .append("`ark.bpm.grpc`, Kafka / messaging kapali |\n\n");
            md.append("`spring.application.name` zorunludur: ark-bpm'in yerel H2 adresi (`jdbc:h2:.../${spring.application.name}`) ")
                    .append("ve log / metrik adlari bu degeri kullanir.\n\n");
            md.append("Donusturucude degistirilebilenler (*ark-bpm baglantisi* sekmesi): handler tipi (REST / gRPC / gRPC async), ")
                    .append("`taskName`, handler mvel ifadesi, handler parametre adlari, basarili Status degerleri, sabit ek parametreler ")
                    .append("ve ProgramID eslesme dosyasi (`").append(Converter.SERVICE_MAPPING).append("`).\n");
        } else {
            md.append("\n## Ayarlar\n\n`").append(a).append("-service/src/main/resources/application.properties` ")
                    .append("(her anahtar ortam degiskeni olarak da verilebilir: `avrasya.service.base-url` -> `AVRASYA_SERVICE_BASE_URL`).\n\n");
            md.append("| Anahtar | Aciklama |\n|---|---|\n");
            md.append("| `avrasya.service.base-url` | Tum ProgramID'ler icin ortak adres: `<base-url>/<ProgramID>` |\n");
            md.append("| `avrasya.service.program.<id>.url` | Program bazinda adres |\n");
            md.append("| `avrasya.service.program.<id>.mode` | `sync` (varsayilan) / `async` |\n");
            md.append("| `avrasya.service.timeout-ms` | Zaman asimi (varsayilan 30000) |\n");
            md.append("| `avrasya.service.callback-url` | Geri donus ucunun koku; Service/Route adresi olmali |\n");
            md.append("| `avrasya.service.auth-header` | `Authorization` basligi; Secret'tan ortam degiskeni olarak verin |\n");
            md.append("| `avrasya.geri-donus.deneme-sayisi` / `-araligi-ms` | Geri donus erken gelirse tekrar deneme (10 / 300 ms) |\n");

        }

        // ------------------------------------------------------------------ derleme
        md.append("\n## Derleme ve calistirma\n\n```bash\n");
        md.append("mvn clean install                                   # kjar + service (Java ").append(c.o.javaRelease).append(")\n");
        if (ark) {
            md.append("# yerel (H2): local profil\n");
            md.append("java -DENV=local -jar ").append(a).append("-service/target/").append(a).append("-service-")
                    .append(c.o.version).append(".jar\n```\n\n");
            md.append("- **IntelliJ**: `.run/").append(c.className).append("Application.run.xml` hazir calistirma ayaridir ")
                    .append("(*").append(c.className).append("Application (local)*, Run / Debug). VM secenegi `-DENV=local` (`vm.options` ile ayni), *Active profiles* bostur; ENV=local, `application-local.yaml`i (local profili) etkinlestirir.\n");
            md.append("- IntelliJ: `.idea/misc.xml` sayesinde proje acilinca `pom.xml` Maven projesi olarak ice alinir, proje JDK'si `")
                    .append(c.o.ideaJdkName == null || c.o.ideaJdkName.isBlank() ? c.o.javaRelease : c.o.ideaJdkName)
                    .append("` surumlu SDK olur (Convert, IntelliJ'deki SDK adini kendisi bulur). Maven penceresinde kjar ve service kok projenin ")
                    .append("altinda gruplanir; gorunmuyorsa Maven penceresinde *Group Modules*'u acin. Moduller gorunmuyorsa (\"module not specified\"): IntelliJ'i kapatin, `.idea` klasorunu silip yeniden ")
                    .append("Convert edin ve `pom.xml`'i *Open as Project* ile acin; ya da `pom.xml` > sag tik > *Add as Maven Project*.\n");
            md.append("- `local` profili olmadan uygulama sunucu ayarlariyla (Oracle) acilmaya calisir.\n");
            md.append("- Ana sinif ark-bpm surec uygulamasidir: `@").append(Converter.simpleName(c.o.processApplicationClass))
                    .append("` + `").append(Converter.simpleName(c.o.baseProcessApplicationClass)).append("` ve ark paketlerini tarayan `@ComponentScan`. ")
                    .append("`@SpringBootApplication` ile ark-bpm guvenligi devreye girmez ve acilista ")
                    .append("`Found WebSecurityConfigurerAdapter as well as SecurityFilterChain` hatasi alinir.\n");
            md.append("- `grpc.server.health-service-enabled: false`: gRPC saglik servisi ark-bpm'den gelir; acik kalirsa ")
                    .append("`Found duplicate service implementation: grpc.health.v1.Health` hatasi alinir.\n");
            String cid = c.o.containerId == null || c.o.containerId.isBlank() ? a : c.o.containerId.trim();
            md.append("- KIE Server ayarlari (`kieserver:` blogu, her iki YAML'da): tum `kieserver.*.enabled` anahtarlari tanimlidir ")
                    .append("(eksikse acilista `EL1041E ... ${kieserver.dmn.enabled} || ${kieserver.drools.enabled}` hatasi alinir) ")
                    .append("ve kjar `classPathContainer` ile `").append(cid).append("` container'i olarak otomatik yuklenir.\n");
            md.append("\nSureci REST ile baslatma (yerel kullanici, `local` profil):\n\n```bash\n");
            md.append("curl -u local-user:<sifre> -H 'Content-Type: application/json' -X POST \\\n");
            md.append("  http://localhost:8080/rest/server/containers/").append(cid).append("/processes/")
                    .append(c.processes.keySet().iterator().next()).append("/instances \\\n");
            md.append("  -d '{\"container\": {}}'\n```\n\n");
            md.append("`container` degiskeni duz JSON (`{\"container\": {\"alan\": ...}}`) ya da tipli ")
                    .append("(`{\"container\": {\"").append(c.pkg).append(".model.AvrasyaContainer\": {...}}}`) verilebilir; ikisinde de veri korunur.\n");
        } else {
            md.append("java -jar ").append(a).append("-service/target/").append(a).append("-service-").append(c.o.version).append(".jar\n```\n\n");
        }
        if (ark) {
            md.append("- kjar, ark-bpm tabanli herhangi bir calisma zamanina deploy edilebilir; handler ark-bpm kutuphanesindedir.\n");
            if (c.o.gitCommitIdLenient) {
                md.append("- Parent'tan gelen `git-commit-id-maven-plugin` yalnizca proje git deposundayken ve en az bir commit varken calisir ")
                        .append("(`git-bilgisi` profili); aksi halde atlanir, build kirilmaz. Elle: `-Dmaven.gitcommitid.skip=false|true`.\n");
            }
        } else {
            md.append("- kjar, BAMOE Business Central / KIE Server'a da ayrica deploy edilebilir; handler sinifi kjar'in icindedir ")
                    .append("(`kie-deployment-descriptor.xml`, `mvel`).\n");
        }
        md.append("- BPMN dosyalari Business Central ya da VS Code BPMN editoru ile acilip duzenlenebilir.\n");

        // ------------------------------------------------------------------ uyarilar
        md.append("\n## Uyarilar\n\n");
        if (c.res.warnings.isEmpty()) {
            md.append("Donusum uyarisiz tamamlandi.\n");
        } else {
            md.append(c.res.warnings.size()).append(" uyari var; ayrintilar [CONVERSION_REPORT.md](CONVERSION_REPORT.md) icinde.\n\n");
            for (String w : c.res.warnings) {
                md.append("- ").append(w).append('\n');
            }
        }
        return md.toString();
    }

    // ------------------------------------------------------------------ surec bolumleri

    private static void processDocs(StringBuilder md, Ctx c, Scope s, String title) {
        String pid = c.gen.scopeIds().getOrDefault(s, title);
        md.append("\n### ").append(title).append("\n\n");
        md.append("BPMN: `").append(pid).append(".bpmn` (surec kimligi `").append(pid).append("`)");
        if (s.connectionsInferred) {
            md.append(" - **akis XML'de yoktu, tahmin edildi**");
        }
        md.append("\n\n| Adim | Tur | ProgramID | Kuyruk | Bitis kosulu | Sonraki adim(lar) |\n|---|---|---|---|---|---|\n");
        for (Act a : s.acts) {
            String kind = a.isStart() ? "Baslangic" : a.isEnd() ? "Bitis" : a.isBlock() ? "Blok (call activity)"
                    : a.isManual() ? "Insan gorevi" : "Servis";
            String queue = a.isStart() || a.isEnd() || a.isBlock() ? "-" : queue(a, c.o);
            String endc = a.isStart() || a.isEnd() || "TRUE".equalsIgnoreCase(a.endCondition.trim()) ? "-" : "`" + esc(a.endCondition) + "`";
            md.append("| ").append(esc(a.name)).append(" | ").append(kind).append(" | ")
                    .append(a.programId.isBlank() ? "-" : a.programId).append(" | ").append(esc(queue)).append(" | ")
                    .append(endc).append(" | ").append(esc(next(s, a))).append(" |\n");
        }
        for (Act a : s.acts) {
            if (a.block != null) {
                processDocs(md, c, a.block, a.name);
            }
        }
    }

    private static String next(Scope s, Act a) {
        List<String> res = new ArrayList<>();
        for (Conn cn : s.conns) {
            if (cn.src.equals(a.index)) {
                Act d = s.byIndex(cn.dst);
                if (d != null) {
                    res.add(d.name + ("TRUE".equalsIgnoreCase(cn.condition) ? "" : " [" + cn.condition + "]"));
                }
            }
        }
        return res.isEmpty() ? "-" : String.join("; ", res);
    }

    private static String queue(Act a, ConverterOptions o) {
        if ("S".equalsIgnoreCase(a.wqOption)) {
            return "WQ_" + a.wqId;
        }
        if ("C".equalsIgnoreCase(a.wqOption)) {
            return "<" + a.wqFromContainer + ">";
        }
        return a.isManual() ? o.defaultGroup : o.errorGroup;
    }

    private static void collectGroups(Scope s, ConverterOptions o, Map<String, TreeSet<String>> groups) {
        for (Act a : s.acts) {
            if (a.isStart() || a.isEnd()) {
                continue;
            }
            if (a.block != null) {
                collectGroups(a.block, o, groups);
                continue;
            }
            String g = queue(a, o);
            if (g.startsWith("<")) {
                g = "dinamik: konteyner " + g;
            }
            groups.computeIfAbsent(g, k -> new TreeSet<>()).add(a.isManual() ? a.name : a.name + " (Hata Kuyrugu)");
        }
    }

    private static String firstHuman(Scope s) {
        for (Act a : s.acts) {
            if (a.block != null) {
                String r = firstHuman(a.block);
                if (r != null) {
                    return r;
                }
            } else if (!a.isStart() && !a.isEnd() && a.isManual()) {
                return a.name;
            }
        }
        return null;
    }

    private static List<String> sampleKey(List<String> keyPaths) {
        List<String> r = new ArrayList<>();
        for (int i = 0; i < keyPaths.size(); i++) {
            r.add("D" + (i + 1));
        }
        return r;
    }

    /** Anahtar yollarindan ornek ic ice JSON: {"sExport_sWID":{"job_req_unit_num":"D1",...}} */
    @SuppressWarnings("unchecked")
    private static String sampleJson(List<String> keyPaths) {
        Map<String, Object> rootMap = new LinkedHashMap<>();
        for (int i = 0; i < keyPaths.size(); i++) {
            String[] segs = keyPaths.get(i).split("/");
            Map<String, Object> cur = rootMap;
            for (int j = 0; j < segs.length - 1; j++) {
                cur = (Map<String, Object>) cur.computeIfAbsent(segs[j], k -> new LinkedHashMap<String, Object>());
            }
            cur.put(segs[segs.length - 1], "D" + (i + 1));
        }
        return json(rootMap);
    }

    @SuppressWarnings("unchecked")
    private static String json(Object o) {
        if (o instanceof Map) {
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) {
                parts.add("\"" + e.getKey() + "\":" + json(e.getValue()));
            }
            return "{" + String.join(",", parts) + "}";
        }
        return "\"" + o + "\"";
    }

    private static void row(StringBuilder md, String k, String v) {
        md.append("| ").append(k).append(" | ").append(v).append(" |\n");
    }

    private static String anchor(String h) {
        return h.toLowerCase().replaceAll("[^a-z0-9 -]", "").trim().replace(' ', '-');
    }

    private static String esc(String s) {
        return s.replace("|", "\\|").replace("\n", " ");
    }
}
