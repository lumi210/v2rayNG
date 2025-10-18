package com.v2ray.ang.handler

import android.net.Uri
import android.util.Log
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.dto.ProfileItem
import com.v2ray.ang.dto.SubscriptionItem

/**
 * Centralizes the single fixed subscription policy enforced by this build.
 * All subscription and server mutations should go through this manager to ensure
 * user data stays aligned with the fixed backend configuration.
 */
object FixedSubscriptionManager {

    const val FIXED_SUBSCRIPTION_ID: String = "fixed-subscription"

    val fixedSubscriptionUrl: String
        get() = BuildConfig.FIXED_SUB_URL

    fun isFixedSubscription(id: String?): Boolean = id == FIXED_SUBSCRIPTION_ID

    fun isFixedSubscriptionUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.trim().trimEnd('/').equals(fixedSubscriptionUrl.trim().trimEnd('/'), ignoreCase = true)
    }

    fun allowsManualImport(): Boolean = false

    fun allowsManualSubscriptionManagement(): Boolean = false

    fun allowsManualServerManagement(): Boolean = false

    fun sanitize(subscription: SubscriptionItem?): SubscriptionItem {
        val base = subscription?.copy() ?: SubscriptionItem()
        return base.copy(
            remarks = defaultRemarks(),
            url = fixedSubscriptionUrl,
            enabled = true,
            autoUpdate = true,
            filter = null,
            intelligentSelectionFilter = null,
            allowInsecureUrl = false
        )
    }

    fun shouldRetain(profile: ProfileItem?): Boolean = profile?.subscriptionId == FIXED_SUBSCRIPTION_ID

    fun enforce() {
        try {
            val currentIds = MmkvManager.decodeSubsList().toList()
            currentIds.filterNot { isFixedSubscription(it) }.forEach { id ->
                MmkvManager.removeSubscription(id)
            }

            val existing = MmkvManager.decodeSubscription(FIXED_SUBSCRIPTION_ID)
            val sanitized = sanitize(existing)
            MmkvManager.encodeSubscription(FIXED_SUBSCRIPTION_ID, sanitized)
            MmkvManager.encodeSubsList(mutableListOf(FIXED_SUBSCRIPTION_ID))

            val serverIds = MmkvManager.decodeServerList().toList()
            serverIds.forEach { guid ->
                val profile = MmkvManager.decodeServerConfig(guid)
                if (!shouldRetain(profile)) {
                    MmkvManager.removeServer(guid)
                }
            }

            val remainingServers = MmkvManager.decodeServerList()
            if (remainingServers.isNotEmpty()) {
                val selected = MmkvManager.getSelectServer()
                if (selected.isNullOrBlank() || !remainingServers.contains(selected)) {
                    MmkvManager.setSelectServer(remainingServers.first())
                }
            }
        } catch (t: Throwable) {
            Log.e(AppConfig.TAG, "Failed to enforce fixed subscription policy", t)
        }
    }

    private fun defaultRemarks(): String {
        return runCatching { Uri.parse(fixedSubscriptionUrl).host }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: fixedSubscriptionUrl
    }
}
