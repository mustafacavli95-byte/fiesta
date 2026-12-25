package com.example.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fiesta_appearance_prefs"
)

class AppearanceRepository(private val context: Context) {

    private object Keys {
        val CARD_OPACITY = floatPreferencesKey("card_opacity")
        val BAR_OPACITY = floatPreferencesKey("bar_opacity")
        val BG_DIM = floatPreferencesKey("background_dim")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val BG_PHOTO_PATH = stringPreferencesKey("background_photo_path")
    }

    val settings: Flow<AppearanceSettings> = context.appearanceDataStore.data.map { prefs ->
        val rawPath = prefs[Keys.BG_PHOTO_PATH]
        val validPath = rawPath?.takeIf { File(it).exists() }
        AppearanceSettings(
            cardOpacity = (prefs[Keys.CARD_OPACITY] ?: AppearanceSettings.DEFAULT_CARD_OPACITY)
                .coerceIn(0f, 1f),
            barOpacity = (prefs[Keys.BAR_OPACITY] ?: AppearanceSettings.DEFAULT_BAR_OPACITY)
                .coerceIn(0f, 1f),
            backgroundDim = (prefs[Keys.BG_DIM] ?: AppearanceSettings.DEFAULT_BG_DIM)
                .coerceIn(0f, 0.85f),
            nightMode = prefs[Keys.NIGHT_MODE] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            backgroundPhotoPath = validPath
        )
    }

    suspend fun setCardOpacity(value: Float) {
        context.appearanceDataStore.edit { it[Keys.CARD_OPACITY] = value.coerceIn(0f, 1f) }
    }

    suspend fun setBarOpacity(value: Float) {
        context.appearanceDataStore.edit { it[Keys.BAR_OPACITY] = value.coerceIn(0f, 1f) }
    }

    suspend fun setBackgroundDim(value: Float) {
        context.appearanceDataStore.edit { it[Keys.BG_DIM] = value.coerceIn(0f, 0.85f) }
    }

    suspend fun setNightMode(enabled: Boolean) {
        context.appearanceDataStore.edit { it[Keys.NIGHT_MODE] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.appearanceDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun resetAppearance() {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.CARD_OPACITY] = AppearanceSettings.DEFAULT_CARD_OPACITY
            prefs[Keys.BAR_OPACITY] = AppearanceSettings.DEFAULT_BAR_OPACITY
            prefs[Keys.BG_DIM] = AppearanceSettings.DEFAULT_BG_DIM
            prefs[Keys.NIGHT_MODE] = false
            prefs[Keys.KEEP_SCREEN_ON] = true
        }
    }

    /**
     * Copies the user-selected photo (via zero-permission PickVisualMedia) into
     * app-internal storage, safely scaled to max 1920px so it stays fast and offline.
     */
    suspend fun saveBackgroundPhoto(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val tempFile = File(context.cacheDir, "bg_import_tmp")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: error("Görsel akışı açılamadı")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            val maxEdge = max(bounds.outWidth, bounds.outHeight)
            if (maxEdge <= 0) {
                tempFile.delete()
                error("Geçersiz görsel")
            }

            var sampleSize = 1
            while (maxEdge / sampleSize > 1920) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                ?: error("Görsel çözümlenemedi")

            val rotation = readExifRotation(tempFile.absolutePath)
            val oriented = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    .also { if (it != decoded) decoded.recycle() }
            } else {
                decoded
            }

            val destFile = File(context.filesDir, "custom_bg_${System.currentTimeMillis()}.jpg")
            // Clean up older background files
            context.filesDir.listFiles { file ->
                file.name.startsWith("custom_bg_") && file.name != destFile.name
            }?.forEach { it.delete() }

            FileOutputStream(destFile).use { out ->
                oriented.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            oriented.recycle()
            tempFile.delete()

            context.appearanceDataStore.edit { it[Keys.BG_PHOTO_PATH] = destFile.absolutePath }
            destFile.absolutePath
        }
    }

    suspend fun clearBackgroundPhoto() = withContext(Dispatchers.IO) {
        context.filesDir.listFiles { file ->
            file.name.startsWith("custom_bg_")
        }?.forEach { it.delete() }
        context.appearanceDataStore.edit { it.remove(Keys.BG_PHOTO_PATH) }
    }

    private fun readExifRotation(path: String): Float {
        return runCatching {
            when (ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
    }
}
