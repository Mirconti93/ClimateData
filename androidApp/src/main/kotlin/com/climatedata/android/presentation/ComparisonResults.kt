package com.climatedata.android.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.climatedata.domain.model.*

const val SERIES_PAGE_SIZE = 20
val WEATHER_ATTRIBUTIONS = listOf(
    "Open-Meteo" to "https://open-meteo.com/",
    "ERA5 / Copernicus" to "https://cds.climate.copernicus.eu/datasets/reanalysis-era5-single-levels",
    "CC BY 4.0" to "https://creativecommons.org/licenses/by/4.0/",
    "GeoNames" to "https://www.geonames.org/",
)
fun retrievalErrorText(error: RetrievalError): String = when (error) {
    RetrievalError.NETWORK -> "errore di rete"
    RetrievalError.TIMEOUT -> "tempo di attesa esaurito"
    RetrievalError.RATE_LIMITED -> "limite temporaneo del servizio"
    RetrievalError.SERVICE -> "servizio non disponibile"
    RetrievalError.MALFORMED_RESPONSE -> "risposta non interpretabile"
    RetrievalError.INVALID_PROVIDER_REQUEST -> "richiesta rifiutata dal servizio"
}
fun weatherConditionLabel(condition: WeatherCondition?): String = when (condition) {
    null -> "non disponibile"
    WeatherCondition.UNKNOWN -> "sconosciuta"
    WeatherCondition.CLEAR_SKY -> "cielo sereno"
    WeatherCondition.MAINLY_CLEAR -> "prevalentemente sereno"
    WeatherCondition.PARTLY_CLOUDY -> "parzialmente nuvoloso"
    WeatherCondition.OVERCAST -> "coperto"
    WeatherCondition.FOG -> "nebbia"
    WeatherCondition.DEPOSITING_RIME_FOG -> "nebbia con brina"
    WeatherCondition.LIGHT_DRIZZLE -> "pioviggine debole"
    WeatherCondition.MODERATE_DRIZZLE -> "pioviggine moderata"
    WeatherCondition.DENSE_DRIZZLE -> "pioviggine intensa"
    WeatherCondition.LIGHT_FREEZING_DRIZZLE -> "pioviggine gelata debole"
    WeatherCondition.DENSE_FREEZING_DRIZZLE -> "pioviggine gelata intensa"
    WeatherCondition.SLIGHT_RAIN -> "pioggia debole"
    WeatherCondition.MODERATE_RAIN -> "pioggia moderata"
    WeatherCondition.HEAVY_RAIN -> "pioggia intensa"
    WeatherCondition.LIGHT_FREEZING_RAIN -> "pioggia gelata debole"
    WeatherCondition.HEAVY_FREEZING_RAIN -> "pioggia gelata intensa"
    WeatherCondition.SLIGHT_SNOWFALL -> "neve debole"
    WeatherCondition.MODERATE_SNOWFALL -> "neve moderata"
    WeatherCondition.HEAVY_SNOWFALL -> "neve intensa"
    WeatherCondition.SNOW_GRAINS -> "granuli di neve"
    WeatherCondition.SLIGHT_RAIN_SHOWERS -> "rovesci deboli"
    WeatherCondition.MODERATE_RAIN_SHOWERS -> "rovesci moderati"
    WeatherCondition.VIOLENT_RAIN_SHOWERS -> "rovesci violenti"
    WeatherCondition.SLIGHT_SNOW_SHOWERS -> "rovesci di neve deboli"
    WeatherCondition.HEAVY_SNOW_SHOWERS -> "rovesci di neve intensi"
    WeatherCondition.THUNDERSTORM -> "temporale"
    WeatherCondition.THUNDERSTORM_WITH_SLIGHT_HAIL -> "temporale con grandine debole"
    WeatherCondition.HEAVY_THUNDERSTORM -> "temporale intenso"
    WeatherCondition.THUNDERSTORM_WITH_HEAVY_HAIL -> "temporale con grandine intensa"
}
fun metricLabel(metric: DailyMetricDescriptor): String = when (metric.id) {
    KnownDailyMetrics.mean.id -> "Temperatura media"
    KnownDailyMetrics.maximum.id -> "Temperatura massima"
    KnownDailyMetrics.minimum.id -> "Temperatura minima"
    KnownDailyMetrics.weather.id -> "Meteo"
    else -> metric.sourceKey
}

