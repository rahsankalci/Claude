package com.garantibbva.processarchitecture.converter;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

class ConverterTest {

    private static Document xml(String s) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        return f.newDocumentBuilder().parse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }

    /** BPMN butunlugu: kimlikler benzersiz, akislar var olan dugumlere bagli, jBPM'in giris kurallari saglanir. */
    private static void assertBpmnConsistent(String name, String bpmn) throws Exception {
        Document d = xml(bpmn);
        NodeList all = d.getElementsByTagNameNS("http://www.omg.org/spec/BPMN/20100524/MODEL", "*");
        Set<String> ids = new HashSet<>();
        Map<String, String> tagOf = new HashMap<>();
        for (int i = 0; i < all.getLength(); i++) {
            Element e = (Element) all.item(i);
            if (e.hasAttribute("id") && e.getParentNode() != null && !"definitions".equals(e.getLocalName())) {
                String tag = e.getLocalName();
                if (tag.equals("sequenceFlow") || tag.endsWith("Event") || tag.endsWith("Gateway") || tag.endsWith("Task")
                        || tag.equals("task") || tag.equals("callActivity")) {
                    assertTrue(ids.add(e.getAttribute("id")), name + ": yinelenen id " + e.getAttribute("id"));
                    tagOf.put(e.getAttribute("id"), tag);
                }
            }
        }
        Map<String, Integer> in = new HashMap<>();
        Map<String, Integer> out = new HashMap<>();
        NodeList flows = d.getElementsByTagNameNS("http://www.omg.org/spec/BPMN/20100524/MODEL", "sequenceFlow");
        assertTrue(flows.getLength() > 0, name + ": akis yok");
        for (int i = 0; i < flows.getLength(); i++) {
            Element f = (Element) flows.item(i);
            assertTrue(tagOf.containsKey(f.getAttribute("sourceRef")), name + ": kaynak yok " + f.getAttribute("sourceRef"));
            assertTrue(tagOf.containsKey(f.getAttribute("targetRef")), name + ": hedef yok " + f.getAttribute("targetRef"));
            in.merge(f.getAttribute("targetRef"), 1, Integer::sum);
            out.merge(f.getAttribute("sourceRef"), 1, Integer::sum);
        }
        for (Map.Entry<String, String> e : tagOf.entrySet()) {
            String id = e.getKey();
            String tag = e.getValue();
            int i = in.getOrDefault(id, 0);
            int o = out.getOrDefault(id, 0);
            if (tag.equals("sequenceFlow")) {
                continue;
            }
            if (tag.endsWith("Gateway")) {
                // jBPM: birlestirme kapisi >1 giris, dal kapisi >1 cikis ister
                assertTrue(i > 1 || o > 1, name + ": kapi " + id + " (giris " + i + ", cikis " + o + ")");
                assertFalse(i > 1 && o > 1, name + ": karma kapi " + id);
            } else if (tag.equals("startEvent")) {
                assertEquals(0, i, name + ": Start girisi var");
                assertTrue(o >= 1, name + ": Start cikissiz");
            } else {
                assertEquals(1, i, name + ": " + id + " (" + tag + ") giris sayisi");
                if (!tag.equals("endEvent")) {
                    assertEquals(1, o, name + ": " + id + " (" + tag + ") cikis sayisi");
                }
            }
        }
        // varsayilan akis kapinin cikislarindan biri olmali
        NodeList gws = d.getElementsByTagNameNS("http://www.omg.org/spec/BPMN/20100524/MODEL", "exclusiveGateway");
        for (int i = 0; i < gws.getLength(); i++) {
            Element g = (Element) gws.item(i);
            if (g.hasAttribute("default")) {
                assertTrue(ids.contains(g.getAttribute("default")), name + ": default akis yok");
            }
        }
    }

    private ConversionResult convert(String res, ConverterOptions o) throws Exception {
        return new Converter(o).convert(ParserTest.resource(res));
    }

    @Test
    void ebrBasicTestProducesConsistentProject() throws Exception {
        ConverterOptions eo = new ConverterOptions();
        eo.defaultGrpcServiceClass = "com.ornek.AvrasyaServiceGrpc";
        eo.defaultMethod = "call{programId}";
        eo.defaultRequestClass = "com.ornek.Request";
        ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", eo);
        assertEquals("ebr-basic-test", r.artifactId);
        assertTrue(r.warnings.isEmpty(), r.warnings::toString);
        String bpmnKey = r.files.keySet().stream().filter(k -> k.endsWith("EBR_BASIC_TEST.bpmn")).findFirst().orElseThrow();
        assertTrue(bpmnKey.contains("com/garantibbva/processarchitecture/ebrbasictest/"));
        assertBpmnConsistent("EBR", r.files.get(bpmnKey));
        String b = r.files.get(bpmnKey);
        assertTrue(b.contains("drools:taskName=\"grpc\""), "ark-bpm gRPC handler'i");
        assertTrue(b.contains("WQ_585") && b.contains("WQ_1131"), "hata kuyrugu gruplari");
        assertTrue(b.contains("Surec.eq(Surec.v(c, \"sGK_sALL/sGK_sWIP/status_code\"), \"0\")"), "EndCondition cevrildi");
        assertTrue(b.contains("54866") && b.contains("269812"));
    }

    @Test
    void bigTruncatedProcessProducesBlocksAndHumanTasks() throws Exception {
        ConversionResult r = convert("IH_DAB_TANZIM_FC.avrasya.xml", new ConverterOptions());
        long bpmns = r.files.keySet().stream().filter(k -> k.endsWith(".bpmn")).count();
        assertEquals(5, bpmns);
        for (Map.Entry<String, String> e : r.files.entrySet()) {
            if (e.getKey().endsWith(".bpmn")) {
                assertBpmnConsistent(e.getKey(), e.getValue());
            }
        }
        String main = r.files.entrySet().stream().filter(e -> e.getKey().endsWith("/IH_DAB_TANZIM_FC.bpmn"))
                .findFirst().orElseThrow().getValue();
        assertTrue(main.contains("calledElement=\"IH_DAB_TANZIM_FC.ENCLAVE\""));
        String giris = r.files.entrySet().stream().filter(e -> e.getKey().endsWith("DAB_TANZIM_GIRIS.bpmn"))
                .findFirst().orElseThrow().getValue();
        assertTrue(giris.contains("<bpmn2:userTask id=\"Portfoy_Belirleme1\""));
        assertTrue(giris.contains("WQ_587"));
        assertTrue(giris.contains("uGrup"), "WorkQueueFromContainer -> degiskenden grup");
        assertTrue(giris.contains("Surec.set(c, \"sExport_sQUE/qKuyrukAdi\"") || giris.contains("sExport_sALL/sExport_sQUE/qKuyrukAdi"),
                "C esleme (qKuyrukAdi) script'te");
        assertTrue(r.warnings.stream().anyMatch(w -> w.contains("kesik")));
    }

    @Test
    void generatedProjectSkeletonIsComplete() throws Exception {
        ConverterOptions direct = new ConverterOptions();
        direct.useArkBpm = false;
        ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", direct);
        String pkg = "com/garantibbva/processarchitecture/ebrbasictest";
        for (String f : new String[] {"pom.xml", "CONVERSION_REPORT.md",
                "ebr-basic-test-kjar/pom.xml", "ebr-basic-test-service/pom.xml",
                "ebr-basic-test-kjar/src/main/java/" + pkg + "/model/AvrasyaContainer.java",
                "ebr-basic-test-kjar/src/main/java/" + pkg + "/surec/Surec.java",
                "ebr-basic-test-kjar/src/main/java/" + pkg + "/handler/AvrasyaServiceWorkItemHandler.java",
                "ebr-basic-test-kjar/src/main/java/" + pkg + "/handler/AvrasyaServiceConfig.java",
                "ebr-basic-test-kjar/src/main/resources/META-INF/kmodule.xml",
                "ebr-basic-test-kjar/src/main/resources/META-INF/kie-deployment-descriptor.xml",
                "ebr-basic-test-kjar/src/main/resources/" + pkg + "/AvrasyaService.wid",
                "ebr-basic-test-service/src/main/java/" + pkg + "/service/SurecEntegrasyonController.java",
                "ebr-basic-test-service/src/main/java/" + pkg + "/service/AvrasyaGeriDonusController.java",
                "ebr-basic-test-service/src/main/resources/application.properties",
                "ebr-basic-test-service/src/main/resources/META-INF/spring.factories"}) {
            assertTrue(r.files.containsKey(f), "eksik: " + f);
        }
        for (Map.Entry<String, String> e : r.files.entrySet()) {
            assertFalse(e.getValue().contains("@@"), "cozulmemis yer tutucu: " + e.getKey());
            if (e.getKey().endsWith(".xml") || e.getKey().endsWith(".bpmn")) {
                xml(e.getValue()); // iyi bicimli
            }
        }
        assertTrue(r.files.get("ebr-basic-test-service/src/main/resources/application.properties").contains("avrasya.service.program.269812"));
    }

    @Test
    void arkModeLinksPomsToArkBpmParentsNotKie() throws Exception {
        ConverterOptions o = new ConverterOptions();
        ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", o);
        String kjar = r.files.get("ebr-basic-test-kjar/pom.xml");
        String svc = r.files.get("ebr-basic-test-service/pom.xml");
        String parent = "<groupId>com.garantibbva.processarchitecture.springboot</groupId>";
        assertTrue(kjar.contains(parent + "\n    <artifactId>kjar-parent</artifactId>\n    <version>2.12.0-alpha.12</version>"), kjar);
        assertTrue(svc.contains(parent + "\n    <artifactId>ark-bpm-starter-parent</artifactId>\n    <version>2.12.0-alpha.12</version>"), svc);
        assertTrue(kjar.contains("<maven.compiler.release>21</maven.compiler.release>"));
        // KIE / jBPM / Jackson dogrudan bagimlilik olarak yok: hepsi parent'tan
        assertFalse(kjar.contains("<groupId>org.kie</groupId>"), kjar);
        assertFalse(svc.contains("<groupId>org.kie</groupId>"), svc);
        assertFalse(svc.contains("spring-boot-starter"));
        // parent'tan gelen git-commit-id plugin'i git deposu / commit yokken build'i kirmasin
        assertTrue(svc.contains("<artifactId>git-commit-id-maven-plugin</artifactId>")
                && svc.contains("<failOnNoGitDirectory>false</failOnNoGitDirectory>")
                && svc.contains("<maven.gitcommitid.skip>true</maven.gitcommitid.skip>")
                && svc.contains("<exists>${basedir}/../.git/logs/HEAD</exists>")
                && svc.contains("<maven.gitcommitid.skip>false</maven.gitcommitid.skip>"), svc);
        // 9.x'te olmayan parametre yazilmaz
        assertFalse(svc.contains("failOnUnableToRetrieveCommitId"), svc);
        assertFalse(svc.contains("git-commit-id-maven-plugin</artifactId>\n        <version>"), svc);
        o.gitCommitIdLenient = false;
        assertFalse(convert("EBR_BASIC_TEST.avrasya.xml", o).files.get("ebr-basic-test-service/pom.xml").contains("git-commit-id"));
        o.gitCommitIdLenient = true;
        // kjar'in JDK disinda derleme bagimliligi yok: AvrasyaContainer bir LinkedHashMap, Surec Jackson'i yansima ile kullanir.
        // (IntelliJ Maven'i yeniden yuklemese / parent saglamasa da "package ... does not exist" olmaz)
        assertFalse(kjar.contains("jackson"), kjar);
        String pkg = "com/garantibbva/processarchitecture/ebrbasictest";
        String surec = r.files.get("ebr-basic-test-kjar/src/main/java/" + pkg + "/surec/Surec.java");
        assertFalse(surec.contains("import com.fasterxml"), surec);
        String model = r.files.get("ebr-basic-test-kjar/src/main/java/" + pkg + "/model/AvrasyaContainer.java");
        assertTrue(model.contains("public class AvrasyaContainer implements Map<String, Object>, Serializable {"), model);
        for (String f : r.files.keySet()) {
            if (f.startsWith("ebr-basic-test-kjar/src/main/java/")) {
                for (String line : r.files.get(f).split("\n")) {
                    assertTrue(!line.startsWith("import ") || line.startsWith("import java.")
                            || line.startsWith("import com.garantibbva.processarchitecture.ebrbasictest."), f + ": " + line);
                }
            }
        }
        // ek ark-bpm bagimliligi verilirse eklenir
        o.serviceDependencies = "ark-bpm-springboot-app, x.y:ark-bpm-springboot-common";
        String svc2 = convert("EBR_BASIC_TEST.avrasya.xml", o).files.get("ebr-basic-test-service/pom.xml");
        assertTrue(svc2.contains("<artifactId>ark-bpm-springboot-app</artifactId>") && svc2.contains("<groupId>x.y</groupId>"));
        assertFalse(kjar.contains("<kie.version>") || svc.contains("<kie.version>"), "KIE surumu dogrudan verilmemeli");
        assertFalse(svc.contains("kie-server-spring-boot-starter"), "KIE'ye dogrudan bagimlilik olmamali");
        xml(kjar);
        xml(svc);
    }

    @Test
    void arkModeGeneratesNoKieCodeAndUsesArkHandler() throws Exception {
        ConversionResult r = convert("IH_DAB_TANZIM_FC.avrasya.xml", new ConverterOptions());
        for (Map.Entry<String, String> e : r.files.entrySet()) {
            if (e.getKey().endsWith(".java")) {
                assertFalse(e.getValue().contains("org.kie") || e.getValue().contains("org.jbpm"), "KIE kodu: " + e.getKey());
            }
            assertFalse(e.getKey().contains("/handler/") || e.getKey().contains("Controller")
                    || (e.getKey().contains("spring.factories") && e.getValue().contains("AvrasyaService")),
                    "ark modunda uretilmemeli: " + e.getKey());
            assertFalse(e.getValue().contains("@@"), "cozulmemis yer tutucu: " + e.getKey());
            if (e.getKey().endsWith(".xml") || e.getKey().endsWith(".bpmn")) {
                xml(e.getValue());
            }
        }
        String dd = r.files.entrySet().stream().filter(e -> e.getKey().endsWith("kie-deployment-descriptor.xml")).findFirst().orElseThrow().getValue();
        assertTrue(dd.contains("<identifier>new com.garanti.ark.process.kie.workitemhandler.GrpcWorkitemhandler(classLoader)</identifier>"), dd);
        assertTrue(dd.contains("<name>grpc</name>"));
        assertFalse(r.files.keySet().stream().anyMatch(k -> k.endsWith(".wid")), "wid ark-bpm'den gelir");
        assertTrue(r.warnings.stream().anyMatch(w -> w.contains("servis eslemesi eksik")), "eksik esleme uyarisi");
        assertTrue(r.files.get(Converter.SERVICE_MAPPING).contains("116093.endpoint=avrasya"));

        // eslesme dosyasi + async handler + ozel parametre adlari
        Path map = Files.createTempFile("esleme", ".properties");
        Files.writeString(map, "269812.endpoint=ebr-servis\n269812.service-class=com.x.EbrGrpc\n269812.method=durum\n"
                + "269812.request-class=com.x.Req\n269812.response-class=com.x.Res\n");
        ConverterOptions g = new ConverterOptions();
        g.applyHandlerPreset("GRPC_ASYNC");
        g.programMappingFile = map.toString();
        g.serviceParamNames = "ENDPOINT_NAME=Endpoint,CONTENT_DATA=Content";
        g.serviceExtraParams = "AutoComplete=true";
        g.serviceHandlerExpr = "";
        ConversionResult r2 = convert("EBR_BASIC_TEST.avrasya.xml", g);
        String b = r2.files.entrySet().stream().filter(e -> e.getKey().endsWith("EBR_BASIC_TEST.bpmn")).findFirst().orElseThrow().getValue();
        assertBpmnConsistent("grpc", b);
        assertTrue(b.contains("drools:taskName=\"asyncGrpc\""));
        assertTrue(b.contains("name=\"Endpoint\"") && b.contains("<![CDATA[ebr-servis]]>") && b.contains("<![CDATA[com.x.EbrGrpc]]>"));
        assertTrue(b.contains("name=\"Content\"") && b.contains("name=\"Result\"") && b.contains("name=\"StatusMsg\""));
        assertTrue(b.contains("name=\"AutoComplete\""));
        assertTrue(b.contains("onExit-script") && b.contains("Surec.sonucuYaz") && b.contains("Surec.servisHatasi"));
        String dd2 = r2.files.entrySet().stream().filter(e -> e.getKey().endsWith("kie-deployment-descriptor.xml")).findFirst().orElseThrow().getValue();
        assertTrue(dd2.contains("<work-item-handlers/>"));
        assertTrue(r2.warnings.stream().anyMatch(w -> w.contains("mvel ifadesi bos")));
        assertTrue(r2.files.get(Converter.SERVICE_MAPPING).contains("269812.method=durum"));
    }

    @Test
    void arkModeGeneratesLocalRunSetup(@TempDir Path dir) throws Exception {
        ConversionResult r = convert("IH_DAB_TANZIM_FC.avrasya.xml", new ConverterOptions());
        String res = "ih-dab-tanzim-fc-service/src/main/resources/";
        // jar'daki application.properties'i golgelememesi icin yalnizca profil dosyalari
        assertFalse(r.files.containsKey(res + "application.properties"));
        assertFalse(r.files.containsKey(res + "application.yaml"));
        String def = r.files.get(res + "application-default.yaml");
        String local = r.files.get(res + "application-local.yaml");
        assertNotNull(def);
        assertNotNull(local);
        // ark-bpm yerel H2 adresi ${spring.application.name} ister
        for (String y : new String[] {def, local}) {
            assertTrue(y.contains("spring:\n  application:\n") && y.contains("    name: ih-dab-tanzim-fc\n"), y);
            assertTrue(y.contains("      avrasya:\n        host: localhost\n        port: 443\n        secure: true"), y);
            assertFalse(y.contains("@@") || y.contains("\t"), y);
        }
        for (String s : new String[] {"authorization:\n      enabled: false", "user-groups:\n        local-user: WQ_585, WQ_587",
                "BPMA-TASK-CLAIM", "kafka:\n      enabled: false\n      bootstrap-servers: localhost:9093",
                "bootstrap-servers: ${ark.bpm.kafka.bootstrap-servers}", "thrownSignal: UQActivityOperations",
                "incoming-topics: UQActivityOperations"}) {
            assertTrue(local.contains(s), "application-local.yaml'da yok: " + s + "\n" + local);
        }
        // KIE Server Spring Boot: tum *.enabled anahtarlari tanimli olmali (yoksa SpEL EL1041E ile acilmaz)
        // ve kjar classpath'ten container olarak yuklenmeli
        for (String y : new String[] {def, local}) {
            for (String k : new String[] {"drools", "dmn", "jbpm", "jbpmui", "casemgmt", "optaplanner", "prometheus", "swagger"}) {
                assertTrue(y.contains("\n  " + k + ":\n    enabled: "), k + " yok\n" + y);
            }
            // ark-bpm kendi gRPC saglik servisini kaydeder: starter'inki kapali (yoksa duplicate service implementation)
            assertTrue(y.contains("\ngrpc:\n  server:\n    health-service-enabled: false\n"), y);
            assertTrue(y.contains("\nkieserver:\n") && y.contains("  classPathContainer: true\n")
                    && y.contains("    - containerId: ih-dab-tanzim-fc\n      alias: ih-dab-tanzim-fc\n"
                            + "      groupId: com.garantibbva.processarchitecture\n      artifactId: ih-dab-tanzim-fc-kjar\n"
                            + "      version: 1.0.0-SNAPSHOT\n"), y);
        }
        // ark-bpm surec uygulamasi: @SpringBootApplication degil @ProcessApplication + BaseProcessApplication
        // (yoksa "Found WebSecurityConfigurerAdapter as well as SecurityFilterChain")
        String app = r.files.get("ih-dab-tanzim-fc-service/src/main/java/com/garantibbva/processarchitecture/ihdabtanzimfc/service/IhDabTanzimFcApplication.java");
        assertNotNull(app);
        assertFalse(app.contains("SpringBootApplication;") || app.contains("\n@SpringBootApplication"), app);
        for (String s : new String[] {"import com.garantibbva.processarchitecture.springboot.app.ProcessApplication;",
                "import com.garantibbva.processarchitecture.springboot.app.BaseProcessApplication;",
                "\n@ProcessApplication\n@ComponentScan(basePackages = {\n        \"com.garantibbva.processarchitecture\",\n"
                        + "        \"com.garantibbva.processarchitecture.springboot\"\n})\n",
                "public class IhDabTanzimFcApplication implements BaseProcessApplication {",
                "BaseProcessApplication.run(IhDabTanzimFcApplication.class, args);"}) {
            assertTrue(app.contains(s), s + "\n" + app);
        }
        assertFalse(app.contains("@@"), app);
        assertEquals("        \"a.b\",\n        \"com.x.y\"", Converter.scanPackages(" a.b ,, ", "com.x.y"));
        assertEquals("        \"com.x\"", Converter.scanPackages("com.x", "com.x.y"));
        assertEquals("-DENV=local\n", r.files.get("vm.options"));
        // -DENV=local -> local profili: Spring yapilandirmayi okumadan once calisan EnvironmentPostProcessor
        String epp = r.files.get("ih-dab-tanzim-fc-service/src/main/java/com/garantibbva/processarchitecture/ihdabtanzimfc/service/EnvProfileEnvironmentPostProcessor.java");
        assertNotNull(epp);
        assertTrue(epp.contains("HIGHEST_PRECEDENCE") && epp.contains("\"ENV\"") && !epp.contains("@@"), epp);
        assertEquals("org.springframework.boot.env.EnvironmentPostProcessor=\\\n"
                + "com.garantibbva.processarchitecture.ihdabtanzimfc.service.EnvProfileEnvironmentPostProcessor\n",
                r.files.get("ih-dab-tanzim-fc-service/src/main/resources/META-INF/spring.factories"));
        String run = r.files.get(".run/IhDabTanzimFcApplication.run.xml");
        xml(run);
        assertTrue(!run.contains("ACTIVE_PROFILES") && run.contains("<option name=\"VM_PARAMETERS\" value=\"-DENV=local\" />")
                && !run.contains("profiles.active") && run.contains("value=\"com.garantibbva.processarchitecture.ihdabtanzimfc.service.IhDabTanzimFcApplication\"")
                && run.contains("<module name=\"ih-dab-tanzim-fc-service\" />"), run);
        assertTrue(r.files.get(".gitignore").contains("transaction-logs/"));
        assertTrue(r.files.get(Converter.DOCUMENTATION).contains("-DENV=local"));
        assertTrue(r.files.get(Converter.DOCUMENTATION).contains("/rest/server/containers/ih-dab-tanzim-fc/processes/IH_DAB_TANZIM_FC/instances"));
        // REST'ten tip bilgisi olmadan gelen container (Map) kaybolmaz
        assertTrue(r.files.entrySet().stream().filter(e -> e.getKey().endsWith("surec/Surec.java")).findFirst().orElseThrow()
                .getValue().contains("if (o instanceof Map) {\n            // REST"));

        // ayarlar: uygulama adi, kullanicilar, gRPC
        ConverterOptions o = new ConverterOptions();
        o.applicationName = "ih-dab";
        o.localUsers = "ali, veli";
        o.grpcHost = "grpc.test";
        o.grpcPort = "8443";
        o.containerId = "ihdab";
        String l2 = convert("IH_DAB_TANZIM_FC.avrasya.xml", o).files.get(res + "application-local.yaml");
        assertTrue(l2.contains("    - containerId: ihdab\n      alias: ihdab\n") && l2.contains("  serverId: ih-dab\n"), l2);
        o.containerId = "";
        assertTrue(l2.contains("    name: ih-dab\n") && l2.contains("        ali: WQ_585") && l2.contains("        veli: WQ_585")
                && l2.contains("host: grpc.test") && l2.contains("port: 8443"), l2);

        // kullanicinin kendi application-local.yaml sablonu: aynen kopyalanir, uygulama adi yoksa eklenir
        Path tpl = dir.resolve("local.yaml");
        Files.writeString(tpl, "ark:\n  bpm:\n    authorization:\n      enabled: false\n");
        o.localYamlFile = tpl.toString();
        String l3 = convert("IH_DAB_TANZIM_FC.avrasya.xml", o).files.get(res + "application-local.yaml");
        assertTrue(l3.startsWith("spring:\n  application:\n    name: ih-dab\n\nark:\n  bpm:\n    authorization:\n      enabled: false\n\n"
                + "# KIE Server"), l3);
        assertTrue(l3.endsWith("\ngrpc:\n  server:\n    health-service-enabled: false\n"), l3);
        assertTrue(l3.contains("\nkieserver:\n") && l3.contains("    - containerId: ih-dab-tanzim-fc\n"), l3);
        Files.writeString(tpl, "spring:\n  application:\n    name: x\nark: {}\nkieserver:\n  drools:\n    enabled: true\ngrpc: {}\n");
        assertEquals("spring:\n  application:\n    name: x\nark: {}\nkieserver:\n  drools:\n    enabled: true\ngrpc: {}\n",
                convert("IH_DAB_TANZIM_FC.avrasya.xml", o).files.get(res + "application-local.yaml"));
        o.localYamlFile = dir.resolve("yok.yaml").toString();
        ConversionResult r4 = convert("IH_DAB_TANZIM_FC.avrasya.xml", o);
        assertTrue(r4.files.get(res + "application-local.yaml").contains("UQActivityOperations"));
        assertTrue(r4.warnings.stream().anyMatch(w -> w.contains("Yerel YAML sablonu okunamadi")));
    }

    /** EBR'de 'Referans' aktivitesinin 3 cikisi: biri gercek kosul, ikisi kosulsuz (TRUE ve cevrilemeyen ifade). */
    static String multiTrueSplitXml() throws Exception {
        String xml = ParserTest.resource("EBR_BASIC_TEST.avrasya.xml").replaceAll(">\\s+<", "><");
        String one = "<Connection><SourceActivityID>103411306</SourceActivityID><DestinationActivityID>152531269</DestinationActivityID>"
                + "<Description><![CDATA[]]></Description><Condition><![CDATA[TRUE]]></Condition></Connection>";
        assertTrue(xml.contains(one));
        String three = "<Connection><SourceActivityID>103411306</SourceActivityID><DestinationActivityID>152531269</DestinationActivityID>"
                + "<Description><![CDATA[Devam]]></Description><Condition><![CDATA[(\"<%sGK_sALL/sGK_sWIP/status_code%>\"=\"0\")]]></Condition></Connection>"
                + "<Connection><SourceActivityID>103411306</SourceActivityID><DestinationActivityID>1</DestinationActivityID>"
                + "<Description><![CDATA[Bitir]]></Description><Condition><![CDATA[TRUE]]></Condition></Connection>"
                + "<Connection><SourceActivityID>103411306</SourceActivityID><DestinationActivityID>1</DestinationActivityID>"
                + "<Description><![CDATA[Diger]]></Description><Condition><![CDATA[@@ anlasilmayan (]]></Condition></Connection>";
        return xml.replace(one, three);
    }

    @Test
    void everyDivergingXorFlowHasAConstraint() throws Exception {
        // jBPM: "Split does not have a constraint for Connection" -> default disindaki her cikis kosullu olmali
        ConversionResult r = new Converter(new ConverterOptions()).convert(multiTrueSplitXml());
        String b = r.files.entrySet().stream().filter(e -> e.getKey().endsWith("/EBR_BASIC_TEST.bpmn")).findFirst().orElseThrow().getValue();
        java.util.regex.Matcher gw = java.util.regex.Pattern.compile(
                "<bpmn2:exclusiveGateway id=\"([^\"]+)\" name=\"Kosul\"[^>]*gatewayDirection=\"Diverging\" default=\"([^\"]+)\"").matcher(b);
        assertTrue(gw.find(), b);
        String id = gw.group(1);
        String def = gw.group(2);
        java.util.regex.Matcher f = java.util.regex.Pattern.compile(
                "<bpmn2:sequenceFlow id=\"([^\"]+)\" sourceRef=\"" + id + "\"[^>]*?(/?)>").matcher(b);
        int n = 0;
        int withCond = 0;
        while (f.find()) {
            n++;
            if (f.group(1).equals(def)) {
                assertEquals("/", f.group(2), "default dal kosulsuz olmali");
            } else {
                assertEquals("", f.group(2), f.group(1) + " kosulsuz:\n" + b);
                withCond++;
            }
        }
        assertEquals(3, n);
        assertEquals(2, withCond);
        // gercek kosul once (oncelik 1), kosulsuz olanlar 'return true;' ile en son (oncelik 2)
        assertTrue(b.contains("drools:priority=\"1\"") && b.contains("drools:priority=\"2\"") && b.contains("return true; //"), b);
        assertTrue(r.warnings.stream().anyMatch(w -> w.contains("birden fazla kosulsuz")), r.warnings.toString());
        assertBpmnConsistent("multiTrue", b);
    }

    @Test
    void intellijOpensItAsAMavenJava21Project() throws Exception {
        for (String xml : new String[] {"EBR_BASIC_TEST.avrasya.xml", "IH_DAB_TANZIM_FC.avrasya.xml"}) {
            ConversionResult r = convert(xml, new ConverterOptions());
            // .idea/misc.xml: pom.xml Maven projesi olarak bagli, proje JDK'si 21, dil seviyesi JDK_21
            String misc = r.files.get(".idea/misc.xml");
            assertNotNull(misc, xml);
            xml(misc);
            for (String s : new String[] {"<component name=\"MavenProjectsManager\">", "<option value=\"$PROJECT_DIR$/pom.xml\" />",
                    "<component name=\"ExternalStorageConfigurationManager\" enabled=\"true\" />",
                    "languageLevel=\"JDK_21\"", "project-jdk-name=\"21\"", "project-jdk-type=\"JavaSDK\""}) {
                assertTrue(misc.contains(s), xml + ": " + s + "\n" + misc);
            }
            assertFalse(misc.contains("@@"), misc);
            // kok pom aggregator; modulleri var
            String root = r.files.get("pom.xml");
            java.util.List<String> modules = new java.util.ArrayList<>();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<module>([^<]+)</module>").matcher(root);
            while (m.find()) {
                modules.add(m.group(1));
            }
            assertEquals(2, modules.size(), root);
            for (String mod : modules) {
                String pom = r.files.get(mod + "/pom.xml");
                assertNotNull(pom, mod);
                assertTrue(pom.contains("<artifactId>" + mod + "</artifactId>"), mod + " artifactId klasor adiyla ayni olmali (IntelliJ modul adi)");
                assertTrue(pom.contains("<maven.compiler.release>21</maven.compiler.release>"), mod);
            }
            // calistirma ayari: modul bir Maven modulu, ana sinif o modulde var
            String run = r.files.entrySet().stream().filter(e -> e.getKey().startsWith(".run/")).findFirst().orElseThrow().getValue();
            xml(run);
            m = java.util.regex.Pattern.compile("<module name=\"([^\"]+)\" />").matcher(run);
            assertTrue(m.find(), run);
            String mod = m.group(1);
            assertTrue(modules.contains(mod) && mod.endsWith("-service"), mod + " " + modules);
            m = java.util.regex.Pattern.compile("SPRING_BOOT_MAIN_CLASS\" value=\"([^\"]+)\"").matcher(run);
            assertTrue(m.find(), run);
            String main = mod + "/src/main/java/" + m.group(1).replace('.', '/') + ".java";
            assertTrue(r.files.containsKey(main), main);
            assertTrue(r.files.get(main).contains("public static void main(String[] args)"), main);
            assertTrue(r.files.get(".gitignore").contains("!.idea/misc.xml"));
        }
        // JDK adi ayarlanabilir; bos ise javaRelease
        ConverterOptions o = new ConverterOptions();
        o.ideaJdkName = "ms-21";
        assertTrue(convert("EBR_BASIC_TEST.avrasya.xml", o).files.get(".idea/misc.xml").contains("project-jdk-name=\"ms-21\""));
        o.ideaJdkName = "";
        o.javaRelease = "17";
        String misc = convert("EBR_BASIC_TEST.avrasya.xml", o).files.get(".idea/misc.xml");
        assertTrue(misc.contains("project-jdk-name=\"17\"") && misc.contains("languageLevel=\"JDK_17\""), misc);
    }

    @Test
    void intellijPicksTheInstalledJdkAndGroupsModules(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp) throws Exception {
        // kullanicinin IntelliJ config'i: SDK adlari surumden farkli
        java.nio.file.Path ij = tmp.resolve("JetBrains/IntelliJIdea2024.3");
        java.nio.file.Files.createDirectories(ij.resolve("options"));
        java.nio.file.Files.writeString(ij.resolve("options/jdk.table.xml"), "<application><component name=\"ProjectJdkTable\">"
                + "<jdk version=\"2\"><name value=\"17\" /><type value=\"JavaSDK\" /><version value=\"Oracle OpenJDK 17.0.9\" /></jdk>"
                + "<jdk version=\"2\"><name value=\"corretto-21\" /><type value=\"JavaSDK\" /><version value=\"Amazon Corretto 21.0.2\" /></jdk>"
                + "<jdk version=\"2\"><name value=\"21.0.5\" /><type value=\"JavaSDK\" /><version value=\"Oracle OpenJDK 21.0.5\" /></jdk>"
                + "<jdk version=\"2\"><name value=\"21\" /><type value=\"JavaSDK\" /><version value=\"Oracle OpenJDK 21.0.5\" /></jdk>"
                + "<jdk version=\"2\"><name value=\"Python 3\" /><type value=\"Python SDK\" /><version value=\"Python 3.21.0.5\" /></jdk>"
                + "</component></application>");
        java.nio.file.Files.createDirectories(tmp.resolve("JetBrains/WebStorm2024.3/options")); // IntelliJ degil
        String prev = System.getProperty(IdeaSetup.CONFIG_PROPERTY);
        System.setProperty(IdeaSetup.CONFIG_PROPERTY, tmp.resolve("JetBrains").toString());
        try {
            ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", new ConverterOptions());
            java.nio.file.Path proj = r.writeTo(tmp.resolve("out"));
            String misc = java.nio.file.Files.readString(proj.resolve(".idea/misc.xml"));
            assertTrue(misc.contains("project-jdk-name=\"21\""), misc); // varsayilan: adi "21" olan SDK
            assertEquals(misc, r.files.get(".idea/misc.xml"));
            xml(misc);
            // Maven penceresinde gruplama: ProjectId + IntelliJ config/workspace/<id>.xml
            String ws = java.nio.file.Files.readString(proj.resolve(".idea/workspace.xml"));
            xml(ws);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("<component name=\"ProjectId\" id=\"([^\"]+)\" />").matcher(ws);
            assertTrue(m.find(), ws);
            String id = m.group(1);
            java.nio.file.Path prod = ij.resolve("workspace/" + id + ".xml");
            String px = java.nio.file.Files.readString(prod);
            xml(px);
            assertTrue(px.contains("<component name=\"MavenProjectNavigator\">") && px.contains("<option name=\"groupStructurally\" value=\"true\" />"), px);
            assertFalse(java.nio.file.Files.exists(tmp.resolve("JetBrains/WebStorm2024.3/workspace")));
            // yeniden donusum: ayni ProjectId, IntelliJ'in kaydettigi diger ayarlar korunur, gruplama yeniden acilir
            java.nio.file.Files.writeString(prod, "<application>\n  <component name=\"Other\" x=\"1\" />\n"
                    + "  <component name=\"MavenProjectNavigator\">\n    <option name=\"groupStructurally\" value=\"false\" />\n  </component>\n</application>\n");
            convert("EBR_BASIC_TEST.avrasya.xml", new ConverterOptions()).writeTo(tmp.resolve("out"));
            assertEquals(ws, java.nio.file.Files.readString(proj.resolve(".idea/workspace.xml")));
            px = java.nio.file.Files.readString(prod);
            xml(px);
            assertTrue(px.contains("value=\"true\"") && !px.contains("value=\"false\"") && px.contains("name=\"Other\""), px);
            java.nio.file.Files.writeString(prod, "<application>\n  <component name=\"MavenProjectNavigator\" />\n</application>\n");
            convert("EBR_BASIC_TEST.avrasya.xml", new ConverterOptions()).writeTo(tmp.resolve("out"));
            px = java.nio.file.Files.readString(prod);
            xml(px);
            assertTrue(px.contains("<option name=\"groupStructurally\" value=\"true\" />"), px);
            java.nio.file.Files.writeString(prod, "<application>\n  <component name=\"MavenProjectNavigator\">\n    <treeState />\n  </component>\n</application>\n");
            convert("EBR_BASIC_TEST.avrasya.xml", new ConverterOptions()).writeTo(tmp.resolve("out"));
            px = java.nio.file.Files.readString(prod);
            xml(px);
            assertEquals(1, px.split("groupStructurally", -1).length - 1, px);
            // gruplama kapatilabilir; SDK bulunamazsa deger aynen kalir ve uyarilir
            ConverterOptions o = new ConverterOptions();
            o.ideaGroupModules = false;
            o.ideaJdkName = "11.0.2";
            o.javaRelease = "11";
            ConversionResult r2 = convert("IH_DAB_TANZIM_FC.avrasya.xml", o);
            java.nio.file.Path p2 = r2.writeTo(tmp.resolve("out"));
            assertFalse(java.nio.file.Files.exists(p2.resolve(".idea/workspace.xml")));
            assertTrue(java.nio.file.Files.readString(p2.resolve(".idea/misc.xml")).contains("project-jdk-name=\"11.0.2\""));
            assertTrue(r2.warnings.stream().anyMatch(w -> w.contains("SDK'si bulunamadi")), r2.warnings.toString());
        } finally {
            if (prev == null) {
                System.clearProperty(IdeaSetup.CONFIG_PROPERTY);
            } else {
                System.setProperty(IdeaSetup.CONFIG_PROPERTY, prev);
            }
        }
        // eslestirme kurallari
        java.util.List<IdeaSetup.Sdk> l = java.util.List.of(new IdeaSetup.Sdk("17", "Oracle OpenJDK 17.0.9"),
                new IdeaSetup.Sdk("corretto-21", "Amazon Corretto 21.0.2"), new IdeaSetup.Sdk("ms-21", "Microsoft OpenJDK 21.0.6"),
                new IdeaSetup.Sdk("jbr-21", "JetBrains Runtime 21.0.5"));
        assertEquals("jbr-21", IdeaSetup.match(l, "21.0.5", "21"));
        assertEquals("corretto-21", IdeaSetup.match(l, "corretto-21", "21"));
        assertEquals("ms-21", IdeaSetup.match(l, "21", "21"));      // ad yok: en yeni 21
        assertEquals("ms-21", IdeaSetup.match(l, "21.0.9", "21"));  // tam surum yok: en yeni 21
        assertEquals("17", IdeaSetup.match(l, "17", "17"));
        assertNull(IdeaSetup.match(l, "11", "11"));
        assertNull(IdeaSetup.match(l, "21.0.50", null));
    }

    @Test
    void everyImportedLibraryHasADependency() throws Exception {
        // her XML icin: kjar kodunun import ettigi Jackson paketleri pom'da var, bilinmeyen kutuphane yok
        for (String xml : new String[] {"EBR_BASIC_TEST.avrasya.xml", "IH_DAB_TANZIM_FC.avrasya.xml"}) {
            for (String ver : new String[] {"2.15.0", ""}) {
                ConverterOptions o = new ConverterOptions();
                o.kjarJacksonVersion = ver;
                ConversionResult r = convert(xml, o);
                String kjarDir = r.files.keySet().stream().filter(k -> k.endsWith("-kjar/pom.xml")).findFirst().orElseThrow()
                        .replace("pom.xml", "");
                String pom = r.files.get(kjarDir + "pom.xml");
                java.util.Set<String> imp = DependencyScanner.imports(r.files, kjarDir + "src/main/java/");
                // kjar yalnizca JDK ve kendi paketini import eder
                assertTrue(imp.stream().allMatch(i -> i.startsWith("java.") || i.startsWith("com.garantibbva.processarchitecture.")), imp.toString());
                for (String a : DependencyScanner.jacksonArtifacts(imp)) {
                    assertTrue(pom.contains("<artifactId>" + a + "</artifactId>"), xml + ": " + a + " eksik\n" + pom);
                }
                assertTrue(r.warnings.stream().noneMatch(w -> w.contains("import ediyor")), r.warnings.toString());
            }
        }
        // bilinmeyen kutuphane uyarisi
        assertEquals(java.util.List.of("org.apache.poi.Foo"),
                DependencyScanner.unknown(new java.util.LinkedHashSet<>(java.util.List.of(
                        "java.util.Map", "org.kie.api.X", "com.fasterxml.jackson.annotation.JsonValue", "a.b.C.D", "org.apache.poi.Foo")), "a.b"));
        // kod Jackson import ederse bagimlilik eklenir; kjarDependencies'te zaten varsa ikinci kez eklenmez
        assertEquals(java.util.Set.of("jackson-annotations"), DependencyScanner.jacksonArtifacts(java.util.Set.of("com.fasterxml.jackson.annotation.JsonValue")));
        ConverterOptions o = new ConverterOptions();
        String p = PomWriter.kjar(o, "a", "A", java.util.Set.of("jackson-annotations"));
        assertTrue(p.contains("<artifactId>jackson-annotations</artifactId><version>2.15.0</version><scope>provided</scope>"), p);
        o.kjarDependencies = "x.y:jackson-annotations";
        p = PomWriter.kjar(o, "a", "A", java.util.Set.of("jackson-annotations"));
        assertEquals(1, p.split("<artifactId>jackson-annotations</artifactId>", -1).length - 1, p);
    }

    @Test
    void businessDescriptionIsGenerated() throws Exception {
        ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", new ConverterOptions());
        String is = r.files.get(Converter.BUSINESS_DOCUMENTATION);
        assertNotNull(is);
        for (String s : new String[] {"# EBR_BASIC_TEST - Is Aciklamasi", "## Surec ne yapar?", "## Adim adim akis",
                "Surec 2 adimdan olusur (2 otomatik sistem islemi)",
                "Referans sistemine processin yarat", "program 54866", "`WQ_585` kuyrugu",
                "Basari kosulu: `status_code` = '0'", "**WebClient** adimina gecilir", "## Hata durumlari"}) {
            assertTrue(is.contains(s), "is aciklamasinda yok: " + s + "\n" + is);
        }
        String readme = r.files.get(Converter.DOCUMENTATION);
        assertTrue(readme.contains("## Is aciklamasi") && readme.contains("### Surec ne yapar?"), readme);
        // ana BPMN surecinin dokumantasyonu is ozetini tasir
        assertTrue(r.files.values().stream().anyMatch(v -> v.contains("<bpmn2:documentation><![CDATA[Surec 2 adimdan olusur")));

        // IH_DAB: surec aciklamasi, kosullar, dinamik kuyruk, alt surecler
        String ih = convert("IH_DAB_TANZIM_FC.avrasya.xml", new ConverterOptions()).files.get(Converter.BUSINESS_DOCUMENTATION);
        for (String s : new String[] {"IBKBG Fircosoft S","### Alt surec: ENCLAVE",
                "### Alt surec: Fircosoft", "`qKuyrukAdi` dolu", "`rework` = 'N'", "`RefBranchNum` (`job_req_unit_num`)",
                "is verisindeki `qKuyrukAdi` alaninda yazan kuyruk kullanicilari", "`approval_code` = 'G'"}) {
            assertTrue(ih.contains(s), "is aciklamasinda yok: " + s + "\n" + ih);
        }
    }

    @Test
    void conditionsAreHumanized() {
        assertEquals("`return_code` = '00'", BusinessDocs.humanize("(\"<%sExport_sALL/sExport_sWIP/return_code%>\"=\"00\")"));
        assertEquals("`q` dolu ve `r` 'N' degil",
                BusinessDocs.humanize("(\"<%a/q%>\"!=\"\") AND (\"<%a/r%>\"<>\"N\")"));
        assertEquals("her zaman", BusinessDocs.humanize("TRUE"));
    }

    @Test
    void projectDocumentationIsGenerated() throws Exception {
        ConversionResult r = convert("IH_DAB_TANZIM_FC.avrasya.xml", new ConverterOptions());
        String doc = r.files.get(Converter.DOCUMENTATION);
        assertNotNull(doc);
        for (String s : new String[] {"# IH_DAB_TANZIM_FC", "## Proje yapisi", "## Maven ve ark-bpm baglantisi",
                "com.garantibbva.processarchitecture.springboot:kjar-parent:2.12.0-alpha.12",
                "com.garantibbva.processarchitecture.springboot:ark-bpm-starter-parent:2.12.0-alpha.12",
                "### ENCLAVE", "### Fircosoft", "IH_DAB_TANZIM_FC.FIRCOSOFT.bpmn", "| 116093 |", "WQ_587",
                "Surec kimligi | `IH_DAB_TANZIM_FC`", "\"sExport_sWID\":{\"job_req_unit_num\":\"D1\"", "Java | 21",
                "KIE / jBPM'e dogrudan hicbir bagimlilik", "GrpcWorkitemhandler(classLoader)", "| 116093 |", "**eksik**",
                "servis-eslemesi.properties"}) {
            assertTrue(doc.contains(s), "dokumanda yok: " + s);
        }
        assertTrue(r.files.get("CONVERSION_REPORT.md") != null);
    }

    @Test
    void directKieModeUsesKieVersion() throws Exception {
        ConverterOptions o = new ConverterOptions();
        o.useArkBpm = false;
        ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", o);
        assertTrue(r.files.get("ebr-basic-test-kjar/pom.xml").contains("<kie.version>7.74.1.Final</kie.version>"));
        assertFalse(r.files.get("ebr-basic-test-kjar/pom.xml").contains("<parent>"));
    }

    @Test
    void customCoordinatesAndPackage() throws Exception {
        ConverterOptions o = new ConverterOptions();
        o.groupId = "tr.com.test";
        o.artifactId = "my-proc";
        o.basePackage = "tr.com.test.myproc";
        ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", o);
        assertTrue(r.files.containsKey("my-proc-kjar/src/main/java/tr/com/test/myproc/model/AvrasyaContainer.java"));
        assertTrue(r.files.get("my-proc-kjar/pom.xml").contains("<groupId>tr.com.test</groupId>"));
    }

    @Test
    void writeToDiskStaysInsideOutputDir(@TempDir Path dir) throws Exception {
        ConversionResult r = convert("EBR_BASIC_TEST.avrasya.xml", new ConverterOptions());
        Path root = r.writeTo(dir);
        assertTrue(Files.isRegularFile(root.resolve("pom.xml")));
        assertTrue(Files.isRegularFile(root.resolve("ebr-basic-test-kjar/pom.xml")));
        assertTrue(root.startsWith(dir));
    }

    @Test
    void settingsRoundTrip(@TempDir Path dir) throws Exception {
        ConverterOptions o = new ConverterOptions();
        o.groupId = "x.y";
        o.serviceDependencies = "a,b";
        o.useArkBpm = false;
        Path f = dir.resolve("s.properties");
        try (var out = Files.newOutputStream(f)) {
            o.save(out);
        }
        ConverterOptions l = ConverterOptions.load(f);
        assertEquals("x.y", l.groupId);
        assertEquals("a,b", l.serviceDependencies);
        assertFalse(l.useArkBpm);
        // yeni ayarlar da kaydedilip okunur; copy() hepsini tasir
        o.applicationName = "app";
        o.localUsers = "u1";
        o.grpcSecure = false;
        o.localYamlFile = "/x.yaml";
        o.containerId = "c1";
        o.ideaJdkName = "corretto-21";
        o.processApplicationClass = "a.P";
        o.baseProcessApplicationClass = "a.B";
        o.scanPackages = "a, b";
        try (var out = Files.newOutputStream(f)) {
            o.save(out);
        }
        ConverterOptions l2 = ConverterOptions.load(f).copy();
        assertEquals("app", l2.applicationName);
        assertEquals("u1", l2.localUsers);
        assertFalse(l2.grpcSecure);
        assertEquals("/x.yaml", l2.localYamlFile);
        assertEquals("c1", l2.containerId);
        assertEquals("corretto-21", l2.ideaJdkName);
        assertEquals("a.P", l2.processApplicationClass);
        assertEquals("a.B", l2.baseProcessApplicationClass);
        assertEquals("a, b", l2.scanPackages);
    }
}
