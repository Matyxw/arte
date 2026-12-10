package com.sonorastream.app.media

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.car.app.connection.CarConnection
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.sonorastream.app.BuildConfig
import com.sonorastream.app.R
import com.sonorastream.app.data.local.dao.AtrilDao
import com.sonorastream.app.data.local.dao.DiaryDao
import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.local.dao.OfflineDownloadDao
import com.sonorastream.app.data.local.dao.PlaylistDao
import com.sonorastream.app.data.mapper.toDomain
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.di.MediaHttpClient
import com.sonorastream.app.di.isVodPreloadable
import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.MusicRepository
import com.sonorastream.app.media.usb.UsbDirectAudioManager
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.i18n.Cut33LocaleHelper
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Servicio en primer plano basado en AndroidX Media3 1.11.1 (MediaLibraryService).
 * - Compatible con teléfono, Android Auto (árbol de 4 pestañas Room, búsqueda por voz VC-1,
 *   salvaguardas DD-1/DD-2, botón Guardar en Estante de 1 toque) y Google Cast (CastPlayer).
 * - Cablea R.drawable.ic_stat_cut33 como ícono pequeño oficial de la notificación.
 * - Precarga ligera y diferida (384 KiB) del siguiente corte VOD sin competir con el corte activo.
 */
@AndroidEntryPoint
class MusicPlaybackService : MediaLibraryService() {

    @Inject
    lateinit var exoPlayer: ExoPlayer

    @Inject
    @OptIn(UnstableApi::class)
    lateinit var simpleCache: SimpleCache

    @Inject
    @MediaHttpClient
    lateinit var mediaOkHttpClient: OkHttpClient

    @Inject
    lateinit var usbDirectAudioManager: UsbDirectAudioManager

    @Inject
    lateinit var favoriteDao: FavoriteDao

    @Inject
    lateinit var atrilDao: AtrilDao

    @Inject
    lateinit var diaryDao: DiaryDao

    @Inject
    lateinit var playlistDao: PlaylistDao

    @Inject
    lateinit var offlineDownloadDao: OfflineDownloadDao

    @Inject
    lateinit var musicRepository: MusicRepository

    @Inject
    @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    @Inject
    lateinit var activeMediaRegistry: ActiveMediaRegistry

    private val DispatchersMainImmediate = kotlinx.coroutines.Dispatchers.Main.immediate
    private val serviceScope by lazy { CoroutineScope(SupervisorJob() + DispatchersMainImmediate) }
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activePlayer: Player? = null
    private var mediaLibrarySession: MediaLibrarySession? = null
    private var nextVodPrefetchJob: Job? = null
    private val autoSearchCache = ConcurrentHashMap<String, List<PlayableItem>>()

    @Volatile
    private var isCarProjected: Boolean = false

    private var audioManager: AudioManager? = null
    private var recordingCallback: AudioManager.AudioRecordingCallback? = null
    private var carConnectionLiveData: androidx.lifecycle.LiveData<Int>? = null
    private val carConnectionObserver = Observer<Int> { state ->
        isCarProjected = state == CarConnection.CONNECTION_TYPE_PROJECTION
    }
    private var localeChangedReceiver: BroadcastReceiver? = null

