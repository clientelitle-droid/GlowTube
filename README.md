# GlowTube

Cliente Android independiente para vídeo y música, desarrollado en Kotlin.

## Objetivos
- Interfaz ligera y sin publicidad propia ni rastreadores añadidos.
- Reproducción de audio/vídeo y controles multimedia en segundo plano.
- Shorts ocultos por defecto con opción global.
- Historial, favoritos, listas y temporizador.
- Construcción reproducible mediante GitHub Actions.

## Estado
Etapa 1: estructura Android inicial y compilación CI.

La extracción de contenido y las funciones completas del reproductor se incorporarán en etapas posteriores, después de validar la base de compilación.

## Compilar
GitHub Actions ejecuta gradle assembleDebug en cada push a main y publica el APK como artefacto.

## Compatibilidad inicial
Android 6.0 (API 23) o superior. Android 5.1/API 22 queda fuera de esta primera base y requerirá una evaluación específica.


CI validation trigger: 2026-12-29T15:21:10.721Z
