# Integración de clima (Open-Meteo) — Persona B

P-04, P-05 y P-06 en `feature/weather`. Este documento resume lo que el integrador necesita en P-13.

## Proveedor y política

- Open-Meteo Forecast API, `GET https://api.open-meteo.com/v1/forecast`, sin API Key (uso no comercial;
  límites 600/min, 5 000/h, 10 000/día por IP). Parámetros: `latitude`, `longitude`,
  `hourly=temperature_2m,precipitation_probability,weather_code,wind_speed_10m`, `timezone=America/La_Paz`,
  `forecast_days=7`, `temperature_unit=celsius`, `wind_speed_unit=kmh`.
- Datos CC BY 4.0: `WeatherCard` muestra siempre "Weather data by Open-Meteo.com" con enlace junto al dato.
- Coordenadas normalizadas a 3 decimales (≈110 m) para la petición y la clave de caché (`-16.496,-68.134`).
- Caché `weather.db` (`weather_cache` + `weather_cache_state`): vigencia 60 min, retención 7 días. Un fallo de red
  conserva la caché y la UI la marca como desactualizada. Limpiar esta base nunca toca `vamospues.db`.
- Los lobbies privados nunca envían coordenadas a Open-Meteo (`ConsultaClima.esPublica = false`).

## Firmas

```kotlin
// model
data class Pronostico(fechaHora: LocalDateTime, latitud: Double, longitud: Double,
    temperaturaCelsius: Double?, probabilidadPrecipitacion: Int?, codigoWmo: Int?, vientoKmH: Double?)
enum class CondicionClimatica(codigoWmo: Int, descripcion: String, grupo: GrupoClima)
val ZONA_PRONOSTICO: ZoneId // America/La_Paz

// data
class WeatherRemoteDataSource(api: WeatherApiService) { companion object { fun crear() } }
class WeatherRepository(dao: WeatherCacheDao, remote: WeatherRemoteDataSource, reloj: Clock = Clock.systemUTC()) {
    fun observarPronosticos(latitud: Double, longitud: Double): Flow<Resultado<WeatherCache>>
    suspend fun actualizarPronosticos(latitud: Double, longitud: Double, forceRefresh: Boolean = false): Resultado<List<Pronostico>>
}
VamosPuesDependencias.obtener(context).weatherRepository // instancia compartida

// ui/screens/detalle
data class ConsultaClima(latitud: Double, longitud: Double, fechaHora: LocalDateTime, esPublica: Boolean,
    zona: ZoneId = ZONA_PRONOSTICO) { companion object { fun desde(lobby: Lobby, zona: ZoneId = ZONA_PRONOSTICO) } }
class WeatherViewModel(repository: WeatherRepository, reloj: Clock = Clock.systemUTC()) : ViewModel() {
    val uiState: StateFlow<WeatherUiState>
    fun cargar(consulta: ConsultaClima?)   // idempotente para la misma consulta; cancela la anterior al cambiar
    fun reintentar()                       // fuerza actualización
    companion object { val Factory }
}
@Composable fun WeatherSection(state: WeatherUiState, onReintentar: () -> Unit, modifier: Modifier = Modifier)

// ui/components (reutilizable, sin ViewModel)
@Composable fun WeatherCard(pronostico: Pronostico?, modifier: Modifier = Modifier, cargando: Boolean = false,
    actualizadoEnMillis: Long? = null, desactualizado: Boolean = false, mensajeNoDisponible: String? = null,
    error: String? = null, onReintentar: (() -> Unit)? = null)

// DetalleLobbyScreen: nuevo parámetro opcional al final, debajo de UbicacionBlock
clima: (@Composable () -> Unit)? = null
```

## Conexión pendiente en P-13 (no hecha en esta rama)

`DetalleGraph` sigue el flujo de demostración y `DetalleUiState`/`DetalleLobbyUi` no tienen coordenadas ni
fecha estructurada. No se extrae la fecha del `resumen` formateado. En P-13:

1. Que `DetalleViewModel` exponga el `Lobby` persistido (o directamente `ConsultaClima.desde(lobby)`) a partir de
   `LobbiesRepository.observarLobby(id)`, solo cuando el usuario actual está autorizado a ver ese lobby.
2. En `DetalleGraph`:

```kotlin
val climaVm: WeatherViewModel = viewModel(factory = WeatherViewModel.Factory)
val clima by climaVm.uiState.collectAsStateWithLifecycle()
LaunchedEffect(consultaClima) { climaVm.cargar(consultaClima) } // null => tarjeta oculta
DetalleLobbyScreen(
    /* parámetros actuales */,
    clima = { WeatherSection(state = clima, onReintentar = climaVm::reintentar) },
)
```

3. En modo demo pasar `consultaClima = null` (o no pasar `clima`): no usar `FakeData` para pedir clima real.

## Pruebas

- Unitarias (`testDebugUnitTest`): `WeatherRemoteDataSourceTest` (MockWebServer + fixtures en
  `src/test/resources/fixtures/open-meteo`), `WeatherCacheTest`, `ConsultaClimaTest`.
- Consulta real opcional: `VAMOSPUES_OPENMETEO_LIVE=true` ejecuta `WeatherRemoteLiveTest` (Plaza Murillo, La Paz).
- Instrumentadas (`connectedDebugAndroidTest`): `WeatherDatabaseTest`, `WeatherRepositoryTest`, `WeatherViewModelTest`.
