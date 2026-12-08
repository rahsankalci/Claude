package com.garantibbva.processarchitecture.converter;

import static com.garantibbva.processarchitecture.converter.Names.xmlEscape;

/** Uretilen Maven pom.xml dosyalari. */
final class PomWriter {
    private PomWriter() {
    }

    private static final String HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<project xmlns=\"http://maven.apache.org/POM/4.0.0\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
            + "         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n"
            + "  <modelVersion>4.0.0</modelVersion>\n";

    static String aggregator(ConverterOptions o, String artifactId, String processName) {
        return HEAD
                + "\n  <!-- " + xmlEscape(processName) + ": Avrasya -> BAMOE donusumu (uniQue-bpm-converter ile uretildi) -->\n"
                + "  <groupId>" + o.groupId + "</groupId>\n"
                + "  <artifactId>" + artifactId + "</artifactId>\n"
                + "  <version>" + o.version + "</version>\n"
                + "  <packaging>pom</packaging>\n"
                + "  <name>" + xmlEscape(processName) + " :: Aggregator</name>\n\n"
                + "  <modules>\n"
                + "    <module>" + artifactId + "-kjar</module>\n"
                + "    <module>" + artifactId + "-service</module>\n"
                + "  </modules>\n\n"
                + "  <properties>\n"
                + "    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n"
                + "  </properties>\n"
                + "</project>\n";
    }

    static String kjar(ConverterOptions o, String artifactId, String processName) {
        return kjar(o, artifactId, processName, java.util.Collections.emptySet());
    }

    /** {@code jackson}: kjar kaynaklarinin import'larindan cikan Jackson artifact'lari (bkz. DependencyScanner). */
    static String kjar(ConverterOptions o, String artifactId, String processName, java.util.Set<String> jackson) {
        StringBuilder x = new StringBuilder(HEAD);
        if (o.useArkBpm) {
            x.append("\n  <!-- kjar, KIE'ye dogrudan degil ark-bpm kjar-parent'ina baglidir. -->\n");
            x.append("  <parent>\n")
                    .append("    <groupId>").append(o.kjarParentGroupId).append("</groupId>\n")
                    .append("    <artifactId>").append(o.kjarParentArtifactId).append("</artifactId>\n")
                    .append("    <version>").append(o.kjarParentVersion).append("</version>\n")
                    .append("    <relativePath/>\n")
                    .append("  </parent>\n\n");
        }
        x.append("  <groupId>").append(o.groupId).append("</groupId>\n")
                .append("  <artifactId>").append(artifactId).append("-kjar</artifactId>\n")
                .append("  <version>").append(o.version).append("</version>\n")
                .append("  <packaging>kjar</packaging>\n")
                .append("  <name>").append(xmlEscape(processName)).append(" :: KJAR</name>\n\n");
        x.append("  <properties>\n")
                .append("    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n")
                .append("    <maven.compiler.release>").append(o.javaRelease).append("</maven.compiler.release>\n");
        if (!o.useArkBpm) {
            x.append("    <kie.version>").append(o.kieVersion).append("</kie.version>\n")
                    .append("    <mvel.version>2.5.2.Final</mvel.version>\n");
        }
        x.append("  </properties>\n\n");
        if (o.useArkBpm) {
            // Kutuphaneler (kie-api, jackson, slf4j) ve kie-maven-plugin (kjar paketleme) kjar-parent'tan gelir.
            x.append("  <!-- KIE / jBPM / Jackson kutuphaneleri ve kie-maven-plugin (packaging kjar) ").append(o.kjarParentArtifactId)
                    .append("'tan gelir;\n       burada dogrudan KIE bagimliligi yoktur. -->\n");
            StringBuilder deps = new StringBuilder();
            for (String d : o.kjarDependencies.split(",")) {
                dep(deps, o, d.trim(), null);
            }
            // Uretilen kjar kodunun import ettigi Jackson paketleri (AvrasyaContainer: @JsonCreator / @JsonValue);
            // kjar-parent bunlari saglamayabilir. Surum bos birakilsa da eklenir: gereklilik koddan cikarilir.
            String jv = o.kjarJacksonVersion == null || o.kjarJacksonVersion.isBlank() ? "2.15.0" : o.kjarJacksonVersion.trim();
            for (String a : jackson) {
                if (o.kjarDependencies.contains(a)) {
                    continue;
                }
                deps.append("    <dependency><groupId>com.fasterxml.jackson.core</groupId><artifactId>").append(a)
                        .append("</artifactId><version>").append(jv).append("</version><scope>provided</scope></dependency>\n");
            }
            if (!jackson.isEmpty()) {
                deps.insert(0, "    <!-- Uretilen kjar kodunun import ettigi Jackson paketleri; calisma zamaninda service tarafindan saglanir -->\n");
            }
            if (deps.length() > 0) {
                x.append("  <dependencies>\n").append(deps).append("  </dependencies>\n");
            }
            x.append("</project>\n");
            return x.toString();
        }
        x.append("  <dependencies>\n");
        for (String d : o.kjarDependencies.split(",")) {
            dep(x, o, d.trim(), null);
        }
        x.append("    <dependency><groupId>org.kie</groupId><artifactId>kie-api</artifactId><version>${kie.version}</version><scope>provided</scope></dependency>\n");
        x.append("    <dependency><groupId>com.fasterxml.jackson.core</groupId><artifactId>jackson-annotations</artifactId><version>2.15.0</version><scope>provided</scope></dependency>\n");
        x.append("    <dependency><groupId>com.fasterxml.jackson.core</groupId><artifactId>jackson-databind</artifactId><version>2.15.0</version><scope>provided</scope></dependency>\n");
        x.append("    <dependency><groupId>org.slf4j</groupId><artifactId>slf4j-api</artifactId><version>1.7.36</version><scope>provided</scope></dependency>\n");
        x.append("  </dependencies>\n\n  <build>\n    <plugins>\n      <plugin>\n")
                .append("        <groupId>org.kie</groupId>\n        <artifactId>kie-maven-plugin</artifactId>\n")
                .append("        <version>${kie.version}</version>\n        <extensions>true</extensions>\n")
                .append("        <dependencies>\n          <dependency><groupId>org.mvel</groupId><artifactId>mvel2</artifactId><version>${mvel.version}</version></dependency>\n        </dependencies>\n")
                .append("      </plugin>\n    </plugins>\n  </build>\n</project>\n");
        return x.toString();
    }

