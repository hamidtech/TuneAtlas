package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.tuneatlas.data.json.MetadataExchangeManager
import com.example.tuneatlas.data.local.db.TrackEntity
import com.example.tuneatlas.data.local.db.TuneAtlasDatabase
import com.example.tuneatlas.domain.model.AppLanguageMode
import com.example.tuneatlas.domain.model.AudioFormat
import com.example.tuneatlas.domain.util.LocaleHelper
import com.example.tuneatlas.domain.util.LrcParser
import com.example.tuneatlas.domain.util.OrganizePathFormatter
import com.example.tuneatlas.domain.util.TextAndHealthUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuneAtlasDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuneAtlasDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app_name matches TuneAtlas`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("TuneAtlas", appName)
    }

    @Test
    fun `persian normalization and rtl detection handle mixed scripts`() {
        val arabicVariant = "شجريان - يار مرا"
        val persianVariant = "شجریان - یار مرا"
        assertEquals(
            TextAndHealthUtils.normalizePersianAndUnicode(arabicVariant),
            TextAndHealthUtils.normalizePersianAndUnicode(persianVariant)
        )
        assertTrue(TextAndHealthUtils.containsRtlScript(persianVariant))
        assertFalse(TextAndHealthUtils.containsRtlScript("Pink Floyd - Time"))
    }

    @Test
    fun `lrc parser parses timestamps and tracks active line`() {
        val lrc = """
            [00:10.00]در ازل پرتو حسنت ز تجلی دم زد
            [00:22.50]عشق پیدا شد و آتش به همه عالم زد
        """.trimIndent()
        assertTrue(LrcParser.hasSyncedTimestamps(lrc))
        val parsed = LrcParser.parse(lrc)
        assertEquals(2, parsed.size)
        assertEquals(0, LrcParser.findActiveLineIndex(parsed, 12_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed, 23_000L))
    }

    @Test
    fun `audio formats support all 11 requested codecs`() {
        val expected = listOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "wma", "alac", "aiff")
        expected.forEach { ext ->
            assertTrue("Expected $ext supported", ext in AudioFormat.ALL_SUPPORTED_EXTENSIONS)
        }
    }

    @Test
    fun `room database inserts track and json export import roundtrip queues review`() = runTest {
        val track = TrackEntity(
            sourceUri = "content://media/external/audio/media/42",
            filePath = "Music/Track01.mp3",
            fileName = "Track01.mp3",
            extension = "mp3",
            mimeType = "audio/mpeg",
            fileSizeBytes = 4_200_000L,
            durationMs = 215_000L,
            bitrateKbps = 320,
            sampleRateHz = 44100,
            channels = 2,
            title = "Track01",
            artist = "",
            album = "",
            albumArtist = "",
            trackNumber = null,
            discNumber = null,
            year = null,
            genre = "",
            comment = "",
            lyrics = "",
            hasSyncedLyrics = false,
            hasEmbeddedArt = false,
            artworkUri = null,
            contentHash = "abc123",
            audioFingerprintStub = null,
            healthScore = 25,
            healthIssuesCsv = "MISSING_TITLE,MISSING_ARTIST",
            mbRecordingId = null,
            mbReleaseId = null,
            mbArtistId = null,
            acoustId = null,
            lrcLibId = null,
            sourceOrigin = "MEDIASTORE",
            safTreeUri = null,
            dateAdded = 1000L,
            dateModified = 1000L,
            lastScannedAt = 1000L
        )
        val id = db.trackDao().upsertTrack(track)
        val loaded = db.trackDao().observeAllTracks().first()
        assertEquals(1, loaded.size)
        assertEquals(id, loaded.first().id)

        val exchange = MetadataExchangeManager()
        val exported = exchange.exportTracksToJson(loaded)
        assertTrue(exported.contains("tuneatlas_export_v1"))

        val patchedJson = exported.replace("\"title\": \"Track01\"", "\"title\": \"Morgh-e Sahar\"")
            .replace("\"artist\": \"\"", "\"artist\": \"Mohammad Reza Shajarian\"")
        val suggestions = exchange.parseImportedPatches(patchedJson, loaded.associateBy { it.id }).getOrThrow()
        assertEquals(1, suggestions.size)
        assertEquals("Morgh-e Sahar", suggestions.first().proposedTitle)
        assertEquals("Mohammad Reza Shajarian", suggestions.first().proposedArtist)
    }

    @Test
    fun `organize path formatter renders clean template and detects conflicts`() {
        val t1 = TrackEntity(
            id = 1,
            sourceUri = "content://1",
            filePath = "a.mp3",
            fileName = "a.mp3",
            extension = "mp3",
            mimeType = "audio/mpeg",
            fileSizeBytes = 1000,
            durationMs = 1000,
            bitrateKbps = 320,
            sampleRateHz = 44100,
            channels = 2,
            title = "Nava",
            artist = "Homayoun Shajarian",
            album = "Nasim-e Vasl",
            albumArtist = "Homayoun Shajarian",
            trackNumber = 3,
            discNumber = 1,
            year = 2003,
            genre = "Persian Classical",
            comment = "",
            lyrics = "",
            hasSyncedLyrics = false,
            hasEmbeddedArt = false,
            artworkUri = null,
            contentHash = "h1",
            audioFingerprintStub = null,
            healthScore = 80,
            healthIssuesCsv = "",
            mbRecordingId = null,
            mbReleaseId = null,
            mbArtistId = null,
            acoustId = null,
            lrcLibId = null,
            sourceOrigin = "SAF",
            safTreeUri = null,
            dateAdded = 0,
            dateModified = 0,
            lastScannedAt = 0
        )
        val previews = OrganizePathFormatter.buildOrganizePreview(
            listOf(t1, t1.copy(id = 2, sourceUri = "content://2")),
            "{AlbumArtist}/{Album}/{TrackNumber} - {Title}.{ext}"
        )
        assertEquals("Homayoun Shajarian/Nasim-e Vasl/03 - Nava.mp3", previews[0].proposedRelativePath)
        assertFalse(previews[0].hasConflict)
        assertTrue(previews[1].hasConflict)
    }

    @Test
    fun `locale helper resolves is_rtl flag and localized strings for English and Persian`() {
        val enEnv = LocaleHelper.resolveEnvironment(context, AppLanguageMode.ENGLISH)
        assertFalse(enEnv.isRtl)
        assertEquals("Library", enEnv.context.getString(R.string.nav_library))
        assertEquals("Search tracks, artists, genres…", enEnv.context.getString(R.string.library_search_placeholder))

        val faEnv = LocaleHelper.resolveEnvironment(context, AppLanguageMode.PERSIAN)
        assertTrue(faEnv.isRtl)
        assertEquals("کتابخانه", faEnv.context.getString(R.string.nav_library))
        assertEquals("جستجوی نام قطعه، هنرمند، سبک…", faEnv.context.getString(R.string.library_search_placeholder))
    }

    @Test
    fun `compose local provider applies Persian strings and RTL direction from is_rtl flag`() {
        val faEnv = LocaleHelper.resolveEnvironment(context, AppLanguageMode.PERSIAN)
        var capturedIsRtl: Boolean? = null
        var capturedDirection: LayoutDirection? = null

        composeRule.setContent {
            val resolvedDirection = if (faEnv.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(
                LocalContext provides faEnv.context,
                LocalConfiguration provides faEnv.configuration,
                LocalLayoutDirection provides resolvedDirection
            ) {
                capturedIsRtl = booleanResource(R.bool.is_rtl)
                capturedDirection = LocalLayoutDirection.current
                Column {
                    Text(stringResource(R.string.app_tagline))
                    Text(stringResource(R.string.nav_review))
                    Text(stringResource(R.string.library_search_placeholder))
                }
            }
        }

        assertEquals(true, capturedIsRtl)
        assertEquals(LayoutDirection.Rtl, capturedDirection)
        composeRule.onNodeWithText("موسیقی شما، در نظمی بی‌نقص.").assertIsDisplayed()
        composeRule.onNodeWithText("بازبینی").assertIsDisplayed()
        composeRule.onNodeWithText("جستجوی نام قطعه، هنرمند، سبک…").assertIsDisplayed()
    }
}
