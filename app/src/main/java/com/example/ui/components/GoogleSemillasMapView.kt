package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.SemillaGeo
import com.example.model.SemillaLogoStyle
import com.example.model.SemillaRankingItem
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.MidnightNavy
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.launch

/**
 * Mapa oficial de Google Maps SDK para Android (`maps-compose`), centrado en
 * Atiquizaya, Turín, San Lorenzo, Llano Doña María y Ahuachapán.
 */
@Composable
fun GoogleSemillasMapView(
    rankedSemillas: List<SemillaRankingItem>,
    selectedSemillaId: String?,
    pickedCoordinates: Pair<Double, Double>?,
    pickModeEnabled: Boolean,
    focusTarget: MapFocusTarget?,
    onMarkerClick: (String) -> Unit,
    onMapTap: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
    historicalPins: List<HistoricalDecisionPin> = emptyList(),
    onHistoricalPinClick: (String) -> Unit = {},
    logoStyle: SemillaLogoStyle = SemillaLogoStyle.SEMILLA
) {
    val scope = rememberCoroutineScope()
    val defaultLatLng = remember {
        LatLng(SemillaGeo.DEFAULT_CENTER_LAT, SemillaGeo.DEFAULT_CENTER_LNG)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            defaultLatLng,
            SemillaGeo.DEFAULT_CENTER_ZOOM.toFloat()
        )
    }

    var mapType by remember { mutableStateOf(MapType.NORMAL) }
    var showLayersMenu by remember { mutableStateOf(false) }
    var mapReadyToMount by remember { mutableStateOf(false) }
    val pulseState = rememberSemillaPulseState()

    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        mapReadyToMount = true
    }

    val mapProperties = remember(mapType) {
        MapProperties(
            mapType = mapType,
            isBuildingEnabled = true,
            isTrafficEnabled = false
        )
    }
    val mapUiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = true,
            compassEnabled = true,
            mapToolbarEnabled = true,
            rotationGesturesEnabled = true,
            scrollGesturesEnabled = true,
            tiltGesturesEnabled = true,
            zoomGesturesEnabled = true
        )
    }
    val showZonePresets by remember {
        derivedStateOf { cameraPositionState.position.zoom < 13.5f }
    }

    LaunchedEffect(focusTarget?.requestId, mapReadyToMount) {
        if (!mapReadyToMount) return@LaunchedEffect
        val target = focusTarget ?: return@LaunchedEffect
        if (SemillaGeo.isValidCoordinates(target.latitude, target.longitude)) {
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(
                    LatLng(target.latitude, target.longitude),
                    target.zoom.toFloat().coerceIn(8f, 20f)
                ),
                durationMs = 550
            )
        }
    }

    Box(modifier = modifier.fillMaxSize().background(MidnightNavy).testTag("google_maps_container")) {
        if (!mapReadyToMount) {
            CircularProgressIndicator(
                color = AzurePrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
            )
            return@Box
        }

        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            contentPadding = PaddingValues(bottom = 180.dp, top = 8.dp),
            onMapClick = { latLng ->
                if (pickModeEnabled && SemillaGeo.isValidCoordinates(latLng.latitude, latLng.longitude)) {
                    onMapTap(latLng.latitude, latLng.longitude)
                }
            }
        ) {
            // Marcadores discretos de referencia para los 5 municipios cuando no hay zoom muy cercano
            if (showZonePresets) {
                SemillaGeo.ZONE_PRESETS.forEach { preset ->
                    val presetState = remember(preset.id) {
                        MarkerState(position = LatLng(preset.latitude, preset.longitude))
                    }
                    Marker(
                        state = presetState,
                        title = preset.name,
                        snippet = "Zona de referencia",
                        alpha = 0.65f,
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                    )
                }
            }

            // Marcadores personalizados con el logo oficial de cada Semilla
            rankedSemillas.forEach { item ->
                val s = item.semilla
                if (!SemillaGeo.isValidCoordinates(s.latitude, s.longitude)) return@forEach

                val isSelected = s.id == selectedSemillaId
                val isTop = item.rank == 1 && item.total > 0
                val markerState = remember(s.id, s.latitude, s.longitude) {
                    MarkerState(position = LatLng(s.latitude, s.longitude))
                }

                MarkerComposable(
                    keys = arrayOf<Any>(s.id, s.name, item.total, item.rank, s.active, isSelected, logoStyle.value),
                    state = markerState,
                    anchor = Offset(0.5f, 0.33f),
                    title = s.name,
                    snippet = "${s.zone} · Total: ${item.total}",
                    zIndex = if (isSelected) 3f else if (isTop) 2f else 1f,
                    onClick = {
                        onMarkerClick(s.id)
                        true
                    }
                ) {
                    SemillaLogoBadge(
                        name = s.name,
                        total = item.total,
                        isSelected = isSelected,
                        isTop = isTop,
                        isActive = s.active,
                        logoStyle = logoStyle
                    )
                }
            }

            // Pines históricos de registros cuya Semilla cambió de coordenadas posteriormente
            historicalPins.forEach { pin ->
                if (!SemillaGeo.isValidCoordinates(pin.latitude, pin.longitude)) return@forEach
                val pinState = remember(pin.decisionId, pin.latitude, pin.longitude) {
                    MarkerState(position = LatLng(pin.latitude, pin.longitude))
                }
                Marker(
                    state = pinState,
                    title = "${pin.personName} (Histórico)",
                    snippet = "Semilla original: ${pin.semillaName}",
                    alpha = 0.85f,
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET),
                    onClick = {
                        onHistoricalPinClick(pin.decisionId)
                        true
                    }
                )
            }

            // Pin de ubicación seleccionada manualmente
            pickedCoordinates?.let { (lat, lng) ->
                if (SemillaGeo.isValidCoordinates(lat, lng)) {
                    val pickedState = remember(lat, lng) {
                        MarkerState(position = LatLng(lat, lng))
                    }
                    Marker(
                        state = pickedState,
                        title = "Nueva ubicación",
                        snippet = "${SemillaGeo.formatCoord(lat)}, ${SemillaGeo.formatCoord(lng)}",
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                    )
                }
            }
        }

        // Capa ligera animada de resplandor azul y ondas pulsantes centradas sobre cada Semilla
        if (rankedSemillas.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                // Leer la posición de cámara en fase de dibujo para seguir el desplazamiento sin recomponer el mapa
                val _camPos = cameraPositionState.position
                val projection = cameraPositionState.projection ?: return@Canvas
                val baseRadiusPx = 22.dp.toPx()

                rankedSemillas.forEach { item ->
                    val s = item.semilla
                    if (!SemillaGeo.isValidCoordinates(s.latitude, s.longitude)) return@forEach
                    val pt = runCatching {
                        projection.toScreenLocation(LatLng(s.latitude, s.longitude))
                    }.getOrNull() ?: return@forEach
                    if (pt.x < -120 || pt.x > size.width + 120 || pt.y < -120 || pt.y > size.height + 120) {
                        return@forEach
                    }
                    val isSelected = s.id == selectedSemillaId
                    drawSemillaBluePulse(
                        center = Offset(pt.x.toFloat(), pt.y.toFloat()),
                        baseRadiusPx = if (isSelected) baseRadiusPx * 1.15f else baseRadiusPx,
                        wave1 = pulseState.waveOne.value,
                        wave2 = pulseState.waveTwo.value,
                        heartbeat = pulseState.heartbeat.value,
                        shimmerAngle = pulseState.shimmerAngle.value,
                        isSelected = isSelected,
                        isActive = s.active
                    )
                }
            }
        }

        // Indicador superior izquierdo en modo selección
        if (pickModeEnabled) {
            Surface(
                color = DawnAmber,
                contentColor = MidnightNavy,
                shape = RoundedCornerShape(10.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "Toca el mapa para fijar coordenadas",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Controles de tipo de mapa (Normal / Satélite / Híbrido) y centrar zona
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Box {
                Surface(
                    color = DeepNavySurface.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AzurePrimary.copy(alpha = 0.35f)),
                    shadowElevation = 4.dp,
                    onClick = { showLayersMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("google_map_layers_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Layers,
                            contentDescription = "Tipo de mapa",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = showLayersMenu,
                    onDismissRequest = { showLayersMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Mapa de calles") },
                        onClick = {
                            mapType = MapType.NORMAL
                            showLayersMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Satélite") },
                        onClick = {
                            mapType = MapType.SATELLITE
                            showLayersMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Híbrido (satélite + calles)") },
                        onClick = {
                            mapType = MapType.HYBRID
                            showLayersMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Terreno") },
                        onClick = {
                            mapType = MapType.TERRAIN
                            showLayersMenu = false
                        }
                    )
                }
            }

            Surface(
                color = DeepNavySurface.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AzurePrimary.copy(alpha = 0.35f)),
                shadowElevation = 4.dp,
                onClick = {
                    scope.launch {
                        cameraPositionState.animate(
                            update = CameraUpdateFactory.newLatLngZoom(
                                defaultLatLng,
                                SemillaGeo.DEFAULT_CENTER_ZOOM.toFloat()
                            ),
                            durationMs = 500
                        )
                    }
                },
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.MyLocation,
                        contentDescription = "Centrar zona Ahuachapán",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
