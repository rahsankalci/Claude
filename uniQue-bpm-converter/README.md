# uniQue-bpm-converter — Avrasya (Oracle Workflow) → BAMOE BPM Dönüştürücü

Avrasya workflow XML'ini verirsiniz; **BPMN süreçlerini (kjar)** ve **servis entegrasyonunu (Spring Boot service)** içeren,
`ark-bpm`'e bağlı bir Maven projesi üretir.

| Modül | Ne |
|---|---|
| `converter-core` | Bağımlılıksız (yalnızca JDK) çekirdek: parser, BPMN üretici, proje üretici, CLI |
| `converter-desktop` | Swing masaüstü uygulaması (XML seç / sürükle → **Convert**) |
| `converter-intellij` | IntelliJ eklentisi: XML'e sağ tık → *Convert Avrasya Workflow to BAMOE BPM…* (**bu ortamda derlenemedi, test edilmedi**) |

## Kullanım

```bash
mvn clean package                                   # çekirdek + masaüstü, 20 test
java -jar converter-desktop/target/uniQue-bpm-converter.jar        # masaüstü arayüzü

# ya da komut satırı
java -jar converter-core/target/converter-core-1.0.0-SNAPSHOT.jar <workflow.xml> <cikti-klasoru> \
     [--group g] [--artifact a] [--package p] [--version v] [--config ayarlar.properties] [--no-ark]
```
Masaüstü ayarları `~/.uniQue-bpm-converter.properties` dosyasına kaydedilir. Her dönüşümde projenin dokümantasyonu
(`README.md`) da üretilir; arayüzdeki **Dokümantasyonu aç** düğmesi onu açar.

IntelliJ eklentisi (ağı açık bir makinede): `cd converter-intellij && ./gradlew buildPlugin`
→ `build/distributions/*.zip` → *Settings ▸ Plugins ▸ ⚙ ▸ Install Plugin from Disk*. Eklenti `converter-core` kaynaklarını doğrudan derler.

## Ne üretir?

```
<artifactId>/
  pom.xml                          (aggregator)
  README.md                        projenin dokümantasyonu: yapı, ark-bpm bağlantısı, süreç akışları, ProgramID'ler,
                                   REST uçları, kuyruk grupları, ayarlar, derleme/çalıştırma
  IS_ACIKLAMASI.md                 iş açıklaması: süreç ne yapar, adım adım akış, karar noktaları, hata durumları
  CONVERSION_REPORT.md             (aktivite eşlemesi, uyarılar, sonraki adımlar)
  servis-eslemesi.properties       ProgramID -> endpoint / gRPC servis sınıfı / metot / request / response
  <artifactId>-kjar/               parent: ark-bpm kjar-parent   (packaging kjar)
    src/main/resources/<paket>/    <SÜREÇ>.bpmn  (+ her Avrasya bloğu için <SÜREÇ>.<BLOK>.bpmn)  (wid ark-bpm'den gelir)
    src/main/resources/META-INF/   kmodule.xml, kie-deployment-descriptor.xml (ark-bpm handler kaydı)
    src/main/java/<paket>/         model/AvrasyaContainer, surec/Surec        (KIE import'u yok)
  <artifactId>-service/            parent: ark-bpm-starter-parent
    src/main/java/<paket>/service/ <Süreç>Application  (@ProcessApplication + BaseProcessApplication)
    src/main/resources/            application-default.yaml (sunucu), application-local.yaml (H2, Kafka kapalı)
  vm.options                       -DENV=local (Active profiles boş)
  .idea/misc.xml                   IntelliJ: pom.xml Maven projesi olarak içe alınır, proje SDK'sı 21
  .run/<Süreç>Application.run.xml  IntelliJ Run / Debug ayarı (local profil)
```

### Yerelde çalıştırma / debug (H2)
ark-bpm-springboot-app, yerel veritabanını `local` profilinde H2 olarak kurar ve adresinde `${spring.application.name}` kullanır
(`jdbc:h2:.../${spring.application.name}`). Bu yüzden üretilen service:

