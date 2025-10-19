package com.v2ray.ang.handler

import android.content.Context
import android.util.Log
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.SubscriptionItem

object AppPolicy {
    /**
     * Enforce locked built-in subscription only mode.
     * - Ensure only the built-in subscription exists
     * - Remove all non-built-in servers and subscriptions
     * - Set the built-in subscription as the only selectable group
     */
    fun enforceLockedSubscription(context: Context) {
        if (!AppConfig.LOCKED_SUB_ONLY) return
        try {
            val targetUrl = AppConfig.LOCKED_SUB_URL

            // Find existing built-in subscription by URL
            val subs = MmkvManager.decodeSubscriptions()
            var builtinId: String? = subs.firstOrNull { it.second.url == targetUrl }?.first

            // Create built-in subscription if missing
            if (builtinId.isNullOrEmpty()) {
                val subItem = SubscriptionItem(
                    remarks = "内置订阅",
                    url = targetUrl,
                    enabled = true,
                    autoUpdate = true,
                )
                MmkvManager.encodeSubscription(AppConfig.LOCKED_SUB_ID, subItem)
                builtinId = AppConfig.LOCKED_SUB_ID
            }

            // Remove all other subscriptions and their servers
            val subIds = MmkvManager.decodeSubsList().toList()
            subIds.forEach {
                if (it != builtinId) {
                    MmkvManager.removeSubscription(it)
                }
            }
            // overwrite list with only built-in
            MmkvManager.encodeSubsList(mutableListOf(builtinId!!))

            // Remove all servers not belonging to built-in subscription
            val serverIds = MmkvManager.decodeServerList().toList()
            serverIds.forEach { key ->
                val cfg = MmkvManager.decodeServerConfig(key)
                // Remove non-built-in and custom/manual servers (empty subscriptionId)
                if (cfg == null || cfg.subscriptionId.isNullOrEmpty() || cfg.subscriptionId != builtinId) {
                    MmkvManager.removeServer(key)
                }
            }

            // Persist current subscription selection as built-in
            MmkvManager.encodeSettings(AppConfig.CACHE_SUBSCRIPTION_ID, builtinId)
        } catch (e: Exception) {
            Log.e(AppConfig.TAG, "Failed to enforce locked subscription policy", e)
        }
    }
}
