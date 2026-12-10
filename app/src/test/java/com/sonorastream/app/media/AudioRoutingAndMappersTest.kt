package com.sonorastream.app.media

import com.sonorastream.app.data.mapper.toDomainOrNull
import com.sonorastream.app.data.remote.audius.AudiusConfig
import com.sonorastream.app.data.remote.audius.dto.AudiusTrackDto
import com.sonorastream.app.data.remote.audius.dto.AudiusUserDto
import com.sonorastream.app.data.remote.radiobrowser.dto.RadioStationDto
import com.sonorastream.app.domain.model.StreamType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AudioRoutingAndMappersTest {

    @Test
    fun `resolveRoute routes file schemes and local paths to LOCAL_FILE`() {
        assertEquals(
            DataSourceRoute.LOCAL_FILE,
            AudioStreamRouting.resolveRoute(
                scheme = "file",
                path = "/data/user/0/com.sonorastream.app/files/cut33_offline/track.mp3",
                cacheKey = "audius_123",
                hasCompletedOfflineFile = false
            )
        )
        assertEquals(
            DataSourceRoute.LOCAL_FILE,
            AudioStreamRouting.resolveRoute(
                scheme = null,
                path = "/storage/emulated/0/Music/test.flac",
                cacheKey = null,
                hasCompletedOfflineFile = false
            )
        )
    }

    @Test
    fun `resolveRoute prefers OFFLINE_DOWNLOAD when completed local file exists`() {
        assertEquals(
            DataSourceRoute.OFFLINE_DOWNLOAD,
            AudioStreamRouting.resolveRoute(
                scheme = "https",
                path = "/v1/tracks/abc/stream",
                cacheKey = "audius_abc",
                hasCompletedOfflineFile = true
            )
        )
    }

    @Test
    fun `resolveRoute separates VOD_CACHE from LIVE_HTTP and PLATFORM_CONTENT`() {
        assertEquals(
            DataSourceRoute.VOD_CACHE,
            AudioStreamRouting.resolveRoute(
                scheme = "https",
                path = "/v1/tracks/abc/stream",
                cacheKey = "audius_abc",
                hasCompletedOfflineFile = false
            )
        )
        assertEquals(
            DataSourceRoute.LIVE_HTTP,
            AudioStreamRouting.resolveRoute(
                scheme = "http",
                path = "/live.mp3",
                cacheKey = null,
                hasCompletedOfflineFile = false
            )
        )
        assertEquals(
            DataSourceRoute.PLATFORM_CONTENT,
            AudioStreamRouting.resolveRoute(
                scheme = "content",
                path = "/media/external/audio/media/42",
                cacheKey = null,
                hasCompletedOfflineFile = false
            )
        )
    }

    @Test
    fun `AudiusTrackDto maps valid stream URL and rejects non-streamable tracks`() {
        val valid = AudiusTrackDto(
            id = "9xK2p",
            title = "Midnight Lathe",
            durationSeconds = 215L,
            user = AudiusUserDto(id = "u1", name = "Kissa Quartet", handle = "kissa"),
            isStreamable = true
        ).toDomainOrNull()

        assertNotNull(valid)
        assertEquals("audius_9xK2p", valid?.id)
        assertEquals(StreamType.ON_DEMAND_TRACK, valid?.type)
        assertEquals(AudiusConfig.buildStreamUrl("9xK2p"), valid?.streamUrl)
        assertTrue(valid!!.streamUrl.contains("app_name=Cut33"))
        assertEquals(215_000L, valid.durationMs)

        val blocked = AudiusTrackDto(
            id = "blocked1",
            title = "Unavailable",
            isStreamable = false
        ).toDomainOrNull()
        assertNull(blocked)
    }

    @Test
    fun `RadioStationDto preserves resolved HTTP stream URL and filters dead stations`() {
        val live = RadioStationDto(
            stationUuid = "st-01",
            name = "FM La Tribu",
            url = "http://stream.fmlatribu.org:8000/playlist.pls",
            urlResolved = "http://stream.fmlatribu.org:8000/live.mp3",
            country = "Argentina",
            countryCode = "AR",
            tags = "community,rock",
            codec = "mp3",
            bitrate = 128,
            lastCheckOk = 1
        ).toDomainOrNull(activeLocale = Locale.US)

        assertNotNull(live)
        assertEquals(StreamType.LIVE_RADIO, live?.type)
        assertNull(live?.durationMs)
        assertEquals("http://stream.fmlatribu.org:8000/live.mp3", live?.streamUrl)

        val dead = RadioStationDto(
            stationUuid = "st-dead",
            name = "Dead Station",
            urlResolved = "https://example.com/stream",
            lastCheckOk = 0
        ).toDomainOrNull()
        assertNull(dead)
    }
}
