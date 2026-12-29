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


## Licencia y atribuciones

GlowTube se distribuye bajo GNU GPL versión 3 (GPL-3.0). Las modificaciones y las versiones distribuidas deben acompañarse del código fuente correspondiente y conservar los avisos de licencia.

El proyecto es independiente y no está afiliado ni respaldado por Flow, NewPipe, LibreTube, TeamNewPipe ni YouTube. Los nombres y marcas pertenecen a sus respectivos titulares. No se reutiliza el nombre ni la identidad visual de esos proyectos.

La integración futura de componentes de terceros incluirá sus avisos de copyright, licencias y versiones exactas. La licencia GPL no significa que se haya copiado código de esos proyectos: las referencias de arquitectura se documentan por separado.
