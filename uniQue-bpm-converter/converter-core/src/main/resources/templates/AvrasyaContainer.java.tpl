package @@pkg@@.model;

import java.io.Serializable;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Avrasya surec konteyneri (@@containerRoot@@) - yol tabanli, ic ice Map.
 *
 * <p>Avrasya'daki {@code sExport_sALL/sExport_sWIP/return_code} gibi yollar {@link #get(String)} /
 * {@link #set(String, String)} ile okunur/yazilir. Kok adi ({@code @@containerRoot@@/}) yolda
 * verilse de verilmese de ayni alana gider. JSON gosterimi konteynerin kendisidir (kok adi olmadan):
 * <pre>{"sExport_sWIP":{"return_code":"00"}, ...}</pre>
 * Boylece servisler ve entegrasyon uclari konteyneri duz JSON olarak gonderip alir; bilinmeyen
 * dugumler kaybolmaz.
 *
 * <p>Konteyner {@link Map} arayuzunu dogrudan uygular (veri {@code data} alaninda, ust sinif yok): Jackson / KIE Server
 * onu anotasyon gerekmeden JSON nesnesi olarak okur ve yazar; XStream ve Java serilestirme yalnizca {@code data}
 * alanini gorur (java.util ust sinifi olsaydi Java 17'de XStream "No converter available" verirdi). Bu yuzden kjar'in JDK
 * disinda hicbir derleme bagimliligi yoktur (IDE ya da parent hangi kutuphaneleri saglarsa saglasin derlenir).
 * Yol tabanli {@link #get(String)} Map'in {@code get(Object)}'ini degistirmez.
 */
public class AvrasyaContainer implements Map<String, Object>, Serializable {

    private static final long serialVersionUID = 1L;
    public static final String ROOT = "@@containerRoot@@";

    private LinkedHashMap<String, Object> data = new LinkedHashMap<>();

    public AvrasyaContainer() {
    }

    public AvrasyaContainer(Map<String, Object> data) {
        if (data != null) {
            this.data = deepCopy(data);
        }
    }

    /** Ic veri (canli, kopya degil). */
    public Map<String, Object> toMap() {
        return data;
    }

    // ---- Map: Jackson / KIE Server JSON'u bu metotlarla okur ve yazar (hepsi data'ya devredilir)

    @Override
    public int size() {
        return data.size();
    }

    @Override
    public boolean isEmpty() {
        return data.isEmpty();
    }

    @Override
    public boolean containsKey(Object key) {
        return data.containsKey(key);
    }

    @Override
    public boolean containsValue(Object value) {
        return data.containsValue(value);
    }

    @Override
    public Object get(Object key) {
        return data.get(key);
    }

    @Override
    public Object put(String key, Object value) {
        return data.put(key, value);
    }

    @Override
    public Object remove(Object key) {
        return data.remove(key);
    }

    @Override
    public void putAll(Map<? extends String, ?> m) {
        data.putAll(m);
    }

    @Override
    public void clear() {
        data.clear();
    }

    @Override
    public Set<String> keySet() {
        return data.keySet();
    }

    @Override
    public Collection<Object> values() {
        return data.values();
    }

    @Override
    public Set<Map.Entry<String, Object>> entrySet() {
        return data.entrySet();
    }

    @Override
    public boolean equals(Object o) {
        return o == this || (o instanceof Map && data.equals(o));
    }

    @Override
    public int hashCode() {
        return data.hashCode();
    }

    @Override
    public String toString() {
        return data.toString();
    }

    /** Yoldaki deger (metin); yoksa {@code null}. */
    @SuppressWarnings("unchecked")
    public String get(String path) {
        Object cur = data;
        for (String seg : segments(path)) {
            if (!(cur instanceof Map)) {
                return null;
            }
            cur = ((Map<String, Object>) cur).get(seg);
        }
        return cur == null || cur instanceof Map ? null : String.valueOf(cur);
    }

    /** Yola deger yazar; ara dugumleri olusturur. {@code null} deger alani siler gibi bos birakir. */
    @SuppressWarnings("unchecked")
    public void set(String path, String value) {
        String[] segs = segments(path);
        if (segs.length == 0) {
            return;
        }
        Map<String, Object> cur = data;
        for (int i = 0; i < segs.length - 1; i++) {
            Object next = cur.get(segs[i]);
            if (!(next instanceof Map)) {
                next = new LinkedHashMap<String, Object>();
                cur.put(segs[i], next);
            }
            cur = (Map<String, Object>) next;
        }
        cur.put(segs[segs.length - 1], value);
    }

    static String[] segments(String path) {
        if (path == null) {
            return new String[0];
        }
        String p = path.trim();
        if (p.equals(ROOT)) {
            return new String[0];
        }
        if (p.startsWith(ROOT + "/")) {
            p = p.substring(ROOT.length() + 1);
        }
        return p.isEmpty() ? new String[0] : p.split("/");
    }

    /** Verilen agaci derin birlestirir (kok adiyla gelirse kok altina). Olmayan alanlar korunur. */
    @SuppressWarnings("unchecked")
    public void merge(Map<String, Object> other) {
        if (other == null) {
            return;
        }
        Map<String, Object> src = other;
        if (src.size() == 1 && src.get(ROOT) instanceof Map) {
            src = (Map<String, Object>) src.get(ROOT);
        }
        merge(data, src);
    }

    @SuppressWarnings("unchecked")
    private static void merge(Map<String, Object> dst, Map<String, Object> src) {
        for (Map.Entry<String, Object> e : src.entrySet()) {
            Object v = e.getValue();
            Object cur = dst.get(e.getKey());
            if (v instanceof Map && cur instanceof Map) {
                merge((Map<String, Object>) cur, (Map<String, Object>) v);
            } else {
                dst.put(e.getKey(), v instanceof Map ? deepCopy((Map<String, Object>) v) : v);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static LinkedHashMap<String, Object> deepCopy(Map<String, Object> src) {
        LinkedHashMap<String, Object> res = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : src.entrySet()) {
            Object v = e.getValue();
            res.put(e.getKey(), v instanceof Map ? deepCopy((Map<String, Object>) v) : v);
        }
        return res;
    }
}
