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
  CONVERSION_REPORT.md             (aktivite eşlemesi, uyarılar, sonraki adımlar)
  <artifactId>-kjar/               parent: ark-bpm kjar-parent   (packaging kjar)
    src/main/resources/<paket>/    <SÜREÇ>.bpmn  (+ her Avrasya bloğu için <SÜREÇ>.<BLOK>.bpmn), Rest.wid
    src/main/resources/META-INF/   kmodule.xml, kie-deployment-descriptor.xml (ark-bpm handler kaydı)
    src/main/java/<paket>/         model/AvrasyaContainer, surec/Surec        (KIE import'u yok)
  <artifactId>-service/            parent: ark-bpm-starter-parent
    src/main/java/<paket>/service/ <Süreç>Application                        (yalnızca Spring Boot)
    src/main/resources/            application.properties
```

### ark-bpm bağlantısı ve Java 21
Üretilen pom'larda **doğrudan KIE / jBPM / Spring Boot / Jackson bağımlılığı yoktur**; kütüphaneler ve `kie-maven-plugin` parent'lardan gelir:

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

| Seçim | taskName | Sınıf (varsayılan, doğrulanmalı) |
|---|---|---|
| REST (varsayılan) | `Rest` | `com.garantibbva.processarchitecture.springboot.wih.rest.RestWorkitemhandler` |
| GRPC | `Grpc` | `com.garantibbva.processarchitecture.springboot.wih.grpc.GrpcWorkitemhandler` |
| GRPC_ASYNC | `GrpcAsync` | `com.garantibbva.processarchitecture.springboot.wih.grpc.GrpcAsyncWorkitemhandler` |

Sınıf `kie-deployment-descriptor.xml`'e mvel ile yazılır; alan boş bırakılırsa kaydı ark-bpm'in yaptığı varsayılır.
Görev parametreleri: girdi `ProgramID`, `ActivityName`, `Data` (konteyner); çıktı `Data`, `ServiceError`.
`Data` / `ServiceError` adları sekmeden değiştirilebilir.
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
