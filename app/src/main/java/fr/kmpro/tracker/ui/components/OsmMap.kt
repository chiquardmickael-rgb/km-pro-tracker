package fr.kmpro.tracker.ui.components

import android.content.Context
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import fr.kmpro.tracker.domain.GeoPoint
import fr.kmpro.tracker.ui.theme.LocalNeon
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File

object OsmInit {
    @Volatile private var done = false
    fun ensure(ctx: Context) {
        if (done) return
        val cfg = Configuration.getInstance()
        cfg.userAgentValue = ctx.packageName
        val base = File(ctx.cacheDir, "osmdroid")
        cfg.osmdroidBasePath = base
        cfg.osmdroidTileCache = File(base, "tiles")
        done = true
    }
}

/**
 * Carte OpenStreetMap affichant un tracé. En thème sombre, les tuiles sont inversées pour un rendu « néon ».
 * @param follow recentre sur le dernier point (enregistrement en direct) ; sinon cadre tout le tracé.
 */
@Composable
fun OsmMap(points: List<GeoPoint>, modifier: Modifier = Modifier, follow: Boolean = false) {
    val ctx = LocalContext.current
    val neon = LocalNeon.current
    val mapView = remember {
        OsmInit.ensure(ctx)
        MapView(ctx).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(15.0)
            controller.setCenter(org.osmdroid.util.GeoPoint(46.6, 2.4))
        }
    }
    val line = remember {
        Polyline(mapView).apply {
            outlinePaint.strokeWidth = 12f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.isAntiAlias = true
        }
    }
    DisposableEffect(Unit) {
        mapView.overlays.add(line)
        mapView.onResume()
        onDispose { mapView.onPause(); mapView.onDetach() }
    }
    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { mv ->
            mv.overlayManager.tilesOverlay.setColorFilter(if (neon.isDark) TilesOverlay.INVERT_COLORS else null)
            line.outlinePaint.color = neon.cyan.toArgb()
            val gp = points.map { org.osmdroid.util.GeoPoint(it.lat, it.lon) }
            line.setPoints(gp)
            if (gp.isNotEmpty()) {
                if (follow) {
                    mv.controller.animateTo(gp.last())
                } else if (gp.size >= 2) {
                    val bb = BoundingBox.fromGeoPoints(gp)
                    mv.post { runCatching { mv.zoomToBoundingBox(bb.increaseByScale(1.3f), false) } }
                } else {
                    mv.controller.setCenter(gp.first())
                }
            }
            mv.invalidate()
        },
    )
}
