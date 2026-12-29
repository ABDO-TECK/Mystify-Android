package com.mystify.android

import com.mystify.android.core.DeviceCodeResult
import com.mystify.android.core.InitResult
import com.mystify.android.core.PollResult
import com.mystify.android.core.PollStatus
import com.mystify.android.core.ProxyConfig
import com.mystify.android.core.ProxyMode
import com.mystify.android.core.RestoreResult
import com.mystify.android.core.SimpleResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreModelsTest {

    @Test
    fun parsesInitResult() {
        val ok = InitResult.parse("""{"ok":true,"has_saved_session":true}""")
        assertTrue(ok.ok)
        assertTrue(ok.hasSavedSession)

        val err = InitResult.parse("""{"ok":false,"error":"bad key"}""")
        assertFalse(err.ok)
        assertEquals("bad key", err.error)
    }

    @Test
    fun parsesRestoreResultWithProfile() {
        val json = """
            {
              "ok": true,
              "has_saved_session": true,
              "product": "premium",
              "country": "EG",
              "profile": {
                "uri": "spotify:user:abdo",
                "username": "abdo",
                "display_name": "ABDO",
                "avatar_url": "https://i.scdn.co/image/123"
              }
            }
        """.trimIndent()
        val res = RestoreResult.parse(json)
        assertTrue(res.ok)
        assertNotNull(res.profile)
        assertEquals("ABDO", res.profile?.displayName)
        assertEquals("premium", res.profile?.product)
        assertEquals("EG", res.profile?.country)
    }

    @Test
    fun parsesDeviceCodeAndPollStates() {
        val code = DeviceCodeResult.parse(
            """{"ok":true,"device_code":"dev1","user_code":"ABCD-EFGH","verification_uri":"https://spotify.com/pair","verification_uri_complete":"https://spotify.com/pair?code=ABCD-EFGH","expires_in":300,"interval":5}"""
        )
        assertTrue(code.ok)
        assertEquals("ABCD-EFGH", code.userCode)
        assertEquals("https://spotify.com/pair?code=ABCD-EFGH", code.openUrl)

        assertEquals(PollStatus.PENDING, PollResult.parse("""{"status":"pending"}""").status)
        assertEquals(PollStatus.SLOW_DOWN, PollResult.parse("""{"status":"slow_down"}""").status)
        assertEquals(PollStatus.EXPIRED, PollResult.parse("""{"status":"expired"}""").status)
        assertEquals(PollStatus.DENIED, PollResult.parse("""{"status":"denied"}""").status)

        val approved = PollResult.parse(
            """{"status":"approved","product":"free","country":"US","profile":{"uri":"spotify:user:u1","username":"u1","display_name":"User One","avatar_url":null}}"""
        )
        assertEquals(PollStatus.APPROVED, approved.status)
        assertEquals("User One", approved.profile?.displayName)
        assertEquals(null, approved.profile?.avatarUrl)
    }

    @Test
    fun proxyConfigRoundTripsAndValidates() {
        val manual = ProxyConfig(ProxyMode.SOCKS5, "127.0.0.1", 1080, "user", "pass")
        assertTrue(manual.isReady)
        val parsed = ProxyConfig.parse(manual.toJson())
        assertEquals(manual, parsed)

        val incomplete = ProxyConfig(ProxyMode.HTTP, "", 0)
        assertFalse(incomplete.isReady)
    }

    @Test
    fun parsesSimpleResultWithDetail() {
        val ok = SimpleResult.parse("""{"ok":true,"protocol":"PlayPlay v5"}""", detailKey = "protocol")
        assertTrue(ok.ok)
        assertEquals("PlayPlay v5", ok.detail)
    }
}
