# MotoHUD

HUD de navegación para moto y coche basado en GPS, con mapa OpenStreetMap interactivo para elegir destino.

## Cómo abrir y compilar

1. Abre la carpeta del proyecto en **Android Studio Panda 2025.3.4** (o superior)
2. Espera al Gradle Sync (descarga AGP 9.2, Kotlin 2.2.10, Gradle 9.4.1, Compose, OSMDroid)
3. Conecta tu móvil con USB Debugging activado, o crea un emulador (API 26+)
4. Pulsa **Run ▶**

Para generar un APK firmado de release:
- **Build → Generate Signed App Bundle / APK → APK → Release**

El APK estará en `app/build/outputs/apk/release/app-release.apk`.

## Características

- Velocímetro grande con cambio de color al superar el límite
- Flecha de maniobra actual estilo OsmAnd (sólida, blanca, grande)
- Flecha del siguiente giro (amarilla, pequeña)
- Altitud y desnivel en tiempo real con suavizado
- Límite de velocidad estilo señal vial española
- Indicador de fix GPS
- Modo inmersivo a pantalla completa, pantalla siempre encendida
- Servicio en primer plano: GPS sigue activo aunque apagues la pantalla
- Anuncios por voz (TTS) de las maniobras a 80–250m
- Sistema de hazards (radares, curvas peligrosas) con aviso por voz

## Selección de destino

Tres formas de planificar la ruta (botón **R** en el HUD):

### 1. Mapa OSM interactivo (recomendado)
Pulsa "Elegir destino en el mapa" y se abre un mapa OpenStreetMap dentro de la app. Toca cualquier punto para colocar un marcador, luego "Confirmar". Los tiles del mapa se descargan online la primera vez (carga rápida con WiFi) y después funcionan offline desde la caché. La caché está en `/Android/data/com.motohud/files/osmdroid/tiles/`.

### 2. Coordenadas manuales
Introduce latitud y longitud directamente.

### 3. Importar GPX
Carga un archivo `.gpx` desde el almacenamiento. Soporta:
- `<trk>` (tracks grabados)
- `<rte>` (rutas planificadas)
- `<wpt>` (waypoints, fallback)

## Arquitectura

```
app/src/main/java/com/motohud/
├── data/
│   └── NavigationState.kt
├── location/
│   └── GpsTracker.kt
├── navigation/
│   ├── RouteEngine.kt          Interfaz para motores de ruta
│   ├── DemoRouteEngine.kt      Motor sintético (cubre todos los giros)
│   ├── NavigationEngine.kt     Avance por legs / GPX según GPS
│   ├── NavigationService.kt    Foreground service (GPS + WakeLock + TTS)
│   ├── GpxImporter.kt          Parser GPX nativo (XmlPullParser)
│   └── Hazards.kt              Repositorio de radares/curvas peligrosas
├── maps/
│   └── MapDownloader.kt        Descarga .pbf desde Geofabrik (futuro)
├── ui/
│   ├── HudScreen.kt            Pantalla principal HUD
│   ├── HudViewModel.kt         Bridge Service ↔ UI
│   ├── RoutePlannerScreen.kt   Planificador (mapa + coords + GPX)
│   ├── theme/Theme.kt
│   ├── components/
│   │   └── ManeuverArrow.kt    Flechas estilo OsmAnd (paths sólidos)
│   └── map/
│       └── MapSelectActivity.kt OSMDroid map para elegir destino
├── MainActivity.kt
├── PermissionScreen.kt
└── MotoHudApp.kt
```

## Flechas estilo OsmAnd

Las flechas se dibujan como **paths cerrados rellenos sólidos**, no como líneas con puntas separadas. Cada maniobra es una única figura con:
- Cuerpo grueso (rectangular o curvado)
- Cabeza triangular más ancha que el cuerpo
- Todo en un único `Path` cerrado y relleno

Esto evita problemas de superposición y produce flechas visualmente consistentes a cualquier tamaño.

## Mapa offline

OSMDroid descarga tiles de OpenStreetMap automáticamente y las cachea. La primera vez que usas el mapa en una zona necesitas internet; después funciona offline. La caché vive en:
```
/Android/data/com.motohud/files/osmdroid/tiles/
```

Para uso 100% offline desde el primer momento, OSMDroid soporta archivos `.mbtiles` o `.sqlite` pre-renderizados. Puedes obtenerlos con:
- [Mobile Atlas Creator](http://mobac.sourceforge.net/) (descarga tiles de un área)
- Cualquier servicio que genere mbtiles de OSM

Los archivos `.osm.pbf` (datos OSM crudos) **no son tiles renderizados** — no se pueden mostrar directamente como mapa.

## Versionado

| Componente | Versión |
|---|---|
| AGP | 9.2.0 |
| Kotlin | 2.2.10 |
| Gradle | 9.4.1 |
| compileSdk | 35 |
| minSdk | 26 (Android 8.0) |
| OSMDroid | 6.1.20 |

## Decisiones de diseño

- **Sin GraphHopper**: requiere `javax.lang.model` que no existe en Android. Sustituido por interfaz `RouteEngine` + `DemoRouteEngine`.
- **Sin JPX**: requiere `javax.xml.stream` que no existe en Android. Sustituido por parser GPX casero con `XmlPullParser` nativo.
- **OSMDroid en lugar de Mapsforge**: Mapsforge requiere archivos `.map` específicos y tiene API frágil. OSMDroid trabaja con tiles standard, está mucho mejor mantenido y es más sencillo.

## Notas de uso

- Conecta el móvil al cargador en moto: GPS + pantalla + tiles consumen mucha batería
- Soporte de manillar con buena visibilidad directa
- Fija el brillo al máximo (sol directo)
- Crash logs en `/Android/data/com.motohud/files/crash_log.txt`
