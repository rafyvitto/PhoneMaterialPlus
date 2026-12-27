package com.rafyvitto.phoneplus.data

import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Pure photo-resolution & URL-upgrade helpers (JVM unit-testable).
 */
object CallerPhotoMath {

    /** Minimum pixel dimension considered sharp enough for full-screen incoming calls. */
    const val MIN_HIGH_RES_PX = 480

    /** Target dimension requested from remote contact-photo servers (Google / Gravatar). */
    const val SERVER_TARGET_PX = 1440

    /** Maximum decoded bitmap dimension to keep QHD screens razor-sharp without OOM risk. */
    const val MAX_DECODE_DIM_PX = 1600

    private val URL_REGEX = Regex("""https?://[^\s"'<>\\]+""", RegexOption.IGNORE_CASE)
    private val GOOGLE_HOST_REGEX = Regex("""(^|\.)(googleusercontent\.com|ggpht\.com)$""", RegexOption.IGNORE_CASE)
    private val GOOGLE_EQUALS_SIZE_REGEX = Regex("""=([swh]\d+[^/?#]*)$""", RegexOption.IGNORE_CASE)
    private val GOOGLE_PATH_SIZE_REGEX = Regex("""/s\d+(?:-[a-z0-9]+)*/""", RegexOption.IGNORE_CASE)
    private val GOOGLE_SZ_QUERY_REGEX = Regex("""([?&])sz=\d+""", RegexOption.IGNORE_CASE)
    private val GRAVATAR_SIZE_REGEX = Regex("""([?&])(s|size)=\d+""", RegexOption.IGNORE_CASE)

    fun isLowRes(width: Int, height: Int, minPreferredPx: Int = MIN_HIGH_RES_PX): Boolean =
        width <= 0 || height <= 0 || maxOf(width, height) < minPreferredPx

    /** Standard power-of-2 [BitmapFactory.Options.inSampleSize] so neither axis exceeds [maxDim]. */
    fun computeInSampleSize(srcWidth: Int, srcHeight: Int, maxDim: Int = MAX_DECODE_DIM_PX): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDim <= 0) return 1
        var sample = 1
        val largest = maxOf(srcWidth, srcHeight)
        while (largest / (sample * 2) >= maxDim) {
            sample *= 2
        }
        return sample
    }

    /**
     * Upgrades remote contact-photo server URLs so the server returns a full-resolution image
     * instead of a tiny 96px/128px avatar thumbnail.
     *
     * Supports Google user-content URLs (`*.googleusercontent.com`, `*.ggpht.com`) and Gravatar.
     * Non-HTTP(S) URIs (e.g. `content://`) are returned unchanged.
     */
    fun upgradePhotoUrl(url: String, targetPx: Int = SERVER_TARGET_PX): String {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        val secureUrl = if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
        } else {
            trimmed
        }
        val host = extractHost(secureUrl) ?: return secureUrl
        return when {
            GOOGLE_HOST_REGEX.containsMatchIn(host) -> upgradeGooglePhotoUrl(secureUrl, targetPx)
            host.endsWith("gravatar.com", ignoreCase = true) -> upgradeGravatarUrl(secureUrl, targetPx)
            else -> secureUrl
        }
    }

    private fun upgradeGooglePhotoUrl(url: String, targetPx: Int): String {
        if (GOOGLE_EQUALS_SIZE_REGEX.containsMatchIn(url)) {
            return GOOGLE_EQUALS_SIZE_REGEX.replace(url, "=s$targetPx")
        }
        if (GOOGLE_PATH_SIZE_REGEX.containsMatchIn(url)) {
            return GOOGLE_PATH_SIZE_REGEX.replace(url, "/s$targetPx/")
        }
        if (GOOGLE_SZ_QUERY_REGEX.containsMatchIn(url)) {
            return GOOGLE_SZ_QUERY_REGEX.replace(url, "$1sz=$targetPx")
        }
        // Google contact photos without a size directive default to small thumbnails unless =s<N> is appended.
        return if ('?' in url) "$url&sz=$targetPx" else "$url=s$targetPx"
    }

    private fun upgradeGravatarUrl(url: String, targetPx: Int): String {
        if (GRAVATAR_SIZE_REGEX.containsMatchIn(url)) {
            return GRAVATAR_SIZE_REGEX.replace(url, "$1$2=$targetPx")
        }
        return if ('?' in url) "$url&s=$targetPx" else "$url?s=$targetPx"
    }

    /**
     * Scans candidate strings (photo URI and ContactsContract sync metadata columns) for a remote
     * contact photo URL, preferring Google user-content hosts when present.
     */
    fun extractRemotePhotoUrl(candidates: Iterable<String?>): String? {
        var fallback: String? = null
        for (raw in candidates) {
            if (raw.isNullOrBlank()) continue
            for (match in URL_REGEX.findAll(raw)) {
                val found = match.value.trimEnd(',', ';', ')', ']', '}')
                val host = extractHost(found) ?: continue
                if (GOOGLE_HOST_REGEX.containsMatchIn(host)) return found
                if (fallback == null && isLikelyPhotoUrl(found, host)) {
                    fallback = found
                }
            }
        }
        return fallback
    }

    private fun extractHost(url: String): String? {
        val afterScheme = url.substringAfter("://", "")
        if (afterScheme.isEmpty()) return null
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        return authority.substringAfter('@').substringBefore(':').takeIf { it.isNotBlank() }
    }

    private fun isLikelyPhotoUrl(url: String, host: String): Boolean {
        val lower = url.lowercase()
        return host.endsWith("gravatar.com", ignoreCase = true) ||
            lower.contains("photo") ||
            lower.contains("avatar") ||
            lower.contains("picture") ||
            lower.endsWith(".jpg") ||
            lower.endsWith(".jpeg") ||
            lower.endsWith(".png") ||
            lower.endsWith(".webp")
    }
}

