package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SemillaGeo
import com.example.model.SemillaLogoStyle
import com.example.model.SemillaRankingItem
import com.example.ui.theme.AzurePrimary
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.OliveSage
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class MapFocusTarget(
    val latitude: Double,
    val longitude: Double,
    val zoom: Int,
    val requestId: Long
)

/**
 * Pin histórico de un registro guardado cuando la Semilla cambió posteriormente de coordenadas.
 */
data class HistoricalDecisionPin(
    val decisionId: String,
    val personName: String,
    val semillaName: String,
    val latitude: Double,
    val longitude: Double
)

internal val SemillaGlowIce = Color(0xFFBAE6FD)
internal val SemillaGlowSky = Color(0xFF38BDF8)
internal val SemillaGlowAzure = Color(0xFF0EA5E9)
internal val SemillaGlowRoyal = Color(0xFF0284C7)

/**
 * Estado compartido de animación (un solo reloj) para hacer palpitar y brillar en tonos azules
 * todos los marcadores de Semilla de forma fluida.
 */
internal class SemillaPulseState(
    val waveOne: State<Float>,
    val waveTwo: State<Float>,
    val heartbeat: State<Float>,
    val shimmerAngle: State<Float>
)

@Composable
internal fun rememberSemillaPulseState(): SemillaPulseState {
    val transition = rememberInfiniteTransition(label = "semilla_blue_pulse")
    val waveOne = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "semilla_wave_1"
    )
    val waveTwo = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = androidx.compose.animation.core.StartOffset(1100)
        ),
        label = "semilla_wave_2"
    )
    val heartbeat = transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "semilla_heartbeat"
    )
    val shimmerAngle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "semilla_shimmer_angle"
    )
    return remember(waveOne, waveTwo, heartbeat, shimmerAngle) {
        SemillaPulseState(waveOne, waveTwo, heartbeat, shimmerAngle)
    }
}

/**
 * Dibuja el aura azul luminosa, dos ondas expansivas tipo pulso y un anillo giratorio brillante
 * centrado exactamente en [center].
 */
internal fun DrawScope.drawSemillaBluePulse(
    center: Offset,
    baseRadiusPx: Float,
    wave1: Float,
    wave2: Float,
    heartbeat: Float,
    shimmerAngle: Float,
    isSelected: Boolean,
    isActive: Boolean
) {
    val primaryGlow = if (isActive) SemillaGlowSky else Color(0xFF94A3B8)
    val secondaryGlow = if (isActive) SemillaGlowAzure else Color(0xFF64748B)
    val highlightGlow = if (isActive) SemillaGlowIce else Color(0xFFCBD5E1)
    val boost = if (isSelected) 1.22f else 1.0f

    // Resplandor radial luminoso alrededor del perímetro (mantiene nítido el centro del logo)
    val glowRadius = baseRadiusPx * 2.0f * heartbeat * boost
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.38f to Color.Transparent,
            0.50f to primaryGlow.copy(alpha = if (isSelected) 0.58f else 0.40f),
            0.74f to secondaryGlow.copy(alpha = if (isSelected) 0.24f else 0.14f),
            1.0f to Color.Transparent,
            center = center,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = center
    )

    // Ondas expansivas tipo latido / baliza azul
    if (isActive) {
        val r1 = baseRadiusPx * (0.95f + wave1 * 1.25f) * boost
        drawCircle(
            color = primaryGlow.copy(alpha = ((1f - wave1) * if (isSelected) 0.85f else 0.65f).coerceIn(0f, 1f)),
            radius = r1,
            center = center,
            style = Stroke(width = (2.6.dp.toPx() * (1f - wave1 * 0.5f)).coerceAtLeast(1f))
        )

        val r2 = baseRadiusPx * (0.95f + wave2 * 1.25f) * boost
        drawCircle(
            color = highlightGlow.copy(alpha = ((1f - wave2) * if (isSelected) 0.78f else 0.55f).coerceAtLeast(0f)),
            radius = r2,
            center = center,
            style = Stroke(width = (2.0.dp.toPx() * (1f - wave2 * 0.5f)).coerceAtLeast(1f))
        )
    }

    // Aro giratorio con brillo azul celeste / blanco hielo
    val ringRadius = baseRadiusPx * 1.06f * boost
    rotate(degrees = shimmerAngle, pivot = center) {
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    SemillaGlowRoyal.copy(alpha = 0.85f),
                    primaryGlow,
                    highlightGlow,
                    Color.White.copy(alpha = 0.95f),
                    primaryGlow,
                    SemillaGlowRoyal.copy(alpha = 0.85f)
                ),
                center = center
            ),
            radius = ringRadius,
            center = center,
            style = Stroke(width = if (isSelected) 3.5.dp.toPx() else 2.5.dp.toPx())
        )
    }
}