- **`application.properties` üretmez**: ark-bpm jar'ındaki aynı adlı dosyayı gölgeler (o dosyadaki ayarlar hiç yüklenmez).
  Yalnızca profil dosyaları vardır: `application-default.yaml` ve `application-local.yaml`.
- Her iki dosyada `spring.application.name` (varsayılan: artifactId) tanımlıdır.
- `application-local.yaml`: yetki kapalı + yerel kullanıcı grupları (sürecin `WQ_*` kuyrukları + `BPMA-TASK-*` yetkileri),
  `ark.bpm.grpc` servis adresleri, Kafka / messaging kapalı.
- Ortam ark-bpm'deki gibi **`-DENV=local`** VM seçeneğiyle seçilir; IntelliJ'de *Active profiles* **boş** kalır. Profil
  verilmemişse ve `application-<ENV>.yaml` varsa service'teki `EnvProfileEnvironmentPostProcessor` o profili açar
  (ENV=local → `application-local.yaml`). Bu ayar `vm.options` ve IntelliJ'in otomatik tanıdığı `.run/<Süreç>Application.run.xml` ile gelir; IntelliJ'de
  *<Süreç>Application (local)* seçilip Run / Debug edilir. Profil olmadan uygulama sunucu ayarlarıyla (Oracle) açılmaya çalışır.

- **Ana sınıf**: ark-bpm süreç uygulaması olarak üretilir: `@ProcessApplication`, ark paketlerini tarayan `@ComponentScan`
  (`com.garantibbva.processarchitecture`, `...springboot` + gerekirse projenin paketi), `implements BaseProcessApplication` ve
  `BaseProcessApplication.run(...)`. `@SpringBootApplication` kullanılırsa ark-bpm güvenliği devreye girmez, açılışta
  `Found WebSecurityConfigurerAdapter as well as SecurityFilterChain. Please select just one.` hatası alınır.
  Ayarlar: `processApplicationClass`, `baseProcessApplicationClass`, `scanPackages`.
- **gRPC sunucusu**: ark-bpm kendi `grpc.health.v1.Health` servisini kaydeder; bu yüzden her iki YAML'da
  `grpc.server.health-service-enabled: false` vardır. Yoksa açılışta `Failed to start bean 'shadedNettyGrpcServerLifecycle' ...
  Found duplicate service implementation: grpc.health.v1.Health` hatası alınır.
- **KIE Server**: her iki YAML'da `kieserver:` bloğu üretilir. KIE Server Spring Boot otomatik yapılandırması
  `kieserver.{drools,dmn,jbpm,jbpmui,casemgmt,optaplanner,prometheus,swagger}.enabled` anahtarlarının hepsini ister; eksikse açılışta
  `ScenarioSimulationKieServerAutoConfiguration ... ${kieserver.dmn.enabled} || ${kieserver.drools.enabled} ... EL1041E` hatası alınır.
  kjar, `classPathContainer: true` + `deployments` ile uygulamanın classpath'inden container olarak yüklenir
  (container id varsayılan: artifactId, ayar: `containerId`).
- Süreç REST ile başlatılır:
  `curl -u <kullanıcı>:<şifre> -H 'Content-Type: application/json' -X POST http://localhost:8080/rest/server/containers/<container>/processes/<SÜREÇ>/instances -d '{"container":{}}'`.
  `container` düz JSON ya da tipli (`{"<paket>.model.AvrasyaContainer": {...}}`) verilebilir; düz JSON Map olarak gelir ve `Surec`
  onu `AvrasyaContainer`'a sarar, veri kaybolmaz.

*Yerel çalıştırma* sekmesinden (ya da ayar dosyasından) değiştirilebilir: `applicationName`, `localUsers`, `localUserRights`,
`grpcHost` / `grpcPort` / `grpcSecure`, `containerId` ve `localYamlFile`. Son ayar, çalışan bir projenin `application-local.yaml` dosyasını
olduğu gibi kopyalar; dosyada `spring:` yoksa `spring.application.name` başa, `kieserver:` yoksa KIE Server bloğu sona eklenir.

