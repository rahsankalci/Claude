# =====================================================================
# @@processName@@ - servis ayarlari, varsayilan (sunucu) profili
# uniQue-bpm-converter tarafindan uretildi.
#
# Surec motoru, veritabani (Oracle), guvenlik ve servis cagri (work item handler) ayarlari
# ark-bpm-springboot kutuphanelerinden gelir. Yerelde (H2) calistirmak icin 'local' profili:
#   -Dspring.profiles.active=local   (vm.options; IntelliJ calistirma ayari .run/ altinda hazir)
#
# NOT: Bu projede application.properties / application.yaml URETILMEZ; ark-bpm jar'indaki ayni adli
# dosyalari golgelememesi icin yalnizca profil dosyalari (application-<profil>.yaml) kullanilir.
#
# Servis gorevleri drools:taskName="@@taskName@@" ile ark-bpm handler'ina gider (@@handlerClassDoc@@).
# Parametreler: @@paramDoc@@
#
# Gorevlerin kullandigi servis (endpoint) adlari:
@@endpointList@@#
# ProgramID'ler (endpoint / servis sinifi / metot eslemesi: ../servis-eslemesi.properties):
@@programList@@# =====================================================================
spring:
  application:
    # ark-bpm ayarlari (H2 dosya adi, loglar vb.) bu ada baglidir
    name: @@appName@@

@@kieServer@@
@@grpcServer@@
ark:
  bpm:
    grpc:
@@grpcEndpoints@@
