package com.example.tuneatlas.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.concurrent.futures.await
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.tuneatlas.data.local.db.TrackEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: TrackEntity? = null,
    val queue: List<TrackEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f
)

class PlaybackController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private var positionJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var queueByMediaId: Map<String, TrackEntity> = emptyMap()

    fun connect() {
        if (mediaController != null) return
        scope.launch {
            runCatching {
                val token = SessionToken(context, ComponentName(context, TuneAtlasPlaybackService::class.java))
                val controller = MediaController.Builder(context, token).buildAsync().await()
                mediaController = controller
                attachListener(controller)
            }
        }
    }

    fun playQueue(tracks: List<TrackEntity>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        queueByMediaId = tracks.associateBy { it.id.toString() }
        val items = tracks.map { it.toMediaItem() }

        _state.value = _state.value.copy(
            queue = tracks,
            currentIndex = safeIndex,
            currentTrack = tracks[safeIndex],
            durationMs = tracks[safeIndex].durationMs,
            positionMs = 0L
        )

        val controller = mediaController
        if (controller != null) {
            controller.setMediaItems(items, safeIndex, 0L)
            controller.prepare()
            controller.play()
        } else {
            connectAndPlay(items, safeIndex)
        }
    }

    private fun connectAndPlay(items: List<MediaItem>, startIndex: Int) {
        scope.launch {
            runCatching {
                val token = SessionToken(context, ComponentName(context, TuneAtlasPlaybackService::class.java))
                val controller = MediaController.Builder(context, token).buildAsync().await()
                mediaController = controller
                attachListener(controller)
                controller.setMediaItems(items, startIndex, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
        _state.value = _state.value.copy(positionMs = positionMs.coerceAtLeast(0L))
    }

    fun skipNext() {
        mediaController?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        mediaController?.seekToPreviousMediaItem()
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        _state.value = _state.value.copy(shuffleEnabled = next)
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
        _state.value = _state.value.copy(repeatMode = next)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _state.value = _state.value.copy(playbackSpeed = clamped)
    }

    fun updateCurrentTrackMetadata(updated: TrackEntity) {
        val currentQueue = _state.value.queue.map { if (it.id == updated.id) updated else it }
        queueByMediaId = currentQueue.associateBy { it.id.toString() }
        val current = _state.value.currentTrack
        _state.value = _state.value.copy(
            queue = currentQueue,
            currentTrack = if (current?.id == updated.id) updated else current
        )
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
                if (isPlaying) startPositionTicker() else stopPositionTicker()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val track = mediaItem?.mediaId?.let { queueByMediaId[it] }
                _state.value = _state.value.copy(
                    currentTrack = track ?: _state.value.currentTrack,
                    currentIndex = controller.currentMediaItemIndex,
                    durationMs = controller.duration.takeIf { it > 0 } ?: track?.durationMs ?: 0L,
                    positionMs = controller.currentPosition.coerceAtLeast(0L)
                )
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.value = _state.value.copy(
                    durationMs = controller.duration.takeIf { it > 0 }
                        ?: _state.value.currentTrack?.durationMs ?: 0L
                )
            }
        })
    }

    private fun startPositionTicker() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    _state.value = _state.value.copy(
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = controller.duration.takeIf { it > 0 }
                            ?: _state.value.currentTrack?.durationMs ?: 0L
                    )
                }
                delay(400L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun TrackEntity.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title.ifBlank { fileName })
            .setArtist(artist.ifBlank { "Unknown Artist" })
            .setAlbumTitle(album.ifBlank { "Unknown Album" })
            .apply {
                artworkUri?.let { runCatching { setArtworkUri(Uri.parse(it)) } }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(sourceUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