/**
 * Resolves and loads the highest-resolution full-screen caller photo available:
 * 1. Inspects all `ContactsContract.DisplayPhoto` files across every linked raw contact (`PHOTO_FILE_ID`)
 *    plus `Contacts.Photo.DISPLAY_PHOTO` and `openContactPhotoInputStream(..., preferHighres = true)` so
 *    we never stretch a 96x96 thumbnail when a full-resolution display photo exists locally.
 * 2. When the local photo is missing or low-resolution (or a remote photo URL is available in the
 *    contact's sync metadata / URI), upgrades Google/remote photo URLs to high resolution (`=s1440`),
 *    downloads directly from the server with local disk caching, and also requests Google's Contacts
 *    Sync Adapter (`SYNC_HIGH_RES_PHOTO`) while observing `ContactsContract` for live updates.
 */
object CallerPhotoLoader {

    private const val CACHE_DIR_NAME = "caller_photos"
    private const val MAX_CACHE_FILES = 32
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024 // 8 MB safety cap
    private const val CONNECT_TIMEOUT_MS = 3500
    private const val READ_TIMEOUT_MS = 4500

    private data class ScoredUri(val uri: Uri, val width: Int, val height: Int) {
        val pixels: Long get() = width.toLong() * height.toLong()
    }

    /**
     * Picks the highest-resolution local `content://` URI for a contact (preferring full-size
     * `DisplayPhoto` entries over 96x96 thumbnail URIs). Safe to call on `Dispatchers.IO`.
     */
    fun resolveBestLocalPhotoUri(
        context: Context,
        contactId: Long?,
        lookupKey: String?,
        fallbackUri: String?,
    ): Uri? {
        val resolver = context.contentResolver
        val candidates = linkedSetOf<Uri>()

        if (contactId != null && contactId > 0L) {
            // 1. All full-res DisplayPhoto file IDs across every aggregated raw contact
            runCatching {
                resolver.query(
                    ContactsContract.Data.CONTENT_URI,
                    arrayOf(Photo.PHOTO_FILE_ID),
                    "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ? AND ${Photo.PHOTO_FILE_ID} IS NOT NULL",
                    arrayOf(contactId.toString(), Photo.CONTENT_ITEM_TYPE),
                    null,
                )?.use { c ->
                    while (c.moveToNext()) {
                        val fileId = c.getLong(0)
                        if (fileId > 0L) {
                            candidates += ContentUris.withAppendedId(ContactsContract.DisplayPhoto.CONTENT_URI, fileId)
                        }
                    }
                }
            }

            // 2. Contact-level DISPLAY_PHOTO directory (lookup URI + direct ID URI)
            val contactUri = if (!lookupKey.isNullOrBlank()) {
                ContactsContract.Contacts.getLookupUri(contactId, lookupKey)
            } else {
                ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            }
            if (contactUri != null) {
                candidates += Uri.withAppendedPath(contactUri, ContactsContract.Contacts.Photo.DISPLAY_PHOTO)
            }
            val directContactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            candidates += Uri.withAppendedPath(directContactUri, ContactsContract.Contacts.Photo.DISPLAY_PHOTO)
        }

        // 3. Fallback URI from PhoneLookup / Contacts query
        if (!fallbackUri.isNullOrBlank()) {
            val parsed = Uri.parse(fallbackUri)
            if (parsed.scheme == "content" || parsed.scheme == "file") {
                candidates += parsed
            }
        }

        var best: ScoredUri? = null
        for (uri in candidates) {
            val bounds = probeLocalBounds(context, uri) ?: continue
            if (best == null || bounds.pixels > best.pixels) {
                best = bounds
            }
        }
        return best?.uri
    }

