package com.rulvix.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rulvix.MainActivity
import com.rulvix.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** One entry of the in-app notification list. */
data class AppNotification(
    val id: String,
    val mediaId: String,
    val mediaType: String,
    val title: String,
    val imageUrl: String?,
    val timeMs: Long,
    val read: Boolean
)

/** A media title the user tapped in a notification; consumed by the nav host. */
object PendingMediaLink {
    val link = MutableStateFlow<Pair<String, String>?>(null)
}

/** Stores new-release notifications and (optionally) posts them to the system tray. */
object ReleaseNotifications {
    private const val PREFS = "rulvix_notifications"
    private const val KEY_ITEMS = "items"
    private const val KEY_SEEN = "seen_ids"
    private const val CHANNEL_ID = "new_releases"
    const val EXTRA_MEDIA_ID = "rulvix_open_media_id"
    const val EXTRA_MEDIA_TYPE = "rulvix_open_media_type"
    private const val MAX_ITEMS = 40

    private val _items = MutableStateFlow<List<AppNotification>>(emptyList())
    val items: StateFlow<List<AppNotification>> = _items
    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread

    fun load(context: Context) {
        val list = readItems(context)
        _items.value = list
        _unread.value = list.count { !it.read }
    }

    fun markAllRead(context: Context) {
        val list = readItems(context).map { it.copy(read = true) }
        writeItems(context, list)
        _items.value = list
        _unread.value = 0
    }

    /**
     * Looks for films released in the last few days. New ones are added to the list and, when [push] is set and
     * the notification permission is granted, posted to the system tray. The very first run only fills the list.
     */
    suspend fun checkForNewReleases(context: Context, push: Boolean = true) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val releases = try {
            com.rulvix.core.util.TmdbBridge.fetchNewReleases()
        } catch (_: Exception) {
            return@withContext
        }
        if (releases.isEmpty()) return@withContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val firstRun = !prefs.contains(KEY_SEEN)
        val seen = (prefs.getString(KEY_SEEN, null)?.split(",") ?: emptyList()).filter { it.isNotBlank() }.toMutableSet()
        // Movies keep their plain id (backwards compatible); series/anime are prefixed so TMDB ids never collide.
        fun key(m: com.rulvix.core.model.MediaItem) = if (m.type == com.rulvix.core.model.MediaType.MOVIE) m.id else "${m.type.name}_${m.id}"
        val fresh = releases.filter { key(it) !in seen }
        if (fresh.isEmpty()) return@withContext
        val now = System.currentTimeMillis()
        val added = fresh.map {
            AppNotification(
                id = "rel_${key(it)}",
                mediaId = it.id,
                mediaType = it.type.name,
                title = it.title,
                imageUrl = it.backdropUrl ?: it.posterUrl,
                timeMs = now,
                read = firstRun
            )
        }
        seen.addAll(fresh.map { key(it) })
        prefs.edit().putString(KEY_SEEN, seen.toList().takeLast(200).joinToString(",")).apply()
        val merged = (added + readItems(app)).distinctBy { it.id }.take(MAX_ITEMS)
        writeItems(app, merged)
        _items.value = merged
        _unread.value = merged.count { !it.read }
        if (push && !firstRun) {
            added.take(3).forEach { n ->
                post(app, n, fresh.firstOrNull { f -> f.id == n.mediaId && f.type.name == n.mediaType }?.posterUrl)
            }
        }
    }

    private fun post(context: Context, n: AppNotification, posterUrl: String?) {
        val canPost = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!canPost || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        ensureChannel(context)
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_MEDIA_ID, n.mediaId)
            .putExtra(EXTRA_MEDIA_TYPE, n.mediaType)
        val pending = PendingIntent.getActivity(
            context, n.id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val banner = n.imageUrl?.let { download(it) }
        val poster = posterUrl?.let { download(it) }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_rulvix)
            .setColor(0xFFE50914.toInt())
            .setContentTitle(labelFor(n.mediaType))
            .setContentText(n.title)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        if (poster != null) builder.setLargeIcon(poster)
        if (banner != null) {
            builder.setStyle(NotificationCompat.BigPictureStyle().bigPicture(banner).bigLargeIcon(null as Bitmap?))
        }
        try {
            NotificationManagerCompat.from(context).notify(n.id.hashCode(), builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun labelFor(mediaType: String): String = when (mediaType) {
        "ANIME" -> "New anime"
        "TV_SERIES" -> "New series"
        else -> "New movie"
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "New releases", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Tells you when a new movie, series or anime is released"
                    }
                )
            }
        }
    }

    private fun download(url: String): Bitmap? =
        try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        }

    private fun readItems(context: Context): List<AppNotification> =
        try {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ITEMS, null) ?: "[]"
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                AppNotification(
                    id = o.getString("id"),
                    mediaId = o.getString("mediaId"),
                    mediaType = o.optString("type", "MOVIE"),
                    title = o.getString("title"),
                    imageUrl = o.optString("image").ifBlank { null },
                    timeMs = o.optLong("time"),
                    read = o.optBoolean("read")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }

    private fun writeItems(context: Context, list: List<AppNotification>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("mediaId", it.mediaId).put("type", it.mediaType)
                    .put("title", it.title).put("image", it.imageUrl ?: "").put("time", it.timeMs).put("read", it.read)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ITEMS, arr.toString()).apply()
    }
}
