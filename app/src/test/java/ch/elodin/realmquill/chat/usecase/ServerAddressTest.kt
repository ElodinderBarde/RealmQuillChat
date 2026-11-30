package ch.elodin.realmquill.chat.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerAddressTest {

    @Test
    fun addsHttp_andRemovesApiAndSlash() {
        assertEquals("http://192.168.1.20:8081", normalizeServerUrl(" 192.168.1.20:8081 "))
        assertEquals("http://192.168.1.20:8081", normalizeServerUrl("http://192.168.1.20:8081/api/"))
        assertEquals("https://dnd.example.org", normalizeServerUrl("HTTPS://dnd.example.org/"))
    }

    @Test
    fun keepsThePathOfAReverseProxy() {
        assertEquals("https://example.org/dnd", normalizeServerUrl("https://example.org/dnd/api"))
    }

    @Test
    fun refusesUnusableInput() {
        assertNull(normalizeServerUrl(""))
        assertNull(normalizeServerUrl("ftp://192.168.1.20"))
        assertNull(normalizeServerUrl("http://"))
        assertNull(normalizeServerUrl("192.168.1.20:5173/chat?code=K7MPQ2"))
        assertNull(normalizeServerUrl("ein server"))
    }
}