### IntelliJ'de açma (Java 21)
Üretilen proje `.idea/misc.xml` içerir: IntelliJ projeyi açarken kök `pom.xml`'i **Maven projesi** olarak içe alır (kjar ve service
modülleri, bağımlılıklar, kaynak klasörleri) ve proje JDK'sini `21`, dil seviyesini `JDK_21` yapar. `.run/` altındaki
*<Süreç>Application (local)* çalıştırma ayarı `<artifactId>-service` modülünü kullanır; Maven içe alınmamışsa IntelliJ
"module not specified" der.

- **SDK otomatik seçilir**: Convert, projeyi diske yazarken IntelliJ'in kendi ayarlarındaki SDK listesine
  (`%APPDATA%\JetBrains\IntelliJIdea*\options\jdk.table.xml`; macOS/Linux'ta karşılığı) bakar: adı **`21`** olan SDK varsa
  onu, yoksa en yeni Java 21 SDK'sını (`openjdk-21`, `corretto-21` ...) `misc.xml`'e yazar; hiç yoksa uyarı verilir. İstenen sürüm/ad *Yerel çalıştırma* sekmesindeki **IntelliJ proje JDK'si** (`ideaJdkName`,
  varsayılan `21`; `21.0.5` gibi tam sürüm de yazılabilir) alanıdır.
- **Maven penceresi**: kjar ve service, örnek ark projelerindeki gibi kök projenin (`<artifactId>`) **altında** görünür ve
  pom'larda `<name>` olmadığı için adları artifactId'dir. IntelliJ bu gruplamayı ("Group Modules") proje klasöründe değil kendi
  ayar klasöründe (`workspace/<ProjectId>.xml`) tuttuğu için Convert projeye bir ProjectId (`.idea/workspace.xml`) verir ve
  gruplamayı orada açar (*IntelliJ Maven penceresinde ... gruplansın* kutusu, `ideaGroupModules`). IntelliJ açıkken Convert
  edilirse IntelliJ kendi ayarını geri yazabilir: Convert'ten önce IntelliJ'i kapatın ya da Maven penceresinde
  *⋮ > Group Modules*'u açın.
- Proje daha önce düz klasör olarak açıldıysa: IntelliJ'i kapatın, projedeki `.idea` klasörünü silin, yeniden Convert edin ve
  **`pom.xml`'i** açın (*File > Open > pom.xml > Open as Project*). Ya da açık projede `pom.xml` > sağ tık > *Add as Maven Project*.
- `.gitignore`, `.idea/` altında yalnızca `misc.xml`'i tutar.
- Testler gerçek IntelliJ ayarlarına dokunmaz (`-Duniqueconverter.ideaConfigDir=...`; `none`: hiç bakma).

### İş açıklaması (süreç ne yapıyor?)
Her dönüşümde `IS_ACIKLAMASI.md` üretilir ve aynı metin README'nin *İş açıklaması* bölümüne, özeti de ana BPMN sürecinin
`documentation` alanına yazılır. Kaynakları: süreç / aktivite `Description` ve `Documentation` alanları, aktivite türü
(otomatik / kullanıcı görevi / alt süreç), ProgramID, kuyruklar, `EndCondition` ve bağlantı koşulları (okunur Türkçeye çevrilir:
`("<%.../return_code%>"="00")` → `` `return_code` = '00' ``), veri eşlemeleri ve süreç anahtarları. XML'de açıklaması boş olan
programlar için `servis-eslemesi.properties` dosyasına `<ProgramID>.aciklama=...` yazılıp yeniden Convert edilebilir.

### ark-bpm bağlantısı ve Java 21
Üretilen pom'larda **doğrudan KIE / jBPM / Spring Boot bağımlılığı yoktur**; kütüphaneler ve `kie-maven-plugin` parent'lardan gelir.
**kjar'ın JDK dışında derleme bağımlılığı yoktur.** `AvrasyaContainer`, `Map` arayüzünü doğrudan uygular (veri `data` alanında):
Jackson / KIE Server onu anotasyon gerekmeden düz JSON nesnesi olarak okur ve yazar; XStream ve Java serileştirme yalnızca `data`
alanını görür. `Surec` Jackson'ı derleme zamanında değil, çalışma zamanında yansıma ile kullanır. Böylece kjar, IntelliJ Maven projesini
yeniden yüklemese ya da parent Jackson sağlamasa da derlenir (`package com.fasterxml.jackson.annotation does not exist` olmaz).
JSON (düz / tipli), JAXB ve XSTREAM biçimleriyle süreç başlatma ve değişken okuma denenmiştir.