    static String service(ConverterOptions o, String artifactId, String processName) {
        StringBuilder x = new StringBuilder(HEAD);
        if (o.useArkBpm) {
            x.append("\n  <!-- service, KIE / Spring Boot'a dogrudan degil ark-bpm-starter-parent'a baglidir:\n"
                    + "       KIE Server, jBPM servisleri, Spring Boot ve Jackson kutuphaneleri parent'tan gelir. -->\n");
            x.append("  <parent>\n")
                    .append("    <groupId>").append(o.serviceParentGroupId).append("</groupId>\n")
                    .append("    <artifactId>").append(o.serviceParentArtifactId).append("</artifactId>\n")
                    .append("    <version>").append(o.serviceParentVersion).append("</version>\n")
                    .append("    <relativePath/>\n")
                    .append("  </parent>\n\n");
        }
        x.append("  <groupId>").append(o.groupId).append("</groupId>\n")
                .append("  <artifactId>").append(artifactId).append("-service</artifactId>\n")
                .append("  <version>").append(o.version).append("</version>\n")
                .append("  <name>").append(xmlEscape(processName)).append(" :: Service</name>\n\n");
        x.append("  <properties>\n")
                .append("    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n")
                .append("    <maven.compiler.release>").append(o.javaRelease).append("</maven.compiler.release>\n");
        if (!o.useArkBpm) {
            x.append("    <kie.version>").append(o.kieVersion).append("</kie.version>\n")
                    .append("    <spring-boot.version>2.5.15</spring-boot.version>\n")
                    .append("    <mvel.version>2.5.2.Final</mvel.version>\n")
                    .append("    <jackson.version>2.15.0</jackson.version>\n");
        }
        boolean gitGuard = o.useArkBpm && o.gitCommitIdLenient;
        if (gitGuard) {
            x.append("    <!-- git-commit-id-maven-plugin (parent'tan) varsayilan olarak atlanir; asagidaki 'git-bilgisi' profili\n")
                    .append("         proje git deposunda ve en az bir commit varken onu acar. Elle: -Dmaven.gitcommitid.skip=false -->\n")
                    .append("    <maven.gitcommitid.skip>true</maven.gitcommitid.skip>\n");
        }
        x.append("  </properties>\n\n");
        if (!o.useArkBpm) {
            x.append("  <dependencyManagement>\n    <dependencies>\n"
                    + "      <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-dependencies</artifactId><version>${spring-boot.version}</version><type>pom</type><scope>import</scope></dependency>\n"
                    + "      <dependency><groupId>com.fasterxml.jackson</groupId><artifactId>jackson-bom</artifactId><version>${jackson.version}</version><type>pom</type><scope>import</scope></dependency>\n"
                    + "      <dependency><groupId>org.mvel</groupId><artifactId>mvel2</artifactId><version>${mvel.version}</version></dependency>\n"
                    + "      <dependency><groupId>com.h2database</groupId><artifactId>h2</artifactId><version>1.4.197</version></dependency>\n"
                    + "      <!-- KIE 7 community POM'lari bu artefaktlarin yalnizca JBoss reposundaki .redhat surumlerini ister; Central esdegerleri -->\n"
                    + "      <dependency><groupId>org.codehaus.jackson</groupId><artifactId>jackson-core-asl</artifactId><version>1.9.13</version></dependency>\n"
                    + "      <dependency><groupId>org.codehaus.jackson</groupId><artifactId>jackson-mapper-asl</artifactId><version>1.9.13</version></dependency>\n"
                    + "      <dependency><groupId>org.codehaus.jackson</groupId><artifactId>jackson-jaxrs</artifactId><version>1.9.13</version></dependency>\n"
                    + "      <dependency><groupId>org.codehaus.jackson</groupId><artifactId>jackson-xc</artifactId><version>1.9.13</version></dependency>\n"
                    + "      <dependency><groupId>xmlpull</groupId><artifactId>xmlpull</artifactId><version>1.1.3.1</version></dependency>\n"
                    + "      <dependency><groupId>xerces</groupId><artifactId>xercesImpl</artifactId><version>2.12.2</version></dependency>\n"
                    + "    </dependencies>\n  </dependencyManagement>\n\n");
        }
        x.append("  <dependencies>\n");
        x.append("    <dependency>\n      <groupId>").append(o.groupId).append("</groupId>\n      <artifactId>").append(artifactId)
                .append("-kjar</artifactId>\n      <version>").append(o.version).append("</version>\n    </dependency>\n");
        if (o.useArkBpm) {
            for (String d : o.serviceDependencies.split(",")) {
                dep(x, o, d.trim(), null);
            }
        } else {
            x.append("    <dependency><groupId>org.kie</groupId><artifactId>kie-server-spring-boot-starter-jbpm</artifactId><version>${kie.version}</version></dependency>\n");
            x.append("    <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency>\n");
            x.append("    <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-security</artifactId></dependency>\n");
            x.append("    <dependency><groupId>com.h2database</groupId><artifactId>h2</artifactId><scope>runtime</scope></dependency>\n");
        }
        x.append("  </dependencies>\n");
        if (!o.useArkBpm) {
            x.append("\n  <build>\n    <plugins>\n      <plugin>\n        <groupId>org.springframework.boot</groupId>\n"
                    + "        <artifactId>spring-boot-maven-plugin</artifactId>\n        <version>${spring-boot.version}</version>\n"
                    + "      </plugin>\n    </plugins>\n  </build>\n");
        }
        if (gitGuard) {
            // Eklenti, git deposu yoksa (failOnNoGitDirectory) ve depoda hic commit yoksa ("Could not get HEAD Ref")
            // build'i kirar; ikincisi hicbir ayarla kapatilamaz. Bu yuzden yalnizca ilk commit'ten sonra calistirilir:
            // .git/logs/HEAD ilk commit (ya da clone) ile olusur.
            x.append("\n  <build>\n    <plugins>\n")
                    .append("      <plugin>\n")
                    .append("        <groupId>io.github.git-commit-id</groupId>\n")
                    .append("        <artifactId>git-commit-id-maven-plugin</artifactId>\n")
                    .append("        <configuration>\n")
                    .append("          <failOnNoGitDirectory>false</failOnNoGitDirectory>\n")
                    .append("        </configuration>\n")
                    .append("      </plugin>\n    </plugins>\n  </build>\n\n")
                    .append("  <profiles>\n    <profile>\n      <!-- proje git deposunda ve commit varsa build bilgisine (git.properties) commit yazilir -->\n")
                    .append("      <id>git-bilgisi</id>\n")
                    .append("      <activation><file><exists>${basedir}/../.git/logs/HEAD</exists></file></activation>\n")
                    .append("      <properties><maven.gitcommitid.skip>false</maven.gitcommitid.skip></properties>\n")
                    .append("    </profile>\n  </profiles>\n");
        }
        x.append("</project>\n");
        return x.toString();
    }

    /** "artifactId" ya da "groupId:artifactId[:version]" */
    private static void dep(StringBuilder x, ConverterOptions o, String spec, String scope) {
        if (spec.isEmpty()) {
            return;
        }
        String[] p = spec.split(":");
        String g = p.length >= 2 ? p[0] : o.groupId;
        String a = p.length >= 2 ? p[1] : p[0];
        x.append("    <dependency>\n      <groupId>").append(g).append("</groupId>\n      <artifactId>").append(a).append("</artifactId>\n");
        if (p.length >= 3) {
            x.append("      <version>").append(p[2]).append("</version>\n");
        }
        if (scope != null) {
            x.append("      <scope>").append(scope).append("</scope>\n");
        }
        x.append("    </dependency>\n");
    }
}
