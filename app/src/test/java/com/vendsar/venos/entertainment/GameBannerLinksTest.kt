package com.vendsar.venos.entertainment

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameBannerLinksTest {
    @Test
    fun listingKeepsPackageCaseAndUsesStableScreenshotLabels() {
        assertEquals(
            URI("https://play.google.com/store/apps/details?id=com.miHoYo.GenshinImpact&hl=en"),
            URI("https://play.google.com/store/apps/details?gl=ID&hl=id&id=com.miHoYo.GenshinImpact").canonicalPlayListing(),
        )
        assertNull(playListing("game&other=123"))
    }

    @Test
    fun playChoosesWideScreenshotsAheadOfTheListingIcon() {
        val page = checkNotNull(playListing("com.example.game"))
        val links = bannerImageLinks(
            """
            <meta content="https://play-lh.googleusercontent.com/icon=s0" property="og:image">
            <img alt="Screenshot 1 of 4" src="https://play-lh.googleusercontent.com/portrait=w240-h480">
            <img alt="Screenshot 2 of 4" src="https://other.example/foreign=w1000-h500">
            <img src='https://play-lh.googleusercontent.com/wide=w526-h296'
              alt='Screenshot 3 of 4' srcset='https://play-lh.googleusercontent.com/wide=w1052-h592 2x'>
            <img alt="Screenshot 4 of 4" srcset="https://play-lh.googleusercontent.com/wide=w1052-h592 2x">
            """.trimIndent(),
            page,
            play = true,
        )
        assertEquals(listOf(
            URI("https://play-lh.googleusercontent.com/wide=w1052-h592"),
            URI("https://play-lh.googleusercontent.com/icon=s0"),
        ), links)
    }

    @Test
    fun previewKeepsGoogleImageIdAndOnlyChangesTheSize() {
        val original = URI("https://play-lh.googleusercontent.com/screenshot=w1052-h592")
        assertEquals(
            URI("https://play-lh.googleusercontent.com/screenshot=w160-h160"),
            original.playBannerPreview(),
        )
        assertNull(URI("https://game.example/screenshot=w1052-h592").playBannerPreview())
        assertNull(URI("https://play-lh.googleusercontent.com/screenshot=w1052-h592?token=123").playBannerPreview())
    }

    @Test
    fun manualLinkRemovesWhitespaceWithoutChangingEncodedSpaces() {
        val input = " https://umamusume. com/assets/images/my%20banner. png\n"
        assertEquals(
            URI("https://umamusume.com/assets/images/my%20banner.png"),
            httpsBannerLink(normalizeGameBannerInput(input)),
        )
    }

    @Test
    fun manualGamePageUsesRelativeArtworkAndIgnoresScriptAndComments() {
        val page = URI("https://game.example/news/latest")
        val links = bannerImageLinks(
            """
            <!-- <meta property="og:image" content="https://incorrect.example/banner.jpg"> -->
            <script>const sample = '<meta property="og:image" content="https://incorrect.example/banner.jpg">';</script>
            <meta property="og:image" content="../hero.webp?width=1024&amp;height=576">
            """.trimIndent(),
            page,
            play = false,
        )
        assertEquals(listOf(URI("https://game.example/hero.webp?width=1024&height=576")), links)
        assertNull(httpsBannerLink("http://game.example/banner.jpg"))
        assertNull(httpsBannerLink("https://user:secret@game.example/banner.jpg"))
    }
}
