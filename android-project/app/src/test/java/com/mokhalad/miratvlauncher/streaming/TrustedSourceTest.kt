package com.mokhalad.miratvlauncher.streaming

import org.junit.Assert.*
import org.junit.Test

class TrustedSourceTest {
    private val path = "/media/12345678-1234-1234-1234-123456789abc"
    @Test fun acceptsOnlyLocalPeerMediaPath() {
        assertTrue(trustedMediaUrl("http://192.168.1.5:8765$path", "192.168.1.5"))
        assertFalse(trustedMediaUrl("http://192.168.1.6:8765$path", "192.168.1.5"))
        assertFalse(trustedMediaUrl("http://8.8.8.8:8765$path", "8.8.8.8"))
        assertFalse(trustedMediaUrl("http://192.168.1.5:8765/private", "192.168.1.5"))
        assertFalse(trustedMediaUrl("http://192.168.1.5:8765$path?x=y", "192.168.1.5"))
        assertFalse(trustedMediaUrl("http://user@192.168.1.5:8765$path", "192.168.1.5"))
        assertFalse(trustedMediaUrl("https://192.168.1.5:8765$path", "192.168.1.5"))
    }
}
