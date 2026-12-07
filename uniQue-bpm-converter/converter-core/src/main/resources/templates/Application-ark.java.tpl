package @@pkg@@.service;

import @@processApplicationClass@@;
import @@baseProcessApplicationClass@@;
import org.springframework.context.annotation.ComponentScan;

/**
 * @@processName@@ calisma zamani (ark-bpm surec uygulamasi).
 *
 * <p>Bu modulde KIE / jBPM kodu yoktur. Surec motoru, REST uclari, guvenlik, loglama, metrik ve
 * servis cagrilarini yapan work item handler'lar (@@taskName@@: @@handlerClassDoc@@)
 * {@code @@serviceParent@@} ve {@code @@kjarParent@@} uzerinden ark-bpm-springboot kutuphanelerinden gelir.
 * Eksik bir yetenek gerekirse ark-bpm'e eklenir, bu projeye degil.
 *
 * <p>{@code @@@processApplicationSimple@@} + {@link @@baseProcessApplicationSimple@@}: ark-bpm'in guvenlik, KIE Server ve
 * diger bilesenleri bu sekilde devreye girer. {@code @SpringBootApplication} kullanilmaz (guvenlik yapilandirmalari
 * cakisir: "Found WebSecurityConfigurerAdapter as well as SecurityFilterChain").
 */
@@@processApplicationSimple@@
@ComponentScan(basePackages = {
@@scanPackages@@
})
public class @@className@@Application implements @@baseProcessApplicationSimple@@ {

    public static void main(String[] args) {
        @@baseProcessApplicationSimple@@.run(@@className@@Application.class, args);
    }
}