Bağımlılıklar yine de **üretilen kodun `import` satırlarından çıkarılır**: kod bir Jackson paketi import ederse (`jackson-annotations`,
`jackson-core`, `jackson-databind`) kjar pom'una `provided` olarak yazılır (sürüm: `kjarJacksonVersion`, varsayılan `2.15.0`).
ark-bpm parent'larının sağlamadığı bir kütüphane import edilirse dönüştürücü uyarı verir; `kjarDependencies` / `serviceDependencies`
ayarına eklenir.

| Modül | Parent (varsayılan) |
|---|---|
| kjar | `com.garantibbva.processarchitecture.springboot:kjar-parent:2.12.0-alpha.12` |
| service | `com.garantibbva.processarchitecture.springboot:ark-bpm-starter-parent:2.12.0-alpha.12` |

Sürüm yükseltmek için arayüzün *ark-bpm bağlantısı* sekmesinde parent sürümünü değiştirmek yeterli. Ek ark-bpm kütüphanesi gerekirse
"bağımlılıklar" alanlarına `artifactId` ya da `groupId:artifactId` olarak yazılır. Üretilen kod `maven.compiler.release=21` ile derlenir.
Üretilen kodda **hiç `org.kie` / `org.jbpm` import'u yoktur**: süreç motoru, REST uçları ve servis çağrısı yapan work item
handler'lar ark-bpm-springboot'tan gelir. Eksik bir yetenek gerekirse ark-bpm'e eklenir.

### Servis görevleri: ark-bpm work item handler'ları
Avrasya otomatik aktiviteleri, ark-bpm'in hazır handler'larına giden BPMN servis görevleridir (*Servis handler* sekmesi):

| Seçim | taskName (`@Wid name`) | mvel (kie-deployment-descriptor) |
|---|---|---|
| GRPC (varsayılan) | `grpc` | `new com.garanti.ark.process.kie.workitemhandler.GrpcWorkitemhandler(classLoader)` |
| GRPC_ASYNC | `asyncGrpc` | `new com.garanti.ark.process.kie.workitemhandler.GrpcAsyncWorkitemhandler()` |
| REST (doğrulanmadı) | `rest` | `new com.garanti.ark.process.kie.workitemhandler.RestWorkitemhandler()` |

Her servis görevine giden parametreler (adlar *parametre adları* alanından ark-bpm `InputParameters` /
`OutputParameters` değerlerine göre ayarlanır):

| Yön | Parametre | Değer |
|---|---|---|
| girdi | `ENDPOINT_NAME` | servis adı; host/port service `application.properties`'ten okunur |
| girdi | `GRPC_SERVICE_CLASS`, `METHOD`, `REQUEST_CLASS`, `RESPONSE_CLASS` | ProgramID eşlemesinden |
| girdi | `CONTENT_DATA` | süreç konteyneri |
| çıktı | `RESULT` | yanıt (JSON metni, Map ya da nesne); konteynere derin birleştirilir |
| çıktı | `STATUS`, `STATUS_MSG` | başarılı listesi (`OK,SUCCESS,0,200`) dışındaki Status → Hata Kuyruğu |

**ProgramID eşlemesi:** her dönüşüm, projenin köküne `servis-eslemesi.properties` yazar:
```properties
116093.endpoint=avrasya
116093.service-class=com.garanti....AvrasyaServiceGrpc
116093.method=...
116093.request-class=...
116093.response-class=...
116093.aciklama=Referans sistemine sürecin yaratıldığına dair açıklama ekler
```
Dosyayı doldurup *Servis eşleşme dosyası* olarak verin (CLI: `--mapping`) ve yeniden Convert edin. Dosyada olmayan
ProgramID'ler için sekmedeki varsayılanlar kullanılır (`{programId}` yer tutucusu desteklenir); zorunlu değer eksikse uyarı verilir.
Async handler'ın `AutoComplete`, `Retries` gibi parametreleri *sabit ek parametreler* alanından verilir (`AutoComplete=true;Retries=3`).

