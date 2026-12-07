package @@pkg@@.surec;

import @@pkg@@.model.AvrasyaContainer;
import java.util.Map;

/**
 * @@processName@@ BPMN script / kosul yardimcilari (Avrasya kosul ve esleme dilinin karsiligi).
 * Dönüştürücü tarafindan uretilir; BPMN'deki ifadeler bu sinifi cagirir.
 */
public final class Surec {

    public static final String ATLA = "ATLA";
    public static final String GRUP_VARSAYILAN = "@@defaultGroup@@";
    public static final String GRUP_HATA = "@@errorGroup@@";
    /** ark-bpm handler'inin basarili sayilan Status degerleri. */
    public static final String[] BASARILI_DURUMLAR = {@@successStatuses@@};

    /**
     * Jackson ObjectMapper'i yansima (reflection) ile kullanilir: kjar'in derlenmesi icin jackson-databind
     * gerekmez (ark-bpm kjar-parent'i saglamayabilir); calisma zamaninda service tarafinda zaten vardir.
     */
    private static volatile Object jsonMapper;

    private Surec() {
    }

    /** Surec degiskeni {@code container} (BPMN: {@code kcontext.getVariable("container")}); yoksa bos olusturulur. */
    @SuppressWarnings("unchecked")
    public static AvrasyaContainer container(Object o) {
        if (o instanceof AvrasyaContainer) {
            return (AvrasyaContainer) o;
        }
        if (o instanceof Map) {
            // REST'ten tip bilgisi olmadan gelen JSON (KIE Server onu Map olarak verir): veri kaybolmasin
            return new AvrasyaContainer((Map<String, Object>) o);
        }
        return new AvrasyaContainer();
    }

    /** Yoldaki deger; yoksa bos metin (Avrasya'da bos alan "" ile karsilastirilir). */
    public static String v(AvrasyaContainer c, String path) {
        String s = c == null ? null : c.get(path);
        return s == null ? "" : s;
    }

    public static void set(AvrasyaContainer c, String path, String value) {
        c.set(path, value == null ? "" : value);
    }

    public static void copy(AvrasyaContainer c, String srcPath, String dstPath) {
        c.set(dstPath, v(c, srcPath));
    }

    public static boolean eq(String a, String b) {
        return norm(a).equals(norm(b));
    }

    public static boolean ne(String a, String b) {
        return !eq(a, b);
    }

    /** Iki deger de sayi ise sayisal, degilse metin karsilastirmasi. */
    public static int cmp(String a, String b) {
        String x = norm(a);
        String y = norm(b);
        try {
            return new java.math.BigDecimal(x).compareTo(new java.math.BigDecimal(y));
        } catch (NumberFormatException e) {
            return x.compareTo(y);
        }
    }

    /** Tek basina deger kosulu: bos degil ve "false"/"N"/"0" degil. */
    public static boolean truthy(String a) {
        String x = norm(a);
        return !x.isEmpty() && !x.equalsIgnoreCase("false") && !x.equals("N") && !x.equals("0");
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim();
    }

    /** Otomatik aktivite bitis kosulu: servis hatasiz doner VE Avrasya EndCondition saglanir. */
    public static boolean servisTamam(String serviceError, boolean endCondition) {
        return serviceError == null && endCondition;
    }

    public static boolean hataAtla(String karar) {
        return karar != null && ATLA.equalsIgnoreCase(karar.trim());
    }

    /** Kuyruk adi (grup) bossa varsayilan gruba duser. */
    public static String grup(String g) {
        return g == null || g.isBlank() ? GRUP_VARSAYILAN : g.trim();
    }

    /**
     * ark-bpm handler'inin {@code Result} ciktisini konteynere yazar. Sonuc konteynerin kendisi, Map,
     * JSON metni ya da herhangi bir nesne (JSON'a cevrilir) olabilir; alanlari konteynere derin birlestirilir
     * (donmeyen alanlar korunur). Cevrilemeyen sonuc konteyneri degistirmez.
     */
    @SuppressWarnings("unchecked")
    public static AvrasyaContainer sonucuYaz(AvrasyaContainer c, Object sonuc) {
        if (sonuc == null) {
            return c;
        }
        Map<String, Object> m;
        try {
            if (sonuc instanceof AvrasyaContainer) {
                m = ((AvrasyaContainer) sonuc).toMap();
            } else if (sonuc instanceof Map) {
                m = (Map<String, Object>) sonuc;
            } else if (sonuc instanceof CharSequence) {
                String t = sonuc.toString().trim();
                if (!t.startsWith("{")) {
                    return c;
                }
                m = (Map<String, Object>) json("readValue", String.class, t);
            } else {
                m = (Map<String, Object>) json("convertValue", Object.class, sonuc);
            }
        } catch (Exception e) {
            return c;
        }
        if (m == null) {
            return c;
        }
        c.merge(m);
        return c;
    }

    /** {@code ObjectMapper.<metot>(arg, Map.class)}; Jackson yoksa {@code null}. */
    private static Object json(String method, Class<?> argType, Object arg) throws Exception {
        Object mapper = jsonMapper;
        if (mapper == null) {
            Class<?> cls = jacksonClass();
            if (cls == null) {
                return null;
            }
            mapper = cls.getConstructor().newInstance();
            jsonMapper = mapper;
        }
        return mapper.getClass().getMethod(method, argType, Class.class).invoke(mapper, arg, Map.class);
    }

    private static Class<?> jacksonClass() {
        String name = "com.fasterxml.jackson.databind.ObjectMapper";
        for (ClassLoader cl : new ClassLoader[] {Thread.currentThread().getContextClassLoader(), Surec.class.getClassLoader()}) {
            if (cl == null) {
                continue;
            }
            try {
                return Class.forName(name, true, cl);
            } catch (ClassNotFoundException e) {
                // sonraki class loader
            }
        }
        return null;
    }

    /** Status basarili degilse hata mesaji (StatusMsg ya da Status), basariliysa {@code null}. */
    public static String servisHatasi(String status, String mesaj) {
        String s = norm(status);
        if (s.isEmpty()) {
            return null;
        }
        for (String ok : BASARILI_DURUMLAR) {
            if (ok.equalsIgnoreCase(s)) {
                return null;
            }
        }
        String m = norm(mesaj);
        return m.isEmpty() ? "Status " + s : s + ": " + m;
    }
}