    /**
     * Emits the best available caller [Bitmap] immediately from local storage / disk cache, then
     * upgrades live if a higher-resolution photo is downloaded from remote servers or synced by
     * Google Contacts while the incoming call screen is visible.
     */
    fun observeHighResPhoto(
        context: Context,
        contactId: Long?,
        lookupKey: String?,
        photoUri: String?,
    ): Flow<Bitmap?> = callbackFlow {
        val appContext = context.applicationContext
        var bestPixels = 0L

        fun emitIfBetter(bitmap: Bitmap?) {
            if (bitmap == null) return
            val pixels = bitmap.width.toLong() * bitmap.height.toLong()
            if (pixels > bestPixels) {
                bestPixels = pixels
                trySend(bitmap)
            }
        }

        // Step 1: Fast local high-res decode (DisplayPhoto + openContactPhotoInputStream(..., true))
        val localBitmap = decodeBestLocalBitmap(appContext, contactId, lookupKey, photoUri)
        emitIfBetter(localBitmap)

        // Step 2: Check remote photo URL (from photoUri or contact sync metadata) & disk cache
        val remoteUrl = findRemotePhotoUrl(appContext, contactId, photoUri)
        val upgradedUrl = remoteUrl?.let { CallerPhotoMath.upgradePhotoUrl(it) }
        if (upgradedUrl != null) {
            val cached = decodeCachedServerPhoto(appContext, upgradedUrl)
            emitIfBetter(cached)
        }

        val currentWidth = localBitmap?.width ?: 0
        val currentHeight = localBitmap?.height ?: 0
        val needsHigherRes = CallerPhotoMath.isLowRes(currentWidth, currentHeight)

        // Step 3: Pull higher-resolution image from the remote photo server when available
        if (upgradedUrl != null && (needsHigherRes || bestPixels < (CallerPhotoMath.MIN_HIGH_RES_PX.toLong() * CallerPhotoMath.MIN_HIGH_RES_PX))) {
            launch(Dispatchers.IO) {
                val downloaded = fetchAndCacheServerPhoto(appContext, upgradedUrl)
                emitIfBetter(downloaded)
            }
        }

        // Step 4: Observe ContactsContract + ask Google Contacts Sync Adapter to pull high-res DisplayPhoto
        var observer: ContentObserver? = null
        if (contactId != null && contactId > 0L) {
            val watchUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    launch(Dispatchers.IO) {
                        emitIfBetter(decodeBestLocalBitmap(appContext, contactId, lookupKey, photoUri))
                    }
                }
            }
            observer = obs
            runCatching { appContext.contentResolver.registerContentObserver(watchUri, true, obs) }

