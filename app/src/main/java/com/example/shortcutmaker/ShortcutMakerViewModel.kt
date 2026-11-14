package com.example.shortcutmaker

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

class ShortcutMakerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = InstalledAppsRepository(application)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val iconDispatcher = Dispatchers.IO.limitedParallelism(4)
    private val preferences = application.getSharedPreferences("shortcut_maker", 0)
    private val messageChannel = Channel<Int>(Channel.BUFFERED)

    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps = _apps.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed = _loadFailed.asStateFlow()

    private val _customIcon = MutableStateFlow<Bitmap?>(null)
    val customIcon = _customIcon.asStateFlow()

    private val _cropSource = MutableStateFlow<Bitmap?>(null)
    val cropSource = _cropSource.asStateFlow()

    private val _loadingCropImage = MutableStateFlow(false)
    val loadingCropImage = _loadingCropImage.asStateFlow()

    private val savedTheme = preferences.getString("theme", ThemeMode.SYSTEM.name)
    private val _themeMode = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == savedTheme } ?: ThemeMode.SYSTEM
    )
    val themeMode = _themeMode.asStateFlow()

    val messages = messageChannel.receiveAsFlow()

    init {
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch {
            _loading.value = true
            _loadFailed.value = false
            try {
                _apps.value = withContext(Dispatchers.IO) { repository.loadLaunchableApps() }
            } catch (exception: SecurityException) {
                _loadFailed.value = true
            } catch (exception: IllegalArgumentException) {
                _loadFailed.value = true
            } finally {
                _loading.value = false
            }
        }
    }

    suspend fun loadAppIcon(app: AppEntry): Bitmap? = withContext(iconDispatcher) {
        try {
            repository.loadIcon(app)
        } catch (exception: PackageManager.NameNotFoundException) {
            Log.w(TAG, "App disappeared while loading its icon: ${app.packageName}", exception)
            null
        } catch (exception: SecurityException) {
            Log.w(TAG, "No permission to load app icon: ${app.packageName}", exception)
            null
        }
    }

    fun loadImageForCrop(uri: Uri) {
        viewModelScope.launch {
            _loadingCropImage.value = true
            try {
                _cropSource.value = withContext(Dispatchers.IO) {
                    decodeImage(uri)
                }
            } catch (exception: IOException) {
                messageChannel.send(R.string.custom_icon_load_failed)
            } catch (exception: SecurityException) {
                messageChannel.send(R.string.custom_icon_load_failed)
            } catch (exception: IllegalArgumentException) {
                messageChannel.send(R.string.custom_icon_load_failed)
            } finally {
                _loadingCropImage.value = false
            }
        }
    }

    fun applyCroppedIcon(bitmap: Bitmap) {
        _customIcon.value = bitmap
        _cropSource.value = null
    }

    fun cancelCrop() {
        _cropSource.value = null
    }

    fun clearCustomIcon() {
        _customIcon.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        preferences.edit { putString("theme", mode.name) }
    }

    fun showMessage(messageId: Int) {
        messageChannel.trySend(messageId)
    }

    private fun decodeImage(uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open image")
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("Invalid image")
        }

        val largestDimension = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (largestDimension / sampleSize > MAX_IMAGE_DIMENSION) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val imageStream = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open image")
        return imageStream.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: throw IOException("Unable to decode image")
    }

    private companion object {
        const val TAG = "ShortcutMaker"
        const val MAX_IMAGE_DIMENSION = 2048
    }
}
