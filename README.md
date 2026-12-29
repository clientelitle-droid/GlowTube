# GlowTube

Cliente Android independiente para vídeo y música, desarrollado en Kotlin.

## Funciones de esta etapa
- Reproductor Media3 en servicio de primer plano con sesión multimedia y controles del sistema.
- Reproducción de enlaces directos de audio/vídeo en segundo plano.
- Shorts ocultos por defecto con interruptor global de preferencia.
- Historial local de enlaces reproducidos.
- Favoritos locales.
- Temporizador de apagado de reproducción.
- Búsqueda web como alternativa provisional; la extracción integrada de YouTube aún no está incluida.

## Compatibilidad
Android 6.0 (API 23) o superior. Android 5.1/API 22 necesita una adaptación específica.

## Construcción
GitHub Actions ejecuta `gradle assembleDebug` y publica el APK como artefacto.

Build validation checkpoint: 0.3.0
