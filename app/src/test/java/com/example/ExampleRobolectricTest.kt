package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.PlatformType
import com.example.data.SupabaseConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("TM ProClubs", appName)
    }

    @Test
    fun `verify supabase direct configuration and platform options`() {
        assertTrue(SupabaseConfig.isConfigured())
        assertEquals("https://zskjbsgtwihzzhrburxl.supabase.co", SupabaseConfig.projectUrl())
        val selectable = PlatformType.playerSelectablePlatforms
        assertEquals(
            listOf(PlatformType.PS5, PlatformType.PS4, PlatformType.XBOX, PlatformType.PC),
            selectable
        )
    }
}