            if (needsHigherRes) {
                launch(Dispatchers.IO) {
                    requestGoogleHighResPhotoSync(appContext, contactId)
                }
            }
        }

        awaitClose {
            observer?.let { runCatching { appContext.contentResolver.unregisterContentObserver(it) } }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private fun decodeBestLocalBitmap(
        context: Context,
        contactId: Long?,
        lookupKey: String?,
        fallbackUri: String?,
    ): Bitmap? {
        val bestUri = resolveBestLocalPhotoUri(context, contactId, lookupKey, fallbackUri)
        val fromUri = bestUri?.let { decodeLocalUri(context, it) }

        // Also check ContactsContract.Contacts.openContactPhotoInputStream(..., preferHighres = true)
        // in case a provider serves a higher-res stream there than via individual URI queries.
        val fromHighResStream = if (contactId != null && contactId > 0L) {
            val contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            decodeContactHighResStream(context, contactUri)
        } else {
            null
        }

        val uriPixels = fromUri?.let { it.width.toLong() * it.height.toLong() } ?: 0L
        val streamPixels = fromHighResStream?.let { it.width.toLong() * it.height.toLong() } ?: 0L
        return if (streamPixels > uriPixels) fromHighResStream else fromUri
    }

    private fun probeLocalBounds(context: Context, uri: Uri): ScoredUri? = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            afd.createInputStream().use { stream ->
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(stream, null, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    ScoredUri(uri, opts.outWidth, opts.outHeight)
                } else {
                    null
                }
            }
        }
    }.getOrNull()

    private fun decodeLocalUri(context: Context, uri: Uri): Bitmap? = runCatching {
        val bounds = probeLocalBounds(context, uri) ?: return@runCatching null
        val sample = CallerPhotoMath.computeInSampleSize(bounds.width, bounds.height)
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            afd.createInputStream().use { stream ->
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }
    }.getOrNull()

    private fun decodeContactHighResStream(context: Context, contactUri: Uri): Bitmap? = runCatching {
        val bytes = ContactsContract.Contacts
            .openContactPhotoInputStream(context.contentResolver, contactUri, true)
            ?.use { it.readBytes() }
            ?: return@runCatching null
        decodeBytes(bytes)
    }.getOrNull()

    private fun decodeBytes(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = CallerPhotoMath.computeInSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    /**
     * Searches `photoUri` and the contact's `Data` / `RawContacts` sync columns for a remote photo URL
     * (e.g. a Google Contacts `lh3.googleusercontent.com` URL whose resolution can be upgraded).
     */
    private fun findRemotePhotoUrl(context: Context, contactId: Long?, photoUri: String?): String? {
        val candidates = mutableListOf<String?>()
        candidates += photoUri

        if (contactId != null && contactId > 0L) {
            val resolver = context.contentResolver
            runCatching {
                resolver.query(
                    ContactsContract.Data.CONTENT_URI,
                    arrayOf(
                        ContactsContract.Data.SYNC1,
                        ContactsContract.Data.SYNC2,
                        ContactsContract.Data.SYNC3,
                        ContactsContract.Data.SYNC4,
                    ),
                    "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                    arrayOf(contactId.toString(), Photo.CONTENT_ITEM_TYPE),
                    null,
                )?.use { c ->
                    while (c.moveToNext()) {
                        for (i in 0 until 4) candidates += c.getString(i)
                    }
                }
            }
            runCatching {
                resolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(
                        ContactsContract.RawContacts.SYNC1,
                        ContactsContract.RawContacts.SYNC2,
                        ContactsContract.RawContacts.SYNC3,
                        ContactsContract.RawContacts.SYNC4,
                    ),
                    "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                    arrayOf(contactId.toString()),
                    null,
                )?.use { c ->
                    while (c.moveToNext()) {
                        for (i in 0 until 4) candidates += c.getString(i)
                    }
                }
            }
        }
        return CallerPhotoMath.extractRemotePhotoUrl(candidates)
    }

    /**
     * Asks Google's Contacts Sync Adapter to fetch the full-resolution DisplayPhoto from Google's
     * servers for any Google raw contact linked to [contactId]. Wrapped safely so newer Android
     * background-service restrictions fail silently without impacting the call UI.
     */
    private fun requestGoogleHighResPhotoSync(context: Context, contactId: Long) {
        val rawIds = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID, ContactsContract.RawContacts.ACCOUNT_TYPE),
                "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                arrayOf(contactId.toString()),
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val accountType = c.getString(1) ?: ""
                    if (id > 0L && accountType.contains("google", ignoreCase = true)) {
                        rawIds += id
                    }
                }
            }
        }
        for (rawId in rawIds) {
            runCatching {
                val rawUri = ContentUris.withAppendedId(ContactsContract.RawContacts.CONTENT_URI, rawId)
                val intent = Intent("com.google.android.syncadapters.contacts.SYNC_HIGH_RES_PHOTO").apply {
                    setDataAndType(rawUri, ContactsContract.RawContacts.CONTENT_ITEM_TYPE)
                    component = ComponentName(
                        "com.google.android.syncadapters.contacts",
                        "com.google.android.syncadapters.contacts.SyncHighResPhotoIntentService",
                    )
                }
                context.startService(intent)
            }
        }
    }

    private fun cacheFileFor(context: Context, url: String): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return File(dir, "$hash.img")
    }

    private fun decodeCachedServerPhoto(context: Context, url: String): Bitmap? = runCatching {
        val file = cacheFileFor(context, url)
        if (!file.isFile || file.length() <= 0L) return@runCatching null
        file.setLastModified(System.currentTimeMillis())
        decodeBytes(file.readBytes())
    }.getOrNull()

    private suspend fun fetchAndCacheServerPhoto(context: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "PhoneMaterialPlus")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val bytes = conn.inputStream.use { readBounded(it) } ?: return@runCatching null
                val bitmap = decodeBytes(bytes) ?: return@runCatching null
                runCatching {
                    val file = cacheFileFor(context, url)
                    file.writeBytes(bytes)
                    trimCacheDir(file.parentFile)
                }
                bitmap
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun readBounded(input: InputStream): ByteArray? {
        val buffer = ByteArray(16 * 1024)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > MAX_IMAGE_BYTES) return null
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private fun trimCacheDir(dir: File?) {
        val files = dir?.listFiles() ?: return
        if (files.size <= MAX_CACHE_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_CACHE_FILES)
            .forEach { it.delete() }
    }
}