/**
 * Insignia estática (alta nitidez) con el logo de la Semilla dentro de un círculo brillante azul,
 * ideal para renderizarse una sola vez en Google Maps `MarkerComposable` o sobre el pulso animado.
 */
@Composable
internal fun SemillaLogoBadge(
    name: String,
    total: Int,
    isSelected: Boolean,
    isTop: Boolean,
    isActive: Boolean,
    logoStyle: SemillaLogoStyle = SemillaLogoStyle.SEMILLA,
    modifier: Modifier = Modifier
) {
    val ringBrush = remember(isActive) {
        if (isActive) {
            Brush.linearGradient(
                colors = listOf(SemillaGlowIce, SemillaGlowSky, SemillaGlowRoyal)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Color(0xFFCBD5E1), Color(0xFF64748B))
            )
        }
    }
    val pillAccent = when {
        !isActive -> Color(0xFF94A3B8)
        isTop -> DawnAmber
        else -> SemillaGlowSky
    }
    val discSize = if (isSelected) 46.dp else 40.dp
    val isChurchLogo = logoStyle == SemillaLogoStyle.CHURCH

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(discSize)
                    .shadow(elevation = if (isSelected) 10.dp else 5.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(if (isChurchLogo) MidnightNavy else Color.White)
                    .border(
                        width = if (isSelected) 3.dp else 2.dp,
                        brush = ringBrush,
                        shape = CircleShape
                    )
                    .padding(if (isChurchLogo) 1.dp else 4.dp)
            ) {
                Image(
                    painter = painterResource(
                        if (isChurchLogo) R.drawable.ic_church_logo else R.drawable.ic_semilla_logo
                    ),
                    contentDescription = "Ubicación de $name",
                    contentScale = if (isChurchLogo) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            if (isTop) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-2).dp)
                        .size(16.dp)
                        .background(DawnAmber, CircleShape)
                        .border(1.dp, Color.White, CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Star,
                        contentDescription = null,
                        tint = MidnightNavy,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.size(2.dp))

        Surface(
            color = MidnightNavy.copy(alpha = 0.90f),
            contentColor = Color.White,
            shape = RoundedCornerShape(10.dp),
            shadowElevation = if (isSelected) 6.dp else 2.dp,
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = pillAccent
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = pillAccent,
                    contentColor = MidnightNavy,
                    shape = CircleShape
                ) {
                    Text(
                        text = "$total",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Selector de mapa de Semillas: usa Google Maps SDK oficial cuando `MAPS_API_KEY`
 * está configurado en el panel Secrets de AI Studio. Mientras tanto, muestra el mapa
 * nativo de respaldo para evitar pantallas en blanco o errores de clave.
 */
@Composable
fun SemillasMapView(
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
    val context = LocalContext.current
    val mapsKey = remember(context) {
        val fromBuildConfig = com.example.BuildConfig.MAPS_API_KEY.trim()
        if (isUsableMapsApiKey(fromBuildConfig)) {
            fromBuildConfig
        } else {
            runCatching {
                val appInfo = context.packageManager.getApplicationInfo(
                    context.packageName,
                    android.content.pm.PackageManager.GET_META_DATA
                )
                appInfo.metaData?.getString("com.google.android.geo.API_KEY")?.trim().orEmpty()
            }.getOrDefault("")
        }
    }
    val hasValidGoogleMapsKey = remember(mapsKey) { isUsableMapsApiKey(mapsKey) }

    if (hasValidGoogleMapsKey) {
        GoogleSemillasMapView(
            rankedSemillas = rankedSemillas,
            selectedSemillaId = selectedSemillaId,
            pickedCoordinates = pickedCoordinates,
            pickModeEnabled = pickModeEnabled,
            focusTarget = focusTarget,
            onMarkerClick = onMarkerClick,
            onMapTap = onMapTap,
            historicalPins = historicalPins,
            onHistoricalPinClick = onHistoricalPinClick,
            logoStyle = logoStyle,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            FallbackNativeSemillasMapView(
                rankedSemillas = rankedSemillas,
                selectedSemillaId = selectedSemillaId,
                pickedCoordinates = pickedCoordinates,
                pickModeEnabled = pickModeEnabled,
                focusTarget = focusTarget,
                onMarkerClick = onMarkerClick,
                onMapTap = onMapTap,
                historicalPins = historicalPins,
                onHistoricalPinClick = onHistoricalPinClick,
                logoStyle = logoStyle,
                modifier = Modifier.fillMaxSize()
            )
            if (com.example.BuildConfig.DEBUG) {
                Surface(
                    color = DeepNavySurface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DawnAmber.copy(alpha = 0.7f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 66.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Configura MAPS_API_KEY en Secrets para activar Google Maps oficial",
                        style = MaterialTheme.typography.labelSmall,
                        color = DawnAmber,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

private fun isUsableMapsApiKey(rawKey: String): Boolean {
    val key = rawKey.trim()
    return key.isNotEmpty() &&
        key != "YOUR_GOOGLE_MAPS_API_KEY" &&
        key != "null" &&
        !key.contains("PLACEHOLDER", ignoreCase = true)
}

@Composable
private fun FallbackNativeSemillasMapView(
    rankedSemillas: List<SemillaRankingItem>,
    selectedSemillaId: String?,
    pickedCoordinates: Pair<Double, Double>?,
    pickModeEnabled: Boolean,
    focusTarget: MapFocusTarget?,
    onMarkerClick: (String) -> Unit,
    onMapTap: (Double, Double) -> Unit,
    historicalPins: List<HistoricalDecisionPin>,
    onHistoricalPinClick: (String) -> Unit,
    logoStyle: SemillaLogoStyle,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var centerLat by remember { mutableDoubleStateOf(SemillaGeo.DEFAULT_CENTER_LAT) }
    var centerLng by remember { mutableDoubleStateOf(SemillaGeo.DEFAULT_CENTER_LNG) }
    var zoomLevel by remember { mutableDoubleStateOf(SemillaGeo.DEFAULT_CENTER_ZOOM.toDouble()) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var retryToken by remember { mutableIntStateOf(0) }

    val loadedBitmaps = remember { mutableStateMapOf<String, Bitmap>() }
    val failedKeys = remember { mutableStateMapOf<String, Boolean>() }
    val pulseState = rememberSemillaPulseState()

    LaunchedEffect(focusTarget?.requestId) {
        val target = focusTarget ?: return@LaunchedEffect
        if (SemillaGeo.isValidCoordinates(target.latitude, target.longitude)) {
            centerLat = target.latitude
            centerLng = target.longitude
            zoomLevel = target.zoom.toDouble().coerceIn(
                MapProjection.MIN_ZOOM.toDouble(),
                MapProjection.MAX_ZOOM.toDouble()
            )
        }
    }

    val tileZoom = zoomLevel.roundToInt().coerceIn(MapProjection.MIN_ZOOM, MapProjection.MAX_ZOOM)
    val scaleFactor = 2.0.pow(zoomLevel - tileZoom)
    val drawnTilePx = (MapProjection.TILE_SIZE * scaleFactor)
    val maxTileIndex = 1 shl tileZoom

    val centerWorldX = MapProjection.lngToWorldX(centerLng, tileZoom.toDouble())
    val centerWorldY = MapProjection.latToWorldY(centerLat, tileZoom.toDouble())

    val visibleTiles = remember(viewportSize, centerWorldX, centerWorldY, tileZoom, scaleFactor) {
        if (viewportSize.width <= 0 || viewportSize.height <= 0) {
            emptyList()
        } else {
            val halfWorldW = (viewportSize.width / 2.0) / scaleFactor
            val halfWorldH = (viewportSize.height / 2.0) / scaleFactor
            val minTX = floor((centerWorldX - halfWorldW) / MapProjection.TILE_SIZE).toInt()
            val maxTX = floor((centerWorldX + halfWorldW) / MapProjection.TILE_SIZE).toInt()
            val minTY = floor((centerWorldY - halfWorldH) / MapProjection.TILE_SIZE).toInt()
            val maxTY = floor((centerWorldY + halfWorldH) / MapProjection.TILE_SIZE).toInt()

            buildList {
                for (tx in minTX..maxTX) {
                    for (ty in minTY..maxTY) {
                        if (ty in 0 until maxTileIndex) {
                            val wrappedX = ((tx % maxTileIndex) + maxTileIndex) % maxTileIndex
                            add(Triple(tx, wrappedX, ty))
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(visibleTiles, tileZoom, retryToken) {
        visibleTiles.forEach { (_, wrappedX, ty) ->
            val key = "$tileZoom/$wrappedX/$ty"
            if (!loadedBitmaps.containsKey(key) && failedKeys[key] != true) {
                MapTileLoader.getCachedBitmap(tileZoom, wrappedX, ty)?.let { cached ->
                    loadedBitmaps[key] = cached
                } ?: launch {
                    val bmp = MapTileLoader.loadTile(context, tileZoom, wrappedX, ty)
                    if (bmp != null) {
                        loadedBitmaps[key] = bmp
                        failedKeys.remove(key)
                    } else {
                        failedKeys[key] = true
                    }
                }
            }
        }
    }

    val loadedVisibleCount = visibleTiles.count { (_, wx, ty) ->
        loadedBitmaps.containsKey("$tileZoom/$wx/$ty")
    }
    val failedVisibleCount = visibleTiles.count { (_, wx, ty) ->
        failedKeys["$tileZoom/$wx/$ty"] == true
    }
    val allVisibleFailed = visibleTiles.isNotEmpty() && loadedVisibleCount == 0 && failedVisibleCount >= visibleTiles.size
    val isDownloadingTiles = visibleTiles.isNotEmpty() && loadedVisibleCount == 0 && !allVisibleFailed

    fun projectToScreen(lat: Double, lng: Double): Offset {
        val wx = MapProjection.lngToWorldX(lng, tileZoom.toDouble())
        val wy = MapProjection.latToWorldY(lat, tileZoom.toDouble())
        val sx = (viewportSize.width / 2.0 + (wx - centerWorldX) * scaleFactor).toFloat()
        val sy = (viewportSize.height / 2.0 + (wy - centerWorldY) * scaleFactor).toFloat()
        return Offset(sx, sy)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .clipToBounds()
            .onSizeChanged { viewportSize = it }
            .pointerInput(pickModeEnabled, viewportSize, tileZoom, scaleFactor) {
                detectTapGestures { offset ->
                    if (pickModeEnabled && viewportSize.width > 0 && viewportSize.height > 0) {
                        val wx = centerWorldX + (offset.x - viewportSize.width / 2.0) / scaleFactor
                        val wy = centerWorldY + (offset.y - viewportSize.height / 2.0) / scaleFactor
                        val tappedLat = MapProjection.worldYToLat(wy, tileZoom.toDouble())
                        val tappedLng = MapProjection.worldXToLng(wx, tileZoom.toDouble())
                        if (SemillaGeo.isValidCoordinates(tappedLat, tappedLng)) {
                            onMapTap(tappedLat, tappedLng)
                        }
                    }
                }
            }
            .pointerInput(viewportSize) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val curZoomInt = zoomLevel.roundToInt().coerceIn(MapProjection.MIN_ZOOM, MapProjection.MAX_ZOOM)
                    val curScale = 2.0.pow(zoomLevel - curZoomInt)
                    val curWX = MapProjection.lngToWorldX(centerLng, curZoomInt.toDouble())
                    val curWY = MapProjection.latToWorldY(centerLat, curZoomInt.toDouble())

                    val nextWX = curWX - (pan.x / curScale)
                    val nextWY = curWY - (pan.y / curScale)

                    centerLng = MapProjection.worldXToLng(nextWX, curZoomInt.toDouble())
                    centerLat = MapProjection.worldYToLat(nextWY, curZoomInt.toDouble())

                    if (gestureZoom != 1f && gestureZoom.isFinite() && gestureZoom > 0f) {
                        val deltaZ = ln(gestureZoom.toDouble()) / ln(2.0)
                        zoomLevel = (zoomLevel + deltaZ).coerceIn(
                            MapProjection.MIN_ZOOM.toDouble(),
                            MapProjection.MAX_ZOOM.toDouble()
                        )
                    }
                }
            }
            .testTag("semillas_native_map")
    ) {
        // Capa 1: cuadrícula base + mosaicos reales de calles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridColor = AzurePrimary.copy(alpha = 0.14f)
            val step = 56.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }

            val tileSizeInt = drawnTilePx.roundToInt() + 1
            visibleTiles.forEach { (tx, wx, ty) ->
                val bmp = loadedBitmaps["$tileZoom/$wx/$ty"] ?: return@forEach
                val left = (size.width / 2.0 + (tx * MapProjection.TILE_SIZE - centerWorldX) * scaleFactor).roundToInt()
                val top = (size.height / 2.0 + (ty * MapProjection.TILE_SIZE - centerWorldY) * scaleFactor).roundToInt()
                drawImage(
                    image = bmp.asImageBitmap(),
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(tileSizeInt, tileSizeInt)
                )
            }
        }

        // Capa 2: etiquetas de los 5 municipios solicitados (siempre visibles y exactas)
        if (viewportSize.width > 0 && viewportSize.height > 0) {
            SemillaGeo.ZONE_PRESETS.forEach { preset ->
                val pos = projectToScreen(preset.latitude, preset.longitude)
                if (pos.x in -120f..(viewportSize.width + 120f) &&
                    pos.y in -80f..(viewportSize.height + 80f)
                ) {
                    val estHalfW = with(density) { 46.dp.toPx() }
                    val dotOffset = with(density) { 8.dp.toPx() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.offset {
                            IntOffset((pos.x - estHalfW).roundToInt(), (pos.y - dotOffset).roundToInt())
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(AzurePrimary, CircleShape)
                        )
                        Surface(
                            color = MidnightNavy.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.5.dp, AzurePrimary.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Capa 2.8: ondas azules pulsantes y resplandor brillante bajo cada logo de Semilla
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadiusPx = 22.dp.toPx()
                rankedSemillas.forEach { item ->
                    val s = item.semilla
                    if (!SemillaGeo.isValidCoordinates(s.latitude, s.longitude)) return@forEach
                    val pos = projectToScreen(s.latitude, s.longitude)
                    if (pos.x !in -150f..(viewportSize.width + 150f) ||
                        pos.y !in -150f..(viewportSize.height + 150f)
                    ) {
                        return@forEach
                    }
                    drawSemillaBluePulse(
                        center = pos,
                        baseRadiusPx = if (s.id == selectedSemillaId) baseRadiusPx * 1.15f else baseRadiusPx,
                        wave1 = pulseState.waveOne.value,
                        wave2 = pulseState.waveTwo.value,
                        heartbeat = pulseState.heartbeat.value,
                        shimmerAngle = pulseState.shimmerAngle.value,
                        isSelected = s.id == selectedSemillaId,
                        isActive = s.active
                    )
                }
            }

            // Capa 3: pines nativos clicables con el logo oficial de la Semilla
            rankedSemillas.forEach { item ->
                val s = item.semilla
                if (!SemillaGeo.isValidCoordinates(s.latitude, s.longitude)) return@forEach
                val pos = projectToScreen(s.latitude, s.longitude)
                if (pos.x !in -150f..(viewportSize.width + 150f) ||
                    pos.y !in -150f..(viewportSize.height + 150f)
                ) {
                    return@forEach
                }

                val isSelected = s.id == selectedSemillaId
                val isTop = item.rank == 1 && item.total > 0
                val halfBoxPx = with(density) { 48.dp.toPx() }
                val logoCenterYOffsetPx = with(density) { (if (isSelected) 23.dp else 20.dp).toPx() }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (pos.x - halfBoxPx).roundToInt(),
                                (pos.y - logoCenterYOffsetPx).roundToInt()
                            )
                        }
                        .width(96.dp)
                        .graphicsLayer {
                            val beat = if (s.active) pulseState.heartbeat.value else 1f
                            scaleX = beat
                            scaleY = beat
                        }
                        .clickable { onMarkerClick(s.id) }
                        .testTag("map_marker_${s.id}")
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

            // Capa 3.5: pines históricos de registros cuando una Semilla se movió de ubicación
            historicalPins.forEach { pin ->
                if (!SemillaGeo.isValidCoordinates(pin.latitude, pin.longitude)) return@forEach
                val pos = projectToScreen(pin.latitude, pin.longitude)
                if (pos.x !in -120f..(viewportSize.width + 120f) ||
                    pos.y !in -120f..(viewportSize.height + 120f)
                ) {
                    return@forEach
                }
                val estHalfW = with(density) { 48.dp.toPx() }
                val estH = with(density) { 18.dp.toPx() }
                Surface(
                    color = MidnightNavy.copy(alpha = 0.88f),
                    contentColor = Color(0xFFCBD5E1),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                    modifier = Modifier
                        .offset {
                            IntOffset((pos.x - estHalfW).roundToInt(), (pos.y - estH).roundToInt())
                        }
                        .clickable { onHistoricalPinClick(pin.decisionId) }
                ) {
                    Text(
                        text = "Hist: ${pin.semillaName.take(12)}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            // Capa 4: pin de coordenadas elegidas al tocar el mapa
            pickedCoordinates?.let { (lat, lng) ->
                if (SemillaGeo.isValidCoordinates(lat, lng)) {
                    val pos = projectToScreen(lat, lng)
                    val half = with(density) { 14.dp.toPx() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset {
                                IntOffset((pos.x - half).roundToInt(), (pos.y - half).roundToInt())
                            }
                            .size(28.dp)
                            .background(DawnAmber.copy(alpha = 0.35f), CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(DawnAmber, CircleShape)
                        )
                    }
                }
            }
        }

        // Indicador superior izquierdo (modo pin / cargando mosaicos / reintentar)
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            if (pickModeEnabled) {
                Surface(
                    color = DawnAmber,
                    contentColor = MidnightNavy,
                    shape = RoundedCornerShape(10.dp),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = "Toca el mapa para fijar coordenadas",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (isDownloadingTiles) {
                Surface(
                    color = DeepNavySurface.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Cargando calles...",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            } else if (allVisibleFailed) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        failedKeys.clear()
                        retryToken++
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Sin red de mapas · Reintentar",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Controles flotantes de zoom y centrado (48dp touch targets)
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            MapControlButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Acercar mapa",
                onClick = {
                    zoomLevel = (zoomLevel + 1.0).coerceAtMost(MapProjection.MAX_ZOOM.toDouble())
                }
            )
            MapControlButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Alejar mapa",
                onClick = {
                    zoomLevel = (zoomLevel - 1.0).coerceAtLeast(MapProjection.MIN_ZOOM.toDouble())
                }
            )
            MapControlButton(
                icon = Icons.Rounded.MyLocation,
                contentDescription = "Centrar en zona Ahuachapán",
                onClick = {
                    centerLat = SemillaGeo.DEFAULT_CENTER_LAT
                    centerLng = SemillaGeo.DEFAULT_CENTER_LNG
                    zoomLevel = SemillaGeo.DEFAULT_CENTER_ZOOM.toDouble()
                }
            )
        }

        // Atribución de mosaicos
        Surface(
            color = MidnightNavy.copy(alpha = 0.72f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = if (pickModeEnabled || isDownloadingTiles || allVisibleFailed) 46.dp else 10.dp)
        ) {
            Text(
                text = "Z${tileZoom} · ${SemillaGeo.formatCoord(centerLat)}, ${SemillaGeo.formatCoord(centerLng)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Surface(
            color = MidnightNavy.copy(alpha = 0.72f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 6.dp)
        ) {
            Text(
                text = "© Esri, OpenStreetMap",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        color = DeepNavySurface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AzurePrimary.copy(alpha = 0.35f)),
        shadowElevation = 4.dp,
        onClick = onClick,
        modifier = Modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
        }
    }
}
