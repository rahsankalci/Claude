# =====================================================================
# @@processName@@ - servis ayarlari (uniQue-bpm-converter tarafindan uretildi)
# Surec motoru, veritabani, guvenlik ve servis cagri (work item handler) ayarlari
# ark-bpm-springboot kutuphanelerinden gelir; anahtar adlari icin ark-bpm dokumantasyonuna bakin.
# =====================================================================
server.port=8090

# ---- Servis gorevleri
# BPMN servis gorevleri drools:taskName="@@taskName@@" ile ark-bpm handler'ina gider
# (@@handlerClassDoc@@). Parametreler:
#   @@paramDoc@@
#
# Gorevlerin kullandigi servis (endpoint) adlari asagida. Her biri icin host / port vb.
# ark-bpm'in endpoint ayar anahtarlariyla bu dosyaya eklenmelidir:
@@endpointList@@#
# ProgramID'ler (endpoint / servis sinifi / metot eslemesi: ../servis-eslemesi.properties):
@@programList@@
