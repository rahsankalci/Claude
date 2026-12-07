package com.garantibbva.processarchitecture.converter;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * ProgramID -> ark-bpm gRPC / REST handler parametreleri.
 *
 * <p>Degerler once eslesme dosyasindan ({@code <ProgramID>.<anahtar>=deger}), yoksa ayarlardaki
 * varsayilan sablondan gelir ({@code {programId}} ProgramID ile degistirilir). Anahtarlar:
 * {@code endpoint, service-class, method, request-class, response-class}.
 */
public final class ServiceMapping {

    public static final String[] KEYS = {"endpoint", "service-class", "method", "request-class", "response-class"};
    /** KEYS ile ayni sirada: handler parametresinin sabit adi (InputParameters.*). */
    public static final String[] PARAMS = {"ENDPOINT_NAME", "GRPC_SERVICE_CLASS", "METHOD", "REQUEST_CLASS", "RESPONSE_CLASS"};
    /** Zorunlu (handler'da required=true) anahtarlar. */
    private static final List<String> REQUIRED = List.of("endpoint", "service-class", "method", "request-class");

    private final ConverterOptions o;
    private final Properties file = new Properties();

    public ServiceMapping(ConverterOptions o, List<String> warnings) {
        this.o = o;
        String f = o.programMappingFile == null ? "" : o.programMappingFile.trim();
        if (!f.isEmpty()) {
            Path p = Paths.get(f);
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                file.load(r);
            } catch (IOException e) {
                warnings.add("Servis eslesme dosyasi okunamadi (" + f + "): " + e.getMessage() + " - varsayilanlar kullanildi.");
            }
        }
    }

    public String get(String programId, String key) {
        String v = file.getProperty(programId + "." + key);
        if (v == null) {
            v = template(key).replace("{programId}", programId);
        }
        return v.trim();
    }

    /** Is aciklamasi icin {@code <ProgramID>.aciklama} (programin ne yaptigi); yoksa bos. */
    public String description(String programId) {
        String v = file.getProperty(programId + ".aciklama");
        return v == null ? "" : v.trim();
    }

    public boolean required(String key) {
        return REQUIRED.contains(key);
    }

    private String template(String key) {
        switch (key) {
            case "endpoint": return o.defaultEndpoint;
            case "service-class": return o.defaultGrpcServiceClass;
            case "method": return o.defaultMethod;
            case "request-class": return o.defaultRequestClass;
            case "response-class": return o.defaultResponseClass;
            default: return "";
        }
    }

    /** "SABIT=deger,..." -> sabit adi -> gercek parametre adi. */
    public static Map<String, String> paramNames(String spec) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String part : spec.split(",")) {
            int i = part.indexOf('=');
            if (i > 0) {
                m.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
            }
        }
        return m;
    }

    /** "Ad=deger;Ad2=deger2" -> sabit ek parametreler. */
    public static Map<String, String> extraParams(String spec) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String part : spec.split(";")) {
            int i = part.indexOf('=');
            if (i > 0) {
                m.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
            }
        }
        return m;
    }

    /** Uretilen projeye konan doldurulabilir eslesme dosyasi (donusturucuye geri verilebilir). */
    public String render(java.util.Set<String> programIds, Map<String, String> names) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ProgramID -> ark-bpm ").append(o.serviceTaskName).append(" handler parametreleri\n")
                .append("# Doldurup donusturucude 'Servis eslesme dosyasi' olarak verin ve yeniden Convert edin.\n")
                .append("# endpoint: servis adi; host/port service application-*.yaml icinde ark.bpm.grpc.<endpoint> altinda\n")
                .append("# aciklama: programin is aciklamasi (ne yaptigi); IS_ACIKLAMASI.md / README'ye yazilir\n\n");
        for (String id : programIds) {
            sb.append("# ").append(names.getOrDefault(id, "")).append('\n');
            for (String k : KEYS) {
                sb.append(id).append('.').append(k).append('=').append(get(id, k)).append('\n');
            }
            sb.append(id).append(".aciklama=").append(description(id)).append('\n');
            sb.append('\n');
        }
        return sb.toString();
    }
}
