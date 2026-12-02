package com.example.data

import com.example.BuildConfig

/**
 * Centralized Supabase client configuration for TMPROCLUBS.
 * Reads the official public project URL and publishable key from BuildConfig (with direct project defaults).
 * Never store or expose a Supabase service_role key inside the Android client.
 */
object SupabaseConfig {
    const val EVENT_COVERS_BUCKET: String = "event-covers"

    private const val DEFAULT_PROJECT_URL: String = "https://zskjbsgtwihzzhrburxl.supabase.co"
    private const val DEFAULT_PUBLISHABLE_KEY: String = "sb_publishable_eQG6lFCVxDLxVxsZBtcWxA_2giBLT-j"

    fun projectUrl(): String {
        val fromBuildConfig = sanitizeUrl(BuildConfig.SUPABASE_URL)
        return fromBuildConfig.ifBlank { DEFAULT_PROJECT_URL }
    }

    fun anonKey(): String {
        val fromBuildConfig = sanitizeAnonKey(BuildConfig.SUPABASE_ANON_KEY)
        return fromBuildConfig.ifBlank { DEFAULT_PUBLISHABLE_KEY }
    }

    fun isConfigured(): Boolean = projectUrl().isNotBlank() && anonKey().isNotBlank()

    fun publicStorageObjectUrl(bucket: String, objectPath: String): String {
        val base = projectUrl()
        val cleanPath = objectPath.trimStart('/')
        return "$base/storage/v1/object/public/$bucket/$cleanPath"
    }

    fun sqlEditorUrl(): String {
        val url = projectUrl()
        val host = url.removePrefix("https://").removePrefix("http://").substringBefore("/")
        val projectRef = host.substringBefore(".")
        return if (projectRef.isNotBlank() && host.endsWith("supabase.co")) {
            "https://supabase.com/dashboard/project/$projectRef/sql/new"
        } else {
            "https://supabase.com/dashboard"
        }
    }

    private fun sanitizeUrl(raw: String): String {
        var clean = raw.trim().replace(" ", "").trimEnd('/')
        if (clean.isBlank() || clean.contains("YOUR_PROJECT_ID")) return ""
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "https://$clean"
        }
        val subpathMarkers = listOf("/rest/v1", "/auth/v1", "/storage/v1", "/project/")
        for (marker in subpathMarkers) {
            val idx = clean.indexOf(marker)
            if (idx > 8) {
                clean = clean.substring(0, idx)
            }
        }
        return clean.trimEnd('/')
    }

    private fun sanitizeAnonKey(raw: String): String {
        val clean = raw.trim().removePrefix("Bearer ").removePrefix("bearer ").trim()
        if (clean.isBlank() || clean == "YOUR_SUPABASE_ANON_KEY") return ""
        return clean
    }
}
