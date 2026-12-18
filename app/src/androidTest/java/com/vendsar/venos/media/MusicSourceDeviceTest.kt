package com.vendsar.venos.media

import android.widget.TextView
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import com.vendsar.venos.R
import com.vendsar.venos.VenOSWidget

class MusicSourceDeviceTest {
    @Test
    fun widgetAndLaunchTargetSwitchBetweenBothActiveSources() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val sources = listOf("com.spotify.music", "com.google.android.apps.youtube.music")
        assumeTrue(context.activeMediaControllers().map { it.packageName }.containsAll(sources))
        assertTrue(context.installedMusicPackages().containsAll(sources))
        val previous = context.preferredMediaPackage
        try {
            for (packageName in sources + sources.first()) {
                context.preferredMediaPackage = packageName
                val session = requireNotNull(context.activeMediaController())
                assertEquals(packageName, session.packageName)
                assertEquals(packageName, context.musicLaunchIntent(session)?.component?.packageName)
                val track = session.track() ?: continue
                val views = VenOSWidget.render(context, session = session, track = track)
                instrumentation.runOnMainSync {
                    val widget = views.apply(context, null)
                    assertEquals(track.title, widget.findViewById<TextView>(R.id.widget_media).text.toString())
                    assertEquals(track.artist.orEmpty(), widget.findViewById<TextView>(R.id.widget_artist).text.toString())
                }
            }
        } finally {
            context.preferredMediaPackage = previous
        }
    }
}
