package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.BuildConfig
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Centralized Unity Ads integration for StrikeCam 3D.
 * Uses only the public Game ID and placement IDs — no private Stats API key is bundled in-app.
 * Uses Unity test creatives automatically in debug builds (prevents NO_FILL on emulators/dev APKs)
 * and serves live real ads automatically in release builds.
 */
object UnityAdsManager {
    private const val TAG = "UnityAdsManager"

    const val GAME_ID = "800558502"
    const val BANNER_PLACEMENT_ID = "BP_Banner_Android"
    const val INTERSTITIAL_PLACEMENT_ID = "BP_Interstitial_Android"
    const val REWARDED_PLACEMENT_ID = "BP_Rewarded_Android"

    // Live production ads enabled across all builds with real Game ID & placements.
    const val TEST_MODE: Boolean = false

    // Frequency cap between interstitial ads so players never see excessive ads.
    private const val INTERSTITIAL_COOLDOWN_MS = 60_000L
    private const val NO_FILL_RETRY_DELAY_MS = 45_000L
    private const val BANNER_NO_FILL_BASE_COOLDOWN_MS = 60_000L
    private const val BANNER_NO_FILL_MAX_COOLDOWN_MS = 300_000L

    private val mainHandler = Handler(Looper.getMainLooper())

    private var initRequested = false
    private var isInterstitialLoading = false
    private var isRewardedLoading = false
    private var isShowingFullscreenAd = false
    private var lastInterstitialShownMs = 0L
    private var interstitialRetryRunnable: Runnable? = null
    private var rewardedRetryRunnable: Runnable? = null

    @Volatile
    private var preferStandardBannerOnly = true
    @Volatile
    private var bannerRetryAfterMs = 0L
    @Volatile
    private var bannerConsecutiveNoFills = 0

    fun shouldPreferStandardBanner(): Boolean = preferStandardBannerOnly

    fun canRequestBanner(): Boolean = System.currentTimeMillis() >= bannerRetryAfterMs

    fun remainingBannerCooldownMs(): Long =
        (bannerRetryAfterMs - System.currentTimeMillis()).coerceAtLeast(0L)

    fun onBannerLoadSucceeded() {
        bannerRetryAfterMs = 0L
        bannerConsecutiveNoFills = 0
    }

