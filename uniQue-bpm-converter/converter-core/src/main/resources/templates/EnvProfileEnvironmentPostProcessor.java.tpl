package @@pkg@@.service;

import java.util.Collections;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * ark-bpm uygulamalari ortami {@code -DENV=local} (ya da ENV ortam degiskeni) ile secer; IntelliJ'de "Active profiles"
 * bos birakilir. Hicbir Spring profili verilmemisse ve classpath'te {@code application-<ENV>.yaml} varsa (or.
 * application-local.yaml: H2, Kafka kapali) o dosyanin profili etkinlestirilir. Profil zaten verilmisse dokunulmaz.
 * Spring Boot'un yapilandirma dosyalarini okumasindan (ConfigDataEnvironmentPostProcessor) once calisir.
 */
public class EnvProfileEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 5;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication application) {
        String name = System.getProperty("ENV");
        if (name == null || name.isBlank()) {
            name = System.getenv("ENV");
        }
        if (name == null || name.isBlank() || !name.trim().matches("[A-Za-z0-9_.-]+")) {
            return;
        }
        name = name.trim();
        String active = env.getProperty("spring.profiles.active");
        if (env.getActiveProfiles().length > 0 || (active != null && !active.isBlank())) {
            return;
        }
        boolean exists = false;
        for (String ext : new String[] {"yaml", "yml", "properties"}) {
            exists |= new ClassPathResource("application-" + name + "." + ext).exists();
        }
        if (exists) {
            env.getPropertySources().addLast(new MapPropertySource("ENV",
                    Collections.<String, Object>singletonMap("spring.profiles.active", name)));
        }
    }
}
