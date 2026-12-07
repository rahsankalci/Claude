package @@pkg@@.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * @@processName@@ calisma zamani.
 *
 * <p>Bu modulde KIE / jBPM kodu yoktur. Surec motoru, REST uclari, guvenlik, loglama, metrik ve
 * servis cagrilarini yapan work item handler'lar (@@taskName@@: @@handlerClassDoc@@)
 * {@code @@serviceParent@@} ve {@code @@kjarParent@@} uzerinden ark-bpm-springboot kutuphanelerinden gelir.
 * Eksik bir yetenek gerekirse ark-bpm'e eklenir, bu projeye degil.
 */
@SpringBootApplication
public class @@className@@Application {

    public static void main(String[] args) {
        SpringApplication.run(@@className@@Application.class, args);
    }
}