`--no-ark` / "ark-bpm'e bağla" kutusunu kapatmak doğrudan KIE 7.74 pom'ları ve kendi handler / controller kodunu üretir
(yalnızca ark-bpm olmadan deneme/doğrulama için).

## Dönüşüm kuralları

| Avrasya | BPMN |
|---|---|
| `Start` / `End` | start / end event |
| `StartOption=A` + `ProgramID` | `AvrasyaService` servis görevi → **EndCondition** kapısı → hatada **Hata Kuyruğu** insan görevi (karar `TEKRAR`/`ATLA`) |
| `StartOption=M` | insan görevi; `WorkQueueOption=S` → grup `WQ_<id>`, `C` → konteynerdeki değerden grup; EndCondition sağlanmazsa görev yeniden açılır |
| `Block` | ayrı BPMN + call activity |
| `Connection` | tek çıkış düz akış; çok çıkışın hepsi `TRUE` ise paralel (AND), değilse koşullu (XOR) |

**Koşullu (XOR) çıkışlar:** jBPM, ayrılan XOR kapısının *default* dışındaki her çıkışında koşul ister; yoksa kie-maven-plugin
`Split does not have a constraint for Connection` hatasıyla kjar'ı derlemez. Bu yüzden ilk koşulsuz (`TRUE` ya da çevrilemeyen)
çıkış kapının **default** dalı olur. Diğer koşulsuz çıkışlar `return true;` koşulu ve `drools:priority="2"` alır; gerçek koşullar
`drools:priority="1"` ile önce denenir. Dönüştürücü bu durumda uyarı verir.
| `NDM` eşlemeleri (`F`/`S`/`C`) | aktivitenin giriş script'i (alan kopyala / sabit / birleştir) |
| koşullar (`("<%yol%>"="00") AND …`) | Java ifadesi (`Surec.eq(Surec.v(c,"yol"),"00") && …`) |
| `Attributes` (RefBranchNum…) | entegrasyon uçlarında correlation key |

Konteyner yol tabanlı `AvrasyaContainer`'dır; JSON gösterimi konteynerin kendisidir, bilinmeyen düğümler kaybolmaz.

## Doğrulama (bu depodaki iki örnek XML ile)
- Üretilen kjar'lar gerçek `kie-maven-plugin` ile derlendi (BPMN şeması + script derlemesi). *Doğrudan-KIE modunda.*
- Üretilen `EBR_BASIC_TEST` jbpm-test ile çalıştırıldı: servis → asenkron mainframe dönüşü → bitiş; hata kuyruğu `WQ_585` → Tekrar Dene.
- Üretilen service modülü (Spring Boot + KIE Server API'leri) derlendi.
- **Doğrulanmadı:** ark-bpm parent'larıyla derleme (parent'lar bu ortamdan erişilemiyor), IntelliJ eklentisi, service'in uçtan uca (HTTP) çalıştırılması, `IH_DAB_TANZIM_FC` akışının çalıştırılması.

## Bilinen sınırlar
- **Kesik XML** onarılır (dosya sonu kapatılır) ama eksik `<AllConnections>` olan kapsamların akışı veri eşlemelerinden ve aktivite sırasından **tahmin edilir**; rapordaki uyarıları kontrol edin. Tam XML ile akış birebir gelir.
- Avrasya, doğru olan tüm koşulları izler; koşullu çok çıkış burada **XOR** (ilk doğru dal) olur — uyarı verilir.
- `StartCondition=A` ve ≥2 giriş **AND** birleşim olur; dallar paralel değilse süreç bekler — uyarı verilir.
- Avrasya form/UI, bildirim, zamanlayıcı (`Duration`), rollback ve `DDC/DLC` çıktı eşlemeleri dönüştürülmez.