fun metricValueText(metric: DailyMetricDescriptor, weather: DailyWeather?): String {
    val value = weather?.metrics?.get(metric.id)?.value
    if (value == null || value == DailyMetricValue.Missing) return "non disponibile"
    if (value == DailyMetricValue.Uninterpretable) return "dato non interpretabile"
    if (metric.id == KnownDailyMetrics.weather.id) return weatherConditionLabel(weather?.condition)
    val text = when (value) {
        is DailyMetricValue.Number -> value.value.toString()
        is DailyMetricValue.Text -> value.value
        is DailyMetricValue.Code -> value.value.toString()
        is DailyMetricValue.DateTime -> value.value.toString()
        else -> error("Missing values handled above")
    }
    return "$text ${metric.unit ?: "(unità non specificata)"}"
}

fun comparisonRowText(snapshot: ComparisonSnapshot, series: SeriesDescriptor, position: CalendarPosition,
    metric: DailyMetricDescriptor = KnownDailyMetrics.mean): List<String> {
    val day = snapshot.day(series.offset, position)
    val years = if (series.startYear == series.endYear) "${series.startYear}" else "${series.startYear}–${series.endYear}"
    val status = when (day.status) {
        null -> if (day.isLoading) "Caricamento" else "Non ancora caricato"
        CellStatus.AVAILABLE -> "Dati disponibili"
        CellStatus.MISSING -> "Dato non disponibile"
        CellStatus.NOT_APPLICABLE -> "Giorno non applicabile"
        CellStatus.OUT_OF_COVERAGE -> "Fuori copertura ERA5"
        CellStatus.PENDING_PUBLICATION -> "Non disponibile: possibile ritardo di pubblicazione"
        CellStatus.FAILED -> "Recupero non riuscito: ${day.error?.let(::retrievalErrorText)}"
    }
    val available = day.status == CellStatus.AVAILABLE || day.status == CellStatus.MISSING
    val value = if (available) metricValueText(metric, day.weather) else "non disponibile"
    return buildList {
        add("${if (series.isReference) "Riferimento" else "Storico"} $years")
        add(day.date?.toString() ?: "Data nominale ${position.day}/${position.month}: non applicabile")
        add(if (available) "${metricLabel(metric)}: $value" else "${metricLabel(metric)}: $value · $status")
        day.provenance?.let {
            add("Open-Meteo · ERA5 · rianalisi su griglia, non stazione locale")
            add("Coordinate richieste: ${it.requestedCoordinates.latitude}, ${it.requestedCoordinates.longitude}; griglia: ${it.gridCoordinates.latitude}, ${it.gridCoordinates.longitude}; fuso: ${it.timeZoneId}")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComparisonResults(state: ClimateUiState, onIntent: (ClimateIntent) -> Unit, onOpenLink: (String) -> Unit) {
    if (state.submittedQuery == null) return
    val snapshot = state.snapshot
    val status = when {
        state.comparisonLoading -> "Caricamento: finestre concluse ${snapshot?.completedWindows ?: 0}/${snapshot?.totalWindows ?: "…"}"
        snapshot == null -> "Confronto non ancora caricato"
        snapshot.isPartial -> "Risultati parziali: alcune misure o finestre sono indisponibili"
        snapshot.hasIncompleteData -> "Confronto incompleto: controlla i motivi di indisponibilità"
        else -> "Confronto completato"
    }
    Text(status, Modifier.testTag("comparison_status").semantics { liveRegion = LiveRegionMode.Polite })
    val errors = snapshot?.windows?.mapNotNull { (it.result as? WeatherLoadResult.Failure)?.error }?.distinct().orEmpty()
    if (errors.isNotEmpty()) Text("Recupero non riuscito: ${errors.joinToString { retrievalErrorText(it) }}",
        Modifier.testTag("comparison_errors").semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
    if (snapshot != null && snapshot.windows.any { it.result == null || it.result is WeatherLoadResult.Failure }) {
        Button(onClick = { onIntent(ClimateIntent.Retry) }, enabled = !state.comparisonLoading, modifier = Modifier.testTag("comparison_retry")) { Text("Riprova finestre fallite") }
    }
    val position = state.position
    if (snapshot != null && position != null) {
        val reference = snapshot.plan.dateAt(0, position)
        Text("Giorno di confronto: ${reference ?: "${position.day}/${position.month}, anno relativo ${position.yearOffset}, non applicabile al riferimento"}", Modifier.testTag("comparison_position"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onIntent(ClimateIntent.PreviousDay) }, enabled = state.positionHistory.isNotEmpty(), modifier = Modifier.weight(1f).testTag("comparison_previous_day")) { Text("Giorno prima") }
            Button(onClick = { onIntent(ClimateIntent.NextDay) }, enabled = snapshot.plan.positionPage(position, 1).isNotEmpty(), modifier = Modifier.weight(1f).testTag("comparison_next_day")) { Text("Giorno dopo") }
        }
        val selected = state.metricCatalog.indexOfFirst { it.id == state.selectedMetricId }.coerceAtLeast(0)
        val metric = state.metricCatalog[selected]
        ScrollableTabRow(selectedTabIndex = selected, edgePadding = 0.dp, modifier = Modifier.fillMaxWidth().testTag("comparison_metric_tabs")) {
            state.metricCatalog.forEachIndexed { index, descriptor ->
                key(descriptor.id) {
                    Tab(selected = index == selected,
                        onClick = { onIntent(ClimateIntent.SelectMetric(descriptor.id)) },
                        modifier = Modifier.testTag("comparison_metric_${descriptor.id}"),
                        text = { Text(metricLabel(descriptor)) })
                }
            }
        }
        Text(metricLabel(metric), Modifier.testTag("comparison_metric_heading").semantics { heading() },
            style = MaterialTheme.typography.titleMedium)
        val series = snapshot.plan.seriesPage(state.seriesOffset, SERIES_PAGE_SIZE)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onIntent(ClimateIntent.PreviousYears) }, enabled = state.seriesOffset > 0,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("comparison_previous_years")) {
                Icon(PageChevron, "Pagina precedente", Modifier.rotate(180f))
            }
            Text(seriesPageLabel(state.seriesOffset, snapshot.plan.seriesCount),
                Modifier.weight(1f).testTag("comparison_year_page").semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center)
            IconButton(onClick = { onIntent(ClimateIntent.NextYears) }, enabled = state.seriesOffset + series.size < snapshot.plan.seriesCount,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("comparison_next_years")) {
                Icon(PageChevron, "Pagina successiva")
            }
        }
        val locale = LocalConfiguration.current.locales[0]
        series.forEach { descriptor ->
            val row = compactResultRow(snapshot, descriptor, position, metric, locale)
            Card(Modifier.fillMaxWidth().testTag("comparison_series_${descriptor.offset}")
                .semantics(mergeDescendants = true) { contentDescription = row.accessible }) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(0.45f)) {
                        Text(row.date, Modifier.testTag("comparison_date_${descriptor.offset}"))
                        if (row.reference) Text("Riferimento", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(row.value, Modifier.weight(0.55f).testTag("comparison_value_${descriptor.offset}"))
                }
            }
        }
    }
    snapshot?.windows?.mapNotNull { (it.result as? WeatherLoadResult.Success)?.provenance }?.distinctBy { Triple(it.requestedCoordinates, it.gridCoordinates, it.timeZoneId) }?.forEach {
        Text("Coordinate richieste: ${it.requestedCoordinates.latitude}, ${it.requestedCoordinates.longitude}; griglia: ${it.gridCoordinates.latitude}, ${it.gridCoordinates.longitude}; fuso: ${it.timeZoneId}", Modifier.testTag("comparison_provenance"))
    }
    Text("Fonte meteo: Open-Meteo. Dataset ERA5 di rianalisi su griglia, non misure di una stazione locale.", Modifier.testTag("comparison_source"))
    WEATHER_ATTRIBUTIONS.forEachIndexed { index, (label, url) ->
        TextButton(onClick = { onOpenLink(url) }, modifier = Modifier.testTag("comparison_source_$index").semantics { contentDescription = "Apri $label: $url" }) { Text(label) }
    }
    Text("Informativa: nomi cercati e coordinate sono inviati a Open-Meteo tramite HTTPS. Nuove interrogazioni richiedono rete. Nessun backend o credenziale nel client. Uso personale/non commerciale; attribuzioni Open-Meteo, ERA5/Copernicus, CC BY 4.0 e GeoNames.", Modifier.testTag("comparison_privacy"))
}