    private val servicePlayerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            cancelNextVodPrefetch()
            refreshShelfCommandButton(mediaItem?.mediaId)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY && exoPlayer.isPlaying) {
                scheduleNextVodPrefetch()
            } else if (playbackState != Player.STATE_READY) {
                cancelNextVodPrefetch()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying && exoPlayer.playbackState == Player.STATE_READY) {
                scheduleNextVodPrefetch()
            } else if (!isPlaying) {
                cancelNextVodPrefetch()
                usbDirectAudioManager.releasePreferredAttributes()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            cancelNextVodPrefetch()
            val item = exoPlayer.currentMediaItem
            Log.e(
                AUDIO_LOG_TAG,
                "ExoPlayer error=${error.errorCodeName} mediaId=${item?.mediaId} uri=${item?.localConfiguration?.uri}",
                error
            )
        }
    }

    @androidx.annotation.VisibleForTesting
    internal val librarySessionCallback = object : MediaLibrarySession.Callback {

        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val baseResult = super.onConnect(session, controller)
            return buildAcceptedConnectionResult(
                session = session,
                controller = controller,
                baseResult = baseResult
            )
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == COMMAND_TOGGLE_SHELF) {
                val currentItem = activePlayer?.currentMediaItem?.toPlayableItemOrNull()
                    ?: activeMediaRegistry.get(activePlayer?.currentMediaItem?.mediaId)
                    ?: return Futures.immediateFuture(
                        SessionResult(SessionError.ERROR_INVALID_STATE)
                    )
                return serviceScope.future {
                    val savedNow = kotlinx.coroutines.withContext(ioDispatcher) {
                        musicRepository.toggleFavorite(currentItem)
                    }
                    updateShelfCustomLayout(savedNow)
                    SessionResult(SessionResult.RESULT_SUCCESS)
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            return serviceScope.future {
                val resolved = resolvePlayableMediaItems(mediaItems)
                if (resolved.isEmpty()) {
                    throw IllegalArgumentException("No resolvable media items in onAddMediaItems")
                }
                resolved.toMutableList()
            }
        }

        @OptIn(UnstableApi::class)
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            return serviceScope.future {
                resolveMediaItemsWithStartPosition(
                    mediaItems = mediaItems,
                    startIndex = startIndex,
                    startPositionMs = startPositionMs
                )
            }
        }

        @OptIn(UnstableApi::class)
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            // DD-1: En proyección de Android Auto evitamos arrancar reproducción automática no solicitada
            val isAutoController = isCarProjected ||
                mediaSession.isAutomotiveController(controller) ||
                mediaSession.isAutoCompanionController(controller)
            if (isAutoController && isForPlayback) {
                return Futures.immediateFailedFuture(
                    IllegalStateException("Auto-play suppressed during Android Auto projection")
                )
            }
            return serviceScope.future {
                val atril = kotlinx.coroutines.withContext(ioDispatcher) {
                    atrilDao.getPinnedItemsOnce().map { it.toDomain().item }
                }
                val fallback = if (atril.isNotEmpty()) {
                    atril
                } else {
                    kotlinx.coroutines.withContext(ioDispatcher) {
                        favoriteDao.observeAllFavorites().first().take(4).map { it.toDomain() }
                    }
                }
                if (fallback.isEmpty()) {
                    throw IllegalStateException("No items available for resumption")
                }
                MediaSession.MediaItemsWithStartPosition(
                    fallback.map { it.toMediaItem() },
                    0,
                    0L
                )
            }
        }

        @OptIn(UnstableApi::class)
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootExtras = Bundle().apply {
                putBoolean(CONTENT_STYLE_SUPPORTED_KEY, true)
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                )
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                )
            }
            val rootItem = buildBrowsableNode(
                mediaId = ROOT_ID,
                title = cut33LocalizedContext().getString(R.string.app_name),
                subtitle = null,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
            )
            return Futures.immediateFuture(
                LibraryResult.ofItem(
                    rootItem,
                    LibraryParams.Builder().setExtras(rootExtras).build()
                )
            )
        }

        @OptIn(UnstableApi::class)
        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            return serviceScope.future {
                val found = resolveSingleNodeOrItem(mediaId)
                if (found != null) {
                    LibraryResult.ofItem(found, null)
                } else {
                    LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                }
            }
        }

        @OptIn(UnstableApi::class)
        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return serviceScope.future {
                val allChildren = kotlinx.coroutines.withContext(ioDispatcher) {
                    loadChildrenForParent(parentId)
                }
                val paged = paginateMediaItems(allChildren, page, pageSize)
                val extras = if (parentId == TAB_ROOM_ID) {
                    Bundle().apply {
                        putInt(
                            MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                        )
                    }
                } else {
                    null
                }
                LibraryResult.ofItemList(
                    ImmutableList.copyOf(paged),
                    extras?.let { LibraryParams.Builder().setExtras(it).build() }
                )
            }
        }

        @OptIn(UnstableApi::class)
        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            return serviceScope.future {
                val effectiveQuery = buildEffectiveVoiceQuery(query, params?.extras)
                val matched = kotlinx.coroutines.withContext(ioDispatcher) {
                    performVoiceCatalogSearch(effectiveQuery)
                }
                autoSearchCache[query] = matched
                if (effectiveQuery != query) {
                    autoSearchCache[effectiveQuery] = matched
                }
                mediaLibrarySession?.notifySearchResultChanged(
                    browser,
                    query,
                    matched.size,
                    params
                )
                LibraryResult.ofVoid()
            }
        }

        @OptIn(UnstableApi::class)
        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return serviceScope.future {
                val cached = autoSearchCache[query]
                    ?: kotlinx.coroutines.withContext(ioDispatcher) {
                        performVoiceCatalogSearch(buildEffectiveVoiceQuery(query, params?.extras)).also {
                            autoSearchCache[query] = it
                        }
                    }
                val paged = paginateMediaItems(cached.map { it.toMediaItem() }, page, pageSize)
                LibraryResult.ofItemList(ImmutableList.copyOf(paged), null)
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_stat_cut33)
            }
        setMediaNotificationProvider(notificationProvider)

        exoPlayer.addListener(servicePlayerListener)
        // Inicializar siempre MediaLibrarySession directo sobre ExoPlayer local;
        // CastContext/MediaRouter no se cargan en el hilo principal durante Service.onCreate().
        activePlayer = exoPlayer

        val sessionContext = resolveCarSafeSessionContext(this)
        val sessionBuilder = MediaLibrarySession.Builder(sessionContext, exoPlayer, librarySessionCallback)
            .setCustomLayout(listOf(buildShelfCommandButton(isSaved = false)))

        createSessionActivityPendingIntent()?.let { pendingIntent ->
            sessionBuilder.setSessionActivity(pendingIntent)
        }

        mediaLibrarySession = sessionBuilder.build()
        observeCarProjectionAndMicrophone()
        registerLocaleChangeReceiver()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaLibrarySession?.player
        val shouldStop = player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED

        if (shouldStop) {
            stopSelf()
        }
    }

    @OptIn(UnstableApi::class)
    override fun onDestroy() {
        localeChangedReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
        }
        localeChangedReceiver = null
        carConnectionLiveData?.removeObserver(carConnectionObserver)
        carConnectionLiveData = null
        recordingCallback?.let { cb ->
            runCatching { audioManager?.unregisterAudioRecordingCallback(cb) }
        }
        recordingCallback = null

        cancelNextVodPrefetch()
        exoPlayer.removeListener(servicePlayerListener)
        usbDirectAudioManager.releasePreferredAttributes()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        activePlayer = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun registerLocaleChangeReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Cut33LocaleHelper.ACTION_CUT33_LOCALE_CHANGED) return
                refreshShelfCommandButton(activePlayer?.currentMediaItem?.mediaId)
                val session = mediaLibrarySession ?: return
                serviceScope.launch {
                    val rootChildren = kotlinx.coroutines.withContext(ioDispatcher) {
                        loadChildrenForParent(ROOT_ID)
                    }
                    val shelfChildren = kotlinx.coroutines.withContext(ioDispatcher) {
                        loadChildrenForParent(TAB_SHELF_ID)
                    }
                    session.connectedControllers.forEach { controller ->
                        session.notifyChildrenChanged(controller, ROOT_ID, rootChildren.size, null)
                        session.notifyChildrenChanged(controller, TAB_SHELF_ID, shelfChildren.size, null)
                    }
                }
            }
        }
        localeChangedReceiver = receiver
        ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter(Cut33LocaleHelper.ACTION_CUT33_LOCALE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun observeCarProjectionAndMicrophone() {
        if (hasCarConnectionProvider(this)) {
            runCatching {
                CarConnection(this).type.also { liveData ->
                    carConnectionLiveData = liveData
                    liveData.observeForever(carConnectionObserver)
                }
            }
        }

        val manager = getSystemService(AudioManager::class.java)
        audioManager = manager
        if (manager != null) {
            val callback = object : AudioManager.AudioRecordingCallback() {
                override fun onRecordingConfigChanged(configs: List<AudioRecordingConfiguration>) {
                    val hasActiveExternalMic = configs.any { cfg ->
                        val notSilenced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            !cfg.isClientSilenced
                        } else {
                            true
                        }
                        val source = cfg.clientAudioSource
                        val isRelevantMicSource = source == MediaRecorder.AudioSource.MIC ||
                            source == MediaRecorder.AudioSource.VOICE_RECOGNITION ||
                            source == MediaRecorder.AudioSource.VOICE_COMMUNICATION
                        notSilenced && isRelevantMicSource
                    }
                    if (hasActiveExternalMic) {
                        mainHandler.post {
                            val player = activePlayer ?: return@post
                            if (player.isPlaying) {
                                player.pause()
                            }
                        }
                    }
                }
            }
            recordingCallback = callback
            runCatching { manager.registerAudioRecordingCallback(callback, mainHandler) }
        }
    }

    private fun refreshShelfCommandButton(mediaId: String?) {
        if (mediaId.isNullOrBlank()) {
            updateShelfCustomLayout(isSaved = false)
            return
        }
        serviceScope.launch {
            val saved = kotlinx.coroutines.withContext(ioDispatcher) {
                runCatching { favoriteDao.isFavorite(mediaId) }.getOrDefault(false)
            }
            updateShelfCustomLayout(saved)
        }
    }

    private fun updateShelfCustomLayout(isSaved: Boolean) {
        mediaLibrarySession?.setCustomLayout(listOf(buildShelfCommandButton(isSaved)))
    }

    @OptIn(UnstableApi::class)
    private fun buildShelfCommandButton(isSaved: Boolean): CommandButton {
        val locCtx = cut33LocalizedContext()
        val semanticIcon = if (isSaved) {
            CommandButton.ICON_BOOKMARK_FILLED
        } else {
            CommandButton.ICON_BOOKMARK_UNFILLED
        }
        return CommandButton.Builder(semanticIcon)
            .setSessionCommand(SessionCommand(COMMAND_TOGGLE_SHELF, Bundle.EMPTY))
            .setCustomIconResId(if (isSaved) Cut33Icons.ShelfSaved else Cut33Icons.Shelf)
            .setDisplayName(
                locCtx.getString(if (isSaved) R.string.shelf_remove else R.string.shelf_save)
            )
            .setEnabled(true)
            .build()
    }

    private suspend fun loadChildrenForParent(parentId: String): List<MediaItem> {
        val locCtx = cut33LocalizedContext()
        return when (parentId) {
            ROOT_ID -> listOf(
                buildBrowsableNode(
                    mediaId = TAB_ROOM_ID,
                    title = locCtx.getString(R.string.nav_room),
                    subtitle = locCtx.getString(R.string.widget_idle_title),
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                ),
                buildBrowsableNode(
                    mediaId = TAB_SHELF_ID,
                    title = locCtx.getString(R.string.nav_shelf),
                    subtitle = locCtx.getString(R.string.shelf_tab_cuts),
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS
                ),
                buildBrowsableNode(
                    mediaId = TAB_DIARY_ID,
                    title = locCtx.getString(R.string.nav_diary),
                    subtitle = locCtx.getString(R.string.diary_two_layer_hint),
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS
                ),
                buildBrowsableNode(
                    mediaId = TAB_DOWNLOADS_ID,
                    title = locCtx.getString(R.string.auto_tab_downloads),
                    subtitle = locCtx.getString(R.string.shelf_tab_downloads),
                    mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                )
            )

            TAB_ROOM_ID -> {
                val atril = atrilDao.getPinnedItemsOnce().map { it.toDomain().item }
                val favorites = favoriteDao.observeAllFavorites().first().map { it.toDomain() }
                (atril + favorites)
                    .distinctBy { it.id }
                    .take(12)
                    .map { it.toMediaItem() }
            }

            TAB_SHELF_ID -> {
                val playlists = playlistDao.getPlaylistsWithTracksOnce().map { rel ->
                    buildBrowsableNode(
                        mediaId = "$PLAYLIST_PREFIX${rel.playlist.id}",
                        title = rel.playlist.name,
                        subtitle = locCtx.resources.getQuantityString(
                            R.plurals.playlist_tracks_count,
                            rel.tracks.size,
                            rel.tracks.size
                        ),
                        mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                    )
                }
                val favorites = favoriteDao.observeAllFavorites().first().map { it.toDomain().toMediaItem() }
                playlists + favorites
            }

            TAB_DIARY_ID -> {
                diaryDao.getAllDiaryEntriesOnce()
                    .mapNotNull { it.toDomain().toPlayableItemOrNull() }
                    .distinctBy { it.id }
                    .take(25)
                    .map { it.toMediaItem() }
            }

            TAB_DOWNLOADS_ID -> {
                offlineDownloadDao.getCompletedDownloadsOnce()
                    .map { it.toDomain().item.toMediaItem() }
            }

            else -> {
                if (parentId.startsWith(PLAYLIST_PREFIX)) {
                    val playlistId = parentId.removePrefix(PLAYLIST_PREFIX)
                    val rel = playlistDao.getPlaylistsWithTracksOnce()
                        .firstOrNull { it.playlist.id == playlistId }
                    rel?.tracks
                        ?.sortedBy { it.sortOrder }
                        ?.map { it.toDomain().toMediaItem() }
                        .orEmpty()
                } else {
                    emptyList()
                }
            }
        }
    }

    private suspend fun resolveSingleNodeOrItem(mediaId: String): MediaItem? {
        if (mediaId == ROOT_ID) {
            return buildBrowsableNode(
                mediaId = ROOT_ID,
                title = cut33LocalizedContext().getString(R.string.app_name),
                subtitle = null,
                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
            )
        }
        val rootChildren = kotlinx.coroutines.withContext(ioDispatcher) { loadChildrenForParent(ROOT_ID) }
        rootChildren.firstOrNull { it.mediaId == mediaId }?.let { return it }

        val resolved = kotlinx.coroutines.withContext(ioDispatcher) { findPlayableById(mediaId) }
        return resolved?.toMediaItem()
    }

    @OptIn(UnstableApi::class)
    internal fun buildAcceptedSessionCommands(
        controller: MediaSession.ControllerInfo,
        baseResult: MediaSession.ConnectionResult? = null
    ): androidx.media3.session.SessionCommands {
        val ownPackage = runCatching { packageName }.getOrNull()
        val isSameAppOrTrusted = (ownPackage != null && controller.packageName == ownPackage) ||
            controller.isTrusted
        val builder = if (isSameAppOrTrusted || baseResult == null) {
            MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
        } else {
            baseResult.availableSessionCommands.buildUpon()
        }
        return builder
            .add(SessionCommand(COMMAND_TOGGLE_SHELF, Bundle.EMPTY))
            .build()
    }

    @OptIn(UnstableApi::class)
    internal fun buildAcceptedPlayerCommands(): Player.Commands {
        return MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
            .addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_SEEK_FORWARD,
                Player.COMMAND_SET_SHUFFLE_MODE,
                Player.COMMAND_SET_REPEAT_MODE,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_SET_PLAYLIST_METADATA,
                Player.COMMAND_SET_MEDIA_ITEM,
                Player.COMMAND_CHANGE_MEDIA_ITEMS,
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                Player.COMMAND_GET_VOLUME,
                Player.COMMAND_GET_DEVICE_VOLUME,
                Player.COMMAND_GET_TRACKS
            )
            .build()
    }

    @OptIn(UnstableApi::class)
    internal fun buildAcceptedConnectionResult(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        baseResult: MediaSession.ConnectionResult? = null
    ): MediaSession.ConnectionResult {
        return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
            .setAvailableSessionCommands(buildAcceptedSessionCommands(controller, baseResult))
            .setAvailablePlayerCommands(buildAcceptedPlayerCommands())
            .build()
    }

    @OptIn(UnstableApi::class)
    internal suspend fun resolveMediaItemsWithStartPosition(
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long
    ): MediaSession.MediaItemsWithStartPosition {
        val resolved = resolvePlayableMediaItems(mediaItems)
        if (resolved.isEmpty()) {
            Log.e(AUDIO_LOG_TAG, "onSetMediaItems failed: 0/${mediaItems.size} items resolved")
            throw IllegalArgumentException("No resolvable media items in onSetMediaItems")
        }
        val safeStartIndex = if (startIndex == androidx.media3.common.C.INDEX_UNSET) {
            0
        } else {
            startIndex.coerceIn(0, resolved.lastIndex)
        }
        return MediaSession.MediaItemsWithStartPosition(resolved, safeStartIndex, startPositionMs)
    }

    internal suspend fun resolvePlayableMediaItems(requested: List<MediaItem>): List<MediaItem> {
        return kotlinx.coroutines.withContext(ioDispatcher) {
            requested.mapNotNull { item ->
                resolvePlayableMediaItem(item)
            }
        }
    }

    internal suspend fun resolvePlayableMediaItem(item: MediaItem): MediaItem? {
        // 1. ActiveMediaRegistry en memoria del mismo proceso (inmune al stripping de Binder IPC)
        if (::activeMediaRegistry.isInitialized) {
            activeMediaRegistry.get(item.mediaId)?.let { registered ->
                val rebuilt = registered.toMediaItem()
                val uri = rebuilt.localConfiguration?.uri
                if (uri != null && uri != Uri.EMPTY) {
                    return rebuilt
                }
            }
        }

        // 2. Reconstrucción desde mediaMetadata.extras o requestMetadata.mediaUri
        item.toPlayableItemOrNull()?.let { domain ->
            val rebuilt = domain.toMediaItem()
            val uri = rebuilt.localConfiguration?.uri
            if (uri != null && uri != Uri.EMPTY) {
                return rebuilt
            }
        }

        // 3. Búsqueda en Room / caché de voz (Android Auto, Widget, Reanudación tras proceso muerto)
        findPlayableById(item.mediaId)?.let { stored ->
            val rebuilt = stored.toMediaItem()
            val uri = rebuilt.localConfiguration?.uri
            if (uri != null && uri != Uri.EMPTY) {
                return rebuilt
            }
        }

        // 4. Fallback directo a requestMetadata.mediaUri o localConfiguration existente
        item.requestMetadata.mediaUri?.takeIf { it != Uri.EMPTY }?.let { uri ->
            return item.buildUpon()
                .setUri(uri)
                .build()
        }

        return item.takeIf { it.localConfiguration?.uri != null && it.localConfiguration?.uri != Uri.EMPTY }
            .also { resolved ->
                if (resolved == null) {
                    Log.w(AUDIO_LOG_TAG, "Unable to resolve stream URI for mediaId=${item.mediaId}")
                }
            }
    }

    private suspend fun findPlayableById(id: String): PlayableItem? {
        if (id.isBlank()) return null

        autoSearchCache.values.asSequence().flatten().firstOrNull { it.id == id }?.let { return it }
        atrilDao.getPinnedItemsOnce().firstOrNull { it.itemId == id }?.let { return it.toDomain().item }
        favoriteDao.observeAllFavorites().first().firstOrNull { it.id == id }?.let { return it.toDomain() }
        offlineDownloadDao.getDownloadOnce(id)?.let { return it.toDomain().item }
        playlistDao.getPlaylistsWithTracksOnce()
            .asSequence()
            .flatMap { it.tracks.asSequence() }
            .firstOrNull { it.trackId == id }
            ?.let { return it.toDomain() }
        diaryDao.getAllDiaryEntriesOnce()
            .asSequence()
            .mapNotNull { it.toDomain().toPlayableItemOrNull() }
            .firstOrNull { it.id == id }
            ?.let { return it }

        return null
    }

    private fun buildEffectiveVoiceQuery(rawQuery: String, extras: Bundle?): String {
        if (extras == null) return rawQuery.trim()
        val parts = linkedSetOf<String>()
        rawQuery.trim().takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        listOf(
            MediaStore.EXTRA_MEDIA_TITLE,
            MediaStore.EXTRA_MEDIA_ARTIST,
            MediaStore.EXTRA_MEDIA_ALBUM,
            MediaStore.EXTRA_MEDIA_GENRE,
            EXTRA_MEDIA_PLAYLIST_KEY
        ).forEach { key ->
            extras.getString(key)?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
        }
        return parts.joinToString(" ").trim()
    }

    private suspend fun performVoiceCatalogSearch(query: String): List<PlayableItem> {
        val activeLocale = cut33ActiveLocale()
        val needle = query.trim().lowercase(activeLocale)
        val localPool = buildList {
            atrilDao.getPinnedItemsOnce().forEach { add(it.toDomain().item) }
            favoriteDao.observeAllFavorites().first().forEach { add(it.toDomain()) }
            offlineDownloadDao.getCompletedDownloadsOnce().forEach { add(it.toDomain().item) }
            playlistDao.getPlaylistsWithTracksOnce().forEach { rel ->
                rel.tracks.forEach { add(it.toDomain()) }
            }
            diaryDao.getAllDiaryEntriesOnce().forEach { entry ->
                entry.toDomain().toPlayableItemOrNull()?.let { add(it) }
            }
        }

        val localMatches = if (needle.isBlank()) {
            localPool
        } else {
            localPool.filter { item ->
                item.title.lowercase(activeLocale).contains(needle) ||
                    item.subtitle.lowercase(activeLocale).contains(needle) ||
                    item.metadata.genre.orEmpty().lowercase(activeLocale).contains(needle) ||
                    item.metadata.country.orEmpty().lowercase(activeLocale).contains(needle)
            }
        }

        val remoteTracks = if (needle.isNotBlank()) {
            when (val res = runCatching { musicRepository.searchTracks(query, limit = 12) }.getOrNull()) {
                is AppResult.Success -> res.data
                else -> emptyList()
            }
        } else {
            emptyList()
        }

        val remoteRadios = if (needle.isNotBlank()) {
            when (val res = runCatching { musicRepository.searchRadioStations(query, limit = 8) }.getOrNull()) {
                is AppResult.Success -> res.data
                else -> emptyList()
            }
        } else {
            emptyList()
        }

        return (localMatches + remoteTracks + remoteRadios)
            .distinctBy { it.id }
            .take(30)
    }

    private fun buildBrowsableNode(
        mediaId: String,
        title: String,
        subtitle: String?,
        mediaType: Int
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setDisplayTitle(title)
            .setSubtitle(subtitle)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(mediaType)
            .build()

        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun paginateMediaItems(
        items: List<MediaItem>,
        page: Int,
        pageSize: Int
    ): List<MediaItem> {
        if (items.isEmpty() || page < 0 || pageSize <= 0) return emptyList()
        val fromIndex = page * pageSize
        if (fromIndex >= items.size) return emptyList()
        val toIndex = (fromIndex + pageSize).coerceAtMost(items.size)
        return items.subList(fromIndex, toIndex)
    }

    @OptIn(UnstableApi::class)
    private fun scheduleNextVodPrefetch() {
        cancelNextVodPrefetch()
        val nextIndex = exoPlayer.nextMediaItemIndex
        if (nextIndex == androidx.media3.common.C.INDEX_UNSET) return
        val nextItem = exoPlayer.getMediaItemAt(nextIndex)
        if (!nextItem.isVodPreloadable()) return
        val uri = nextItem.localConfiguration?.uri ?: return
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
        if (scheme != "http" && scheme != "https") return
        val cacheKey = nextItem.localConfiguration?.customCacheKey ?: return

        nextVodPrefetchJob = serviceScope.launch {
            delay(NEXT_VOD_PREFETCH_DELAY_MS)
            if (!exoPlayer.isPlaying) return@launch
            kotlinx.coroutines.withContext(ioDispatcher) {
                runCatching {
                    val upstreamFactory = OkHttpDataSource.Factory(mediaOkHttpClient)
                        .setUserAgent("Cut33/${BuildConfig.VERSION_NAME} (Android; Media3)")
                    val cacheDataSource = CacheDataSource.Factory()
                        .setCache(simpleCache)
                        .setUpstreamDataSourceFactory(upstreamFactory)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                        .createDataSource()
                    val dataSpec = DataSpec.Builder()
                        .setUri(uri)
                        .setKey(cacheKey)
                        .setLength(NEXT_VOD_PREFETCH_BYTES)
                        .build()
                    CacheWriter(cacheDataSource, dataSpec, null, null).cache()
                }
            }
        }
    }

    private fun cancelNextVodPrefetch() {
        nextVodPrefetchJob?.cancel()
        nextVodPrefetchJob = null
    }

    private fun createSessionActivityPendingIntent(): PendingIntent? {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        } ?: return null

        return PendingIntent.getActivity(
            this,
            SESSION_ACTIVITY_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val AUDIO_LOG_TAG = "Cut33Audio"
        private const val NEXT_VOD_PREFETCH_DELAY_MS = 2_500L
        private const val NEXT_VOD_PREFETCH_BYTES = 384L * 1024L
        private const val SESSION_ACTIVITY_REQUEST_CODE = 1001
        private const val ROOT_ID = "cut33_root"
        private const val TAB_ROOM_ID = "tab_room"
        private const val TAB_SHELF_ID = "tab_shelf"
        private const val TAB_DIARY_ID = "tab_diary"
        private const val TAB_DOWNLOADS_ID = "tab_downloads"
        private const val PLAYLIST_PREFIX = "pl_"
        private const val COMMAND_TOGGLE_SHELF = "cut33.TOGGLE_SHELF"
        private const val CONTENT_STYLE_SUPPORTED_KEY = "android.media.browse.CONTENT_STYLE_SUPPORTED"
        private const val EXTRA_MEDIA_PLAYLIST_KEY = "android.intent.extra.playlist"
        internal const val CAR_CONNECTION_AUTHORITY = "androidx.car.app.connection"

        internal fun hasCarConnectionProvider(context: Context): Boolean {
            return runCatching {
                @Suppress("DEPRECATION")
                context.packageManager.resolveContentProvider(CAR_CONNECTION_AUTHORITY, 0) != null
            }.getOrDefault(false)
        }

        /**
         * Media3 1.11.1 (`MediaSessionLegacyStub` -> `AndroidAutoConnectionStateObserver`) consulta
         * `content://androidx.car.app.connection` en API 33+ incluso si Android Auto no existe en el sistema,
         * generando `E/ActivityThread: Failed to find provider info for androidx.car.app.connection`.
         * Cuando el proveedor no está instalado, entregamos a `MediaLibrarySession` un `ContentResolver` seguro
         * que responde localmente `CONNECTION_TYPE_NOT_CONNECTED` para esa autoridad y delega todo lo demás.
         */
        internal fun resolveCarSafeSessionContext(baseContext: Context): Context {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return baseContext
            if (hasCarConnectionProvider(baseContext)) return baseContext

            return runCatching {
                val appCtx = baseContext.applicationContext ?: baseContext
                val guardProvider = CarConnectionGuardProvider(appCtx.contentResolver).apply {
                    attachInfo(
                        appCtx,
                        ProviderInfo().apply {
                            authority = CAR_CONNECTION_AUTHORITY
                            packageName = appCtx.packageName
                            exported = false
                        }
                    )
                }
                val safeResolver = ContentResolver.wrap(guardProvider)
                object : ContextWrapper(appCtx) {
                    override fun getApplicationContext(): Context = this
                    override fun getContentResolver(): ContentResolver = safeResolver
                }
            }.getOrElse { error ->
                Log.w(AUDIO_LOG_TAG, "Falling back from car-safe ContentResolver", error)
                baseContext
            }
        }
    }

    internal class CarConnectionGuardProvider(
        private val realResolver: ContentResolver
    ) : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? {
            if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                return notConnectedCarCursor()
            }
            return realResolver.query(uri, projection, selection, selectionArgs, sortOrder)
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            queryArgs: Bundle?,
            cancellationSignal: CancellationSignal?
        ): Cursor? {
            if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                return notConnectedCarCursor()
            }
            return realResolver.query(uri, projection, queryArgs, cancellationSignal)
        }

        override fun call(
            authority: String,
            method: String,
            arg: String?,
            extras: Bundle?
        ): Bundle? {
            if (authority == CAR_CONNECTION_AUTHORITY) return null
            val targetUri = Uri.Builder()
                .scheme(ContentResolver.SCHEME_CONTENT)
                .authority(authority)
                .build()
            return realResolver.call(targetUri, method, arg, extras)
        }

        override fun call(method: String, arg: String?, extras: Bundle?): Bundle? = null

        override fun getType(uri: Uri): String? {
            return if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                "vnd.android.cursor.item/car_connection"
            } else {
                realResolver.getType(uri)
            }
        }

        override fun insert(uri: Uri, values: ContentValues?): Uri? {
            return if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                null
            } else {
                realResolver.insert(uri, values)
            }
        }

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int {
            return if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                0
            } else {
                realResolver.delete(uri, selection, selectionArgs)
            }
        }

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int {
            return if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                0
            } else {
                realResolver.update(uri, values, selection, selectionArgs)
            }
        }

        override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
            return if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                null
            } else {
                realResolver.openAssetFileDescriptor(uri, mode)
            }
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            return if (uri.authority == CAR_CONNECTION_AUTHORITY) {
                null
            } else {
                realResolver.openFileDescriptor(uri, mode)
            }
        }

        private fun notConnectedCarCursor(): MatrixCursor {
            return MatrixCursor(arrayOf("CarConnectionState"), 1).apply {
                addRow(arrayOf(CarConnection.CONNECTION_TYPE_NOT_CONNECTED))
            }
        }
    }
}
