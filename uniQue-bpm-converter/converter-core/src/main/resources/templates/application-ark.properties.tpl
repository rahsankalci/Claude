# =====================================================================
# @@processName@@ - servis ayarlari (uniQue-bpm-converter tarafindan uretildi)
# Surec motoru, veritabani, guvenlik ve servis cagri (work item handler) ayarlari
# ark-bpm-springboot kutuphanelerinden gelir; anahtar adlari icin ark-bpm dokumantasyonuna bakin.
# Burada yalnizca bu surece ozel bilgiler var.
# =====================================================================
server.port=8090

# ---- Servis gorevleri
# BPMN servis gorevleri drools:taskName="@@taskName@@" ile ark-bpm handler'ina gider
# (@@handlerClassDoc@@). Her gorev su parametreleri tasir:
#   ProgramID, ActivityName, @@dataParam@@ (surec konteyneri) -> donus: @@dataParam@@, @@errorResult@@
# Bu surecin ProgramID'leri:
@@programList@@
