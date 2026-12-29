package com.alfalah.android

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.UiModeManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal data class PermissionPrompt(
    val location: Boolean,
    val openSettings: Boolean,
    val notificationAction: NotificationAction = NotificationAction.Enable,
)

internal enum class NotificationAction { Enable, Test, Setup }

class MainActivity : ComponentActivity() {
    internal var preferences by mutableStateOf(FalahPreferences())
        private set
    internal var systemLanguage by mutableStateOf("en")
        private set
    internal var gettingLocation by mutableStateOf(false)
        private set
    internal var locationMessage by mutableStateOf<String?>(null)
    internal var permissionPrompt by mutableStateOf<PermissionPrompt?>(null)
    internal var exactAlarmsAllowed by mutableStateOf(false)
        private set
    internal var batteryUnrestricted by mutableStateOf(false)
        private set
    internal var notificationSettingsRevision by mutableStateOf(0)
        private set
    internal var notificationsAllowed by mutableStateOf(false)
        private set

    internal val supportsExactAlarmSettings get() = Build.VERSION.SDK_INT >= 31

    private val store by lazy { FalahStore(this) }
    internal val locationDirectory by lazy { LocationDirectory(this) }
    private val locationManager by lazy { getSystemService(LocationManager::class.java) }
    private val handler = Handler(Looper.getMainLooper())
    private var locationListener: LocationListener? = null
    private var locationTimeout: Runnable? = null
    private var resolvingLocation: Job? = null
    private var lastLocationLookup: Long? = null
    private var locationGeneration = 0