    fun onBannerLoadFailed(wasLeaderboard: Boolean, isNoFill: Boolean) {
        if (wasLeaderboard) {
            // Remember across screen switches so 728x90 doesn't double-fail on every navigation
            preferStandardBannerOnly = true
        }
        if (isNoFill) {
            // Exponential backoff (60s -> 120s -> 240s -> 300s max) to avoid spamming Unity Ads on NO_FILL
            val shift = bannerConsecutiveNoFills.coerceAtMost(3)
            val delayMs = (BANNER_NO_FILL_BASE_COOLDOWN_MS shl shift).coerceAtMost(BANNER_NO_FILL_MAX_COOLDOWN_MS)
            bannerConsecutiveNoFills = (bannerConsecutiveNoFills + 1).coerceAtMost(4)
            bannerRetryAfterMs = System.currentTimeMillis() + delayMs
        }
    }

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _isInterstitialReady = MutableStateFlow(false)
    val isInterstitialReady: StateFlow<Boolean> = _isInterstitialReady.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    fun initialize(context: Context) {
        if (initRequested || UnityAds.isInitialized) {
            if (UnityAds.isInitialized && !_isInitialized.value) {
                _isInitialized.value = true
                preloadPlacements()
            }
            return
        }
        initRequested = true
        val appContext = context.applicationContext
        mainHandler.postDelayed({
            try {
                if (UnityAds.isInitialized) {
                    _isInitialized.value = true
                    preloadPlacements()
                    return@postDelayed
                }
                UnityAds.initialize(
                    appContext,
                    GAME_ID,
                    TEST_MODE,
                    object : IUnityAdsInitializationListener {
                        override fun onInitializationComplete() {
                            Log.d(TAG, "Unity Ads initialized (gameId=$GAME_ID, testMode=$TEST_MODE)")
                            mainHandler.post {
                                _isInitialized.value = true
                                preloadPlacements()
                            }
                        }

                        override fun onInitializationFailed(
                            error: UnityAds.UnityAdsInitializationError?,
                            message: String?
                        ) {
                            Log.w(TAG, "Unity Ads init failed: $error - $message")
                            mainHandler.post {
                                initRequested = false
                                _isInitialized.value = false
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unity Ads init exception", t)
                initRequested = false
                _isInitialized.value = false
            }
        }, 600L)
    }

    private fun preloadPlacements() {
        loadInterstitial()
        loadRewarded()
    }

    fun loadInterstitial() {
        if (!UnityAds.isInitialized || isInterstitialLoading || _isInterstitialReady.value) return
        interstitialRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        interstitialRetryRunnable = null
        isInterstitialLoading = true
        try {
            UnityAds.load(
                INTERSTITIAL_PLACEMENT_ID,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        Log.d(TAG, "Interstitial loaded: $placementId")
                        isInterstitialLoading = false
                        _isInterstitialReady.value = true
                    }

                    override fun onUnityAdsFailedToLoad(
                        placementId: String?,
                        error: UnityAds.UnityAdsLoadError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Interstitial load failed: $placementId $error - $message")
                        isInterstitialLoading = false
                        _isInterstitialReady.value = false
                        if (error == UnityAds.UnityAdsLoadError.NO_FILL ||
                            error == UnityAds.UnityAdsLoadError.TIMEOUT ||
                            error == UnityAds.UnityAdsLoadError.INTERNAL_ERROR
                        ) {
                            val r = Runnable { loadInterstitial() }
                            interstitialRetryRunnable = r
                            mainHandler.postDelayed(r, NO_FILL_RETRY_DELAY_MS)
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Interstitial load exception", t)
            isInterstitialLoading = false
            _isInterstitialReady.value = false
        }
    }

    fun loadRewarded() {
        if (!UnityAds.isInitialized || isRewardedLoading || _isRewardedReady.value) return
        rewardedRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        rewardedRetryRunnable = null
        isRewardedLoading = true
        try {
            UnityAds.load(
                REWARDED_PLACEMENT_ID,
                object : IUnityAdsLoadListener {
                    override fun onUnityAdsAdLoaded(placementId: String?) {
                        Log.d(TAG, "Rewarded loaded: $placementId")
                        isRewardedLoading = false
                        _isRewardedReady.value = true
                    }

                    override fun onUnityAdsFailedToLoad(
                        placementId: String?,
                        error: UnityAds.UnityAdsLoadError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Rewarded load failed: $placementId $error - $message")
                        isRewardedLoading = false
                        _isRewardedReady.value = false
                        if (error == UnityAds.UnityAdsLoadError.NO_FILL ||
                            error == UnityAds.UnityAdsLoadError.TIMEOUT ||
                            error == UnityAds.UnityAdsLoadError.INTERNAL_ERROR
                        ) {
                            val r = Runnable { loadRewarded() }
                            rewardedRetryRunnable = r
                            mainHandler.postDelayed(r, NO_FILL_RETRY_DELAY_MS)
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Rewarded load exception", t)
            isRewardedLoading = false
            _isRewardedReady.value = false
        }
    }

    /**
     * Shows a between-level interstitial ad if enabled (not ad-free), outside cooldown,
     * not already showing another fullscreen ad, and loaded. Always runs [onFinished].
     */
    fun showInterstitial(
        activity: Activity?,
        noAds: Boolean,
        onFinished: () -> Unit
    ) {
        val now = System.currentTimeMillis()
        if (noAds || activity == null || activity.isFinishing || activity.isDestroyed || isShowingFullscreenAd) {
            onFinished()
            return
        }
        if (now - lastInterstitialShownMs < INTERSTITIAL_COOLDOWN_MS) {
            onFinished()
            return
        }
        if (!UnityAds.isInitialized || !_isInterstitialReady.value) {
            if (UnityAds.isInitialized) loadInterstitial()
            onFinished()
            return
        }

        _isInterstitialReady.value = false
        isShowingFullscreenAd = true
        var finishedOnce = false
        fun finish() {
            mainHandler.post {
                isShowingFullscreenAd = false
                if (!finishedOnce) {
                    finishedOnce = true
                    onFinished()
                }
            }
        }

        try {
            UnityAds.show(
                activity,
                INTERSTITIAL_PLACEMENT_ID,
                UnityAdsShowOptions(),
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Interstitial show failed: $error - $message")
                        loadInterstitial()
                        finish()
                    }

                    override fun onUnityAdsShowStart(placementId: String?) {
                        lastInterstitialShownMs = System.currentTimeMillis()
                    }

                    override fun onUnityAdsShowClick(placementId: String?) = Unit

                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        lastInterstitialShownMs = System.currentTimeMillis()
                        loadInterstitial()
                        finish()
                    }
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Interstitial show exception", t)
            loadInterstitial()
            finish()
        }
    }

    // --- Match & Event Lifecycle Hooks (cooldown-protected, zero mid-combat disruption) ---
    fun onMatchStart() {
        if (UnityAds.isInitialized) {
            loadInterstitial()
            loadRewarded()
        }
    }

    fun onMatchEnd(activity: Activity?, noAds: Boolean, onFinished: () -> Unit = {}) {
        showInterstitial(activity = activity, noAds = noAds, onFinished = onFinished)
    }

    fun onEventComplete(activity: Activity?, noAds: Boolean, onFinished: () -> Unit = {}) {
        showInterstitial(activity = activity, noAds = noAds, onFinished = onFinished)
    }

    fun onRematchReady() {
        if (UnityAds.isInitialized) {
            loadInterstitial()
            loadRewarded()
        }
    }

    /**
     * Shows an optional rewarded video ad. [onRewardEarned] runs ONLY when Unity Ads reports
     * [UnityAds.UnityAdsShowCompletionState.COMPLETED].
     */
    fun showRewarded(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onUnavailable: () -> Unit
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed || isShowingFullscreenAd) {
            onUnavailable()
            return
        }
        if (!UnityAds.isInitialized) {
            initialize(activity.applicationContext)
            onUnavailable()
            return
        }
        if (!_isRewardedReady.value) {
            loadRewarded()
            onUnavailable()
            return
        }

        _isRewardedReady.value = false
        isShowingFullscreenAd = true
        try {
            UnityAds.show(
                activity,
                REWARDED_PLACEMENT_ID,
                UnityAdsShowOptions(),
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        placementId: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) {
                        Log.w(TAG, "Rewarded show failed: $error - $message")
                        isShowingFullscreenAd = false
                        loadRewarded()
                        mainHandler.post(onUnavailable)
                    }

                    override fun onUnityAdsShowStart(placementId: String?) = Unit

                    override fun onUnityAdsShowClick(placementId: String?) = Unit

                    override fun onUnityAdsShowComplete(
                        placementId: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        isShowingFullscreenAd = false
                        loadRewarded()
                        if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                            mainHandler.post(onRewardEarned)
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Rewarded show exception", t)
            isShowingFullscreenAd = false
            loadRewarded()
            onUnavailable()
        }
    }
}

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
