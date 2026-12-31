package com.myice.ui

import android.annotation.SuppressLint
import android.location.Location
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import com.myice.BuildConfig
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

val hasGoogleMaps: Boolean get() = BuildConfig.MAPS_API_KEY.isNotBlank()

/**
 * Mapa próprio do MyICE. Com MAPS_API_KEY usa Google Maps (com camada de trânsito);
 * sem chave, usa OpenStreetMap (sem trânsito).
 */
@Composable
fun IceMap(
    modifier: Modifier,
    loc: Location?,
    dark: Boolean,
    interactive: Boolean,
    follow: Boolean = true,
    onGesture: () -> Unit = {},
) {
    if (hasGoogleMaps) GMap(modifier, loc, dark, interactive, follow, onGesture)
    else OsmMap(modifier, loc, dark, interactive, follow, onGesture)
}

@Composable
private fun GMap(
    modifier: Modifier, loc: Location?, dark: Boolean, interactive: Boolean, follow: Boolean, onGesture: () -> Unit,
) {
    val ctx = LocalContext.current
    val cam = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(-23.5613, -46.6565), 15f)
    }
    LaunchedEffect(loc, follow) {
        val l = loc ?: return@LaunchedEffect
        if (!follow) return@LaunchedEffect
        val moving = l.hasBearing() && l.speed > 2f
        val pos = CameraPosition.Builder()
            .target(LatLng(l.latitude, l.longitude))
            .zoom(if (interactive) 17f else 16f)
            .bearing(if (moving) l.bearing else cam.position.bearing)
            .tilt(if (interactive) 45f else 0f)
            .build()
        runCatching { cam.animate(CameraUpdateFactory.newCameraPosition(pos), 700) }
    }
    LaunchedEffect(cam.isMoving) {
        if (cam.isMoving && cam.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE) onGesture()
    }
    val style = remember(dark) { if (dark) MapStyleOptions(DARK_STYLE) else null }
    GoogleMap(
        modifier = modifier,
        cameraPositionState = cam,
        properties = MapProperties(
            isTrafficEnabled = true,
            isMyLocationEnabled = ctx.hasLocationPerm(),
            mapStyleOptions = style,
        ),
        uiSettings = MapUiSettings(
            compassEnabled = false,
            myLocationButtonEnabled = false,
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            scrollGesturesEnabled = interactive,
            zoomGesturesEnabled = interactive,
            rotationGesturesEnabled = interactive,
            tiltGesturesEnabled = interactive,
        ),
    )
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun OsmMap(
    modifier: Modifier, loc: Location?, dark: Boolean, interactive: Boolean, follow: Boolean, onGesture: () -> Unit,
) {
    val ctx = LocalContext.current
    val mv = remember {
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(16.5)
            controller.setCenter(GeoPoint(-23.5613, -46.6565))
            isTilesScaledToDpi = true
        }
    }
    val marker = remember { Marker(mv).apply { setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER); title = "Você" } }
    DisposableEffect(mv) {
        mv.overlays.add(marker)
        mv.onResume()
        onDispose {
            mv.onPause()
            mv.onDetach()
        }
    }
    AndroidView(factory = { mv }, modifier = modifier) { v ->
        v.overlayManager.tilesOverlay.setColorFilter(if (dark) OSM_DARK_FILTER else null)
        v.setOnTouchListener { _, e ->
            if (!interactive) true
            else {
                if (e.actionMasked == MotionEvent.ACTION_MOVE) onGesture()
                false
            }
        }
        loc?.let {
            val gp = GeoPoint(it.latitude, it.longitude)
            marker.position = gp
            if (follow) v.controller.animateTo(gp)
        }
        v.invalidate()
    }
}

/**
 * Modo escuro do OpenStreetMap: inverte as cores e gira o matiz 180°, para as ruas ficarem
 * escuras sem deixar parques roxos ou água laranja. Escurece um pouco no fim.
 */
private val OSM_DARK_FILTER: ColorMatrixColorFilter by lazy {
    val invert = ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    val hue180 = ColorMatrix(
        floatArrayOf(
            -0.574f, 1.430f, 0.144f, 0f, 0f,
            0.426f, 0.430f, 0.144f, 0f, 0f,
            0.426f, 1.430f, -0.856f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    )
    val dim = ColorMatrix().apply { setScale(0.85f, 0.87f, 0.92f, 1f) }
    invert.postConcat(hue180)
    invert.postConcat(dim)
    ColorMatrixColorFilter(invert)
}

private const val DARK_STYLE = """
[{"elementType":"geometry","stylers":[{"color":"#1d2026"}]},
{"elementType":"labels.text.fill","stylers":[{"color":"#8d939e"}]},
{"elementType":"labels.text.stroke","stylers":[{"color":"#15171b"}]},
{"featureType":"road","elementType":"geometry","stylers":[{"color":"#2b2f37"}]},
{"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#3a3f49"}]},
{"featureType":"water","elementType":"geometry","stylers":[{"color":"#0f1c2b"}]},
{"featureType":"poi","stylers":[{"visibility":"off"}]},
{"featureType":"poi.park","elementType":"geometry","stylers":[{"visibility":"on"},{"color":"#14231a"}]},
{"featureType":"transit","stylers":[{"visibility":"off"}]}]
"""
