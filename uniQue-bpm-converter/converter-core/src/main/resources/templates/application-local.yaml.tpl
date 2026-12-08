# =====================================================================
# @@processName@@ - yerel calistirma ('local' profili): H2 veritabani, Kafka kapali.
# Etkinlestirme: -DENV=local (Active profiles bos; vm.options / .run/@@className@@Application.run.xml)
# Veritabani: ark-bpm-springboot-app icindeki application-local.properties H2 kullanir
#   (jdbc:h2:.../${spring.application.name}); bu yuzden spring.application.name zorunludur.
# =====================================================================
spring:
  application:
    name: @@appName@@

@@kieServer@@
@@grpcServer@@
ark:
  bpm:
    authorization:
      enabled: false
      user-groups:
@@userGroups@@

    grpc:
@@grpcEndpoints@@

    kafka:
      enabled: false
      bootstrap-servers: localhost:9093

    messaging:
      kafka:
        enabled: false
        bootstrap-servers: ${ark.bpm.kafka.bootstrap-servers}
        signals:
          outgoing-enabled: true
          outgoing-topics:
            thrownSignal: UQActivityOperations
        messages:
          incoming-enabled: true
          incoming-topics: UQActivityOperations
