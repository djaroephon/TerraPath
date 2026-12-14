# TerraPath — Native Android Offline Hiking & Topography Tracker

**TerraPath** adalah aplikasi Android native (Kotlin + Jetpack Compose) berdesain **AMOLED Dark Mode** untuk navigasi topografi offline, perekaman jalur GNSS di latar belakang, deteksi keluar jalur (Off-Trail Alert) berbasis **JTS Topology Suite**, penandaan titik penting (Waypoint + CameraX), ekspor/berbagi `.gpx` offline, dan daftar logistik pendakian.

---

## Arsitektur & Tech Stack

| Lapisan | Teknologi | Implementasi di Proyek |
|---|---|---|
| Bahasa & UI | Kotlin + Jetpack Compose (AMOLED Dark) | `ui/theme/`, `ui/map/`, `ui/tracks/`, `ui/offlinemaps/`, `ui/gear/` |
| Arsitektur | MVVM + Clean Architecture + Hilt | `domain/`, `data/`, `service/`, `di/` |
| Concurrency | Kotlin Coroutines + `StateFlow` | `RecordingSessionManager`, `MapViewModel`, `TrackRecorderService` |
| Rendering Peta | MapLibre Native Android SDK `11.8.0` | `MapScreen.kt` (GeoJsonSource 60 FPS + Style v8) |
| Peta Offline | **PMTiles** (`pmtiles://file://`) & **MBTiles** (Loopback SQLite Server) | `OfflineMapStyleBuilder.kt`, `MbTilesLocalServer.kt`, `MapPackDownloader.kt` |
| Database Lokal | Room (SQLite) — 5 tabel | `TerraPathDatabase.kt` (`tracks`, `track_points`, `waypoints`, `offline_maps`, `gear_checklists`) |
| Background GPS | Foreground Service + `FusedLocationProviderClient` | `TrackRecorderService.kt` (interval 3–5s, filter akurasi `< 20m` & perpindahan `>= 5m`) |
| Sensor Tambahan | `SensorManager` (Magnetometer + Barometer) | `SensorTelemetryManager.kt` (Kompas + Kalibrasi MDPL) |
| GIS & GPX | JTS Topology Suite `1.20.0` + GPX 1.1 Parser/Exporter | `OffTrailDetector.kt` (`> 35m` selama 2x pembacaan), `GpxParserExporter.kt`, `GeoMath.kt` |
| Kamera & Berbagi | CameraX + `FileProvider` | `CameraCaptureScreen.kt`, `PhotoCompressionHelper.kt`, `GpxShareHelper.kt` |
| Cloud Sync (Opsional) | Abstraksi `CloudSyncRepository` | Siap dihubungkan ke **Laravel 12** atau **Supabase (PostgreSQL + PostGIS)** |

---

## Struktur Modul Utama

```text
app/src/main/java/com/terrapath/app/
├── TerraPathApp.kt                 # Hilt + MapLibre init + Notification Channels
├── MainActivity.kt                 # AMOLED Compose host + Runtime permissions
├── di/                             # DatabaseModule, RepositoryModule, EngineModule
├── domain/
│   ├── model/                      # Track, TrackPoint, Waypoint, OfflineMapPack, GearItem, Telemetry
│   ├── repository/                 # Kontrak repository + CloudSyncRepository
│   └── gis/                        # GeoMath, TrackPointFilter, OffTrailDetector (JTS), GpxParserExporter
├── data/
│   ├── local/                      # TerraPathDatabase + 5 Entity + 5 DAO
│   ├── repository/                 # Implementasi Room & katalog gunung offline-first
│   └── map/                        # MbTilesLocalServer, OfflineMapStyleBuilder, MapPackDownloader
├── service/                        # TrackRecorderService, RecordingSessionManager, OffTrailAlertNotifier, SensorTelemetryManager
├── util/                           # GpxShareHelper (FileProvider), PhotoCompressionHelper
└── ui/                             # Theme AMOLED, NavHost, MapScreen, WaypointDialog, CameraCaptureScreen, TracksScreen, OfflineMapsScreen, GearChecklistScreen
```

---

## Cara Membuka & Build di Android Studio

1. Buka folder `c:\TerraPath` di **Android Studio Ladybug / Meerkat** atau lebih baru (dengan JDK 17 & Android SDK 35).
2. Biarkan Gradle Sync selesai mengunduh dependensi dari `gradle/libs.versions.toml`.
3. Jalankan unit test GIS/GPX:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. Pasang ke perangkat Android fisik (disarankan perangkat fisik agar GNSS, Magnetometer, Barometer, CameraX, dan Vibrator berfungsi penuh):
   ```bash
   ./gradlew installDebug
   ```

---

## Cara Menggunakan Peta Offline (.MBTiles / .PMTiles) & Off-Trail Alert

1. **Peta Offline**: Buka tab **Peta Offline** → ketuk **Impor File `.MBTiles` / `.PMTiles` Lokal** (atau unduh dari katalog gunung setelah menghubungkan URL server peta Anda) → ketuk **Aktifkan Peta Ini**.
   - File `.pmtiles` dirender langsung oleh MapLibre Native via protokol `pmtiles://file://`.
   - File `.mbtiles` (SQLite) disajikan secara lokal oleh `MbTilesLocalServer` di `127.0.0.1` tanpa akses internet.
2. **Off-Trail Alert**: Di tab **Peta**, ketuk **Muat GPX** di kanan atas untuk memilih file `.gpx` referensi (atau pilih dari riwayat di tab **Riwayat → Referensi**). Saat perekaman aktif, jika posisi melenceng `> 35 meter` selama 2 pembacaan berturut-turut, ponsel akan bergetar dengan pola darurat & membunyikan peringatan meski di dalam saku.
3. **Ekspor GPX Offline**: Setelah menekan **Selesai**, buka tab **Riwayat** → ketuk **Ekspor GPX** untuk membagikan file `.gpx` langsung lewat WhatsApp, Bluetooth, atau Nearby Share.