    private val locationPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    private val locationRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (!preferences.useDeviceLocation) return@registerForActivityResult
        if (hasLocationPermission()) findLocation()
        else if (locationPermissions.none(::shouldShowRequestPermissionRationale)) {
            permissionPrompt = PermissionPrompt(location = true, openSettings = true)
        } else {
            locationMessage = "locationFailure"
        }
    }
    private val notificationsRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) completeNotificationRequest(NotificationAction.Enable)
        else finishNotificationDenial()
    }
    private var pendingNotificationTest: PrayerNotificationTest? = null

    private val notificationTestRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            completeNotificationRequest(NotificationAction.Test)
        } else {
            pendingNotificationTest = null
            finishNotificationDenial()
        }
    }

    private val setupNotificationsRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) completeNotificationRequest(NotificationAction.Setup)
        else finishNotificationDenial()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        preferences = store.read()
        if (BuildConfig.DEBUG && savedInstanceState != null) {
            savedInstanceState.getString("debugNotificationPrayer")?.let { prayer ->
                pendingNotificationTest = PrayerNotificationTest(
                    prayer,
                    savedInstanceState.getInt("debugNotificationOffset"),
                    savedInstanceState.getBoolean("debugNotificationSound"),
                )
            }
        }
        applySplashAppearance()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) {
                usesDarkTheme(it.configuration)
            },
        )
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        updateSystemBarAppearance()
        refreshPermissionStatus()
        setContent { FalahApp(this) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        pendingNotificationTest?.let { test ->
            outState.putString("debugNotificationPrayer", test.prayer)
            outState.putInt("debugNotificationOffset", test.offsetMinutes)
            outState.putBoolean("debugNotificationSound", test.audible)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        systemLanguage = resources.configuration.locales[0].language
        refreshPermissionStatus()
        notificationSettingsRevision++
        refreshPrayerServices(this)
        val last = lastLocationLookup
        if (preferences.useDeviceLocation && hasLocationPermission() && !gettingLocation &&
            (last == null || SystemClock.elapsedRealtime() - last >= 120_000)
        ) {
            findLocation()
        }
    }

    private fun refreshPermissionStatus() {
        notificationsAllowed = canPostPrayerNotifications(this)
        exactAlarmsAllowed = Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        batteryUnrestricted = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    }

    override fun onStop() {
        super.onStop()
        stopLocation()
    }

    internal fun updatePreferences(value: FalahPreferences) {
        val appearanceChanged = preferences.theme != value.theme
        preferences = value
        store.save(value)
        if (appearanceChanged) applySplashAppearance()
        updateSystemBarAppearance()
        refreshPrayerServices(this)
    }

    private fun applySplashAppearance() {
        if (Build.VERSION.SDK_INT < 31) return
        val mode = when (preferences.theme) {
            "dark" -> UiModeManager.MODE_NIGHT_YES
            "light" -> UiModeManager.MODE_NIGHT_NO
            else -> UiModeManager.MODE_NIGHT_AUTO
        }
        getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateSystemBarAppearance()
        refreshPrayerServices(this)
    }

    private fun updateSystemBarAppearance() {
        val dark = usesDarkTheme(resources.configuration)
        val brandedBars = preferences.setupComplete && preferences.reliabilitySetupComplete &&
            usesHybridLightBars(preferences, dark)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark && !brandedBars
            isAppearanceLightNavigationBars = !dark && !brandedBars
        }
    }

    private fun usesDarkTheme(configuration: Configuration): Boolean = when (preferences.theme) {
        "dark" -> true
        "light" -> false
        else -> (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    internal fun saveLocation(place: LocatedPrayerPlace) {
        locationMessage = null
        updatePreferences(
            preferences.copy(
                location = place.location,
                country = place.country,
                cityId = place.cityId,
                districtId = place.districtId,
                district = place.district,
            ),
        )
    }

    internal fun setUseDeviceLocation(enabled: Boolean) {
        if (!enabled) {
            stopLocation()
            locationMessage = null
        }
        updatePreferences(preferences.copy(useDeviceLocation = enabled))
        if (enabled) requestLocation()
    }

    internal fun requestLocation() {
        if (gettingLocation) return
        locationMessage = null
        when {
            hasLocationPermission() -> findLocation()
            locationPermissions.any(::shouldShowRequestPermissionRationale) ->
                permissionPrompt = PermissionPrompt(location = true, openSettings = false)
            else -> locationRequest.launch(locationPermissions)
        }
    }

    internal fun setNotifications(enabled: Boolean) {
        if (enabled) requestNotificationPermission(NotificationAction.Enable)
        else updatePreferences(preferences.copy(notifications = false))
    }

    internal fun sendTestNotification(test: PrayerNotificationTest) {
        if (!BuildConfig.DEBUG) return
        pendingNotificationTest = test
        requestNotificationPermission(NotificationAction.Test)
    }

    internal fun grantSetupNotifications() {
        requestNotificationPermission(NotificationAction.Setup)
    }

    private fun requestNotificationPermission(action: NotificationAction) {
        when {
            canPostPrayerNotifications(this) -> completeNotificationRequest(action)
            Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ->
                permissionPrompt = PermissionPrompt(location = false, openSettings = true)
            shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) ->
                permissionPrompt = PermissionPrompt(location = false, openSettings = false, notificationAction = action)
            else -> launchNotificationRequest(action)
        }
    }

    private fun launchNotificationRequest(action: NotificationAction) {
        val launcher = when (action) {
            NotificationAction.Enable -> notificationsRequest
            NotificationAction.Test -> notificationTestRequest
            NotificationAction.Setup -> setupNotificationsRequest
        }
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun completeNotificationRequest(action: NotificationAction) {
        notificationsAllowed = canPostPrayerNotifications(this)
        if (!notificationsAllowed) {
            finishNotificationDenial()
            return
        }
        when (action) {
            NotificationAction.Test -> {
                pendingNotificationTest?.let { test ->
                    val current = preferences
                    lifecycleScope.launch { postDebugPrayerNotification(this@MainActivity, current, test) }
                }
                pendingNotificationTest = null
            }
            NotificationAction.Enable -> updatePreferences(preferences.copy(notifications = true))
            NotificationAction.Setup -> Unit
        }
    }

    private fun finishNotificationDenial() {
        notificationsAllowed = canPostPrayerNotifications(this)
        if (!shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            permissionPrompt = PermissionPrompt(location = false, openSettings = true)
        }
    }

    internal fun continuePermission(prompt: PermissionPrompt) {
        permissionPrompt = null
        when {
            prompt.openSettings -> openSystemSettings()
            prompt.location -> locationRequest.launch(locationPermissions)
            Build.VERSION.SDK_INT >= 33 -> launchNotificationRequest(prompt.notificationAction)
        }
    }

    internal fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= 31) {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", packageName, null)))
        }
    }

    internal fun openBatterySettings() {
        val app = Uri.fromParts("package", packageName, null)
        // AOSP Settings exposes this per-app page through a non-SDK intent action.
        val batterySettings = Intent("android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL", app)
            .setPackage("com.android.settings")
            .putExtra("request_ignore_background_restriction", true)
        try {
            startActivity(batterySettings)
        } catch (_: ActivityNotFoundException) {
            openSystemSettings()
        } catch (_: SecurityException) {
            openSystemSettings()
        }
    }

    internal fun openSystemSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    private fun hasLocationPermission(): Boolean =
        locationPermissions.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    @SuppressLint("MissingPermission")
    private fun findLocation() {
        stopLocation()
        if (!hasLocationPermission()) return
        gettingLocation = true
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val providers = if (fine) {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "fused")
        } else {
            listOf(LocationManager.NETWORK_PROVIDER, "fused")
        }
        val listener = LocationListener { location -> applyLocation(location) }
        locationListener = listener
        try {
            val enabled = providers.filter { provider ->
                provider in locationManager.allProviders && locationManager.isProviderEnabled(provider)
            }
            val last = enabled.mapNotNull(locationManager::getLastKnownLocation).maxByOrNull { it.elapsedRealtimeNanos }
            val age = last?.let { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos }
            if (last != null && age != null && age in 0..TimeUnit.MINUTES.toNanos(2)) {
                applyLocation(last)
                return
            }
            if (enabled.isEmpty()) {
                failLocation()
                return
            }
            enabled.forEach { locationManager.requestLocationUpdates(it, 0L, 0f, listener, Looper.getMainLooper()) }
            locationTimeout = Runnable {
                if (last != null && age != null && age in 0..TimeUnit.MINUTES.toNanos(15)) applyLocation(last)
                else failLocation()
            }.also { handler.postDelayed(it, 15_000) }
        } catch (_: SecurityException) {
            failLocation()
        } catch (_: IllegalArgumentException) {
            failLocation()
        }
    }

    private fun applyLocation(location: Location) {
        stopLocation()
        if (!preferences.useDeviceLocation) return
        gettingLocation = true
        val generation = locationGeneration
        resolvingLocation = lifecycleScope.launch {
            try {
                val countryAndCity = locationDirectory.resolve(
                    location.latitude, location.longitude, ZoneId.systemDefault().id,
                    preferences.languageCode(systemLanguage),
                )
                if (preferences.useDeviceLocation) {
                    saveLocation(countryAndCity)
                    if (countryAndCity.location.name == "coordinates") locationMessage = "locationNameUnavailable"
                    lastLocationLookup = SystemClock.elapsedRealtime()
                }
            } catch (_: java.io.IOException) {
                locationMessage = "locationFailure"
            } catch (_: IllegalArgumentException) {
                locationMessage = "locationFailure"
            } finally {
                if (generation == locationGeneration) gettingLocation = false
            }
        }
    }

    private fun failLocation() {
        stopLocation()
        locationMessage = "locationFailure"
    }

    private fun stopLocation() {
        locationGeneration++
        resolvingLocation?.cancel()
        resolvingLocation = null
        locationTimeout?.let(handler::removeCallbacks)
        locationTimeout = null
        locationListener?.let { listener -> runCatching { locationManager.removeUpdates(listener) } }
        locationListener = null
        gettingLocation = false
    }
}
