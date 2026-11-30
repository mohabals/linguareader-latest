package com.example.api

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WikipediaBackgroundSync {
    private const val TAG = "WikiBackgroundSync"

    // Checks connectivity and charging states to perform background updates
    fun triggerBackgroundSyncIfNeeded(context: Context, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            try {
                if (isWifiConnected(context) && isDeviceCharging(context)) {
                    Log.d(TAG, "Device is charging and on Wi-Fi. Starting background translation updates...")
                    runSync(context)
                } else {
                    Log.d(TAG, "Background sync conditions not met (requires Wifi + Charging).")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Verification of background sync failed", e)
            }
        }
    }

    private suspend fun runSync(context: Context) {
        val indexList = WikipediaCacheManager.getCachedArticlesIndex(context)
        if (indexList.isEmpty()) return

        for (info in indexList) {
            try {
                // Fetch latest revision from live Wikipedia api
                val latestRev = WikipediaCacheManager.fetchLatestRevisionId(info.lang, info.title)
                if (latestRev != -1L && latestRev != info.revId) {
                    Log.d(TAG, "Article '${info.title}' updated on Wikipedia. Syncing background update...")
                    
                    // Fetch latest article
                    val updatedArticle: com.example.model.WikipediaArticle = WikipediaReaderService.fetchAndParseArticle(
                        info.lang,
                        info.targetLang,
                        info.title
                    )
                    
                    // Pre-translate elements (Incremental updates inside serial loop supporting coroutine suspension)
                    val translatedElements = mutableListOf<com.example.model.WikiElement>()
                    for (element in updatedArticle.elements) {
                        val translated = WikipediaReaderService.translateElement(
                            context = context,
                            lang = info.lang,
                            targetLang = info.targetLang,
                            element = element
                        )
                        translatedElements.add(element.copy(translatedText = translated))
                    }
                    
                    val fullyTranslatedArticle = updatedArticle.copy(elements = translatedElements)
                    
                    // Save to cache
                    WikipediaCacheManager.saveArticleToCache(context, fullyTranslatedArticle)
                    Log.d(TAG, "Background prefetch and sync database successfully updated for: '${info.title}'")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed background sync for article: ${info.title}", e)
            }
        }
    }

    private fun isWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun isDeviceCharging(context: Context): Boolean {
        val batteryStatus: Intent? = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: return false
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
    }
}
