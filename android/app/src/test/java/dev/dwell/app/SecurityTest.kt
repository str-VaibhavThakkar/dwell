package dev.dwell.app

import org.junit.Assert.*
import org.junit.Test

class SecurityTest {
    @Test fun tokenIsLongAndRandom() {
        val a = Security.newToken(); val b = Security.newToken()
        assertEquals(32, a.length)
        assertTrue(a.length >= Security.MIN_TOKEN_LEN)
        assertNotEquals(a, b)
        assertTrue(a.matches(Regex("^[0-9a-f]{32}$")))
    }

    @Test fun tokenCompare() {
        assertTrue(Security.tokenMatches("abc", "abc"))
        assertFalse(Security.tokenMatches("abd", "abc"))
        assertFalse(Security.tokenMatches(null, "abc"))
        assertFalse(Security.tokenMatches("", ""))
    }

    @Test fun packageAndActivityRejectShellInjection() {
        assertTrue(Security.isValidPackage("dev.dwell.app"))
        assertTrue(Security.isValidActivity("dev.dwell.app.MainActivity"))
        assertTrue(Security.isValidActivity(".MainActivity"))
        assertTrue(Security.isValidActivity("com.foo.Outer\$Inner"))
        listOf("a.b;reboot", "a.b && id", "a.b\$(id)", "a.b`id`", "a.b|sh", "a.b c", "nodots", "a.b\nid", "")
            .forEach { assertFalse(it, Security.isValidPackage(it)) }
        listOf(".Main;reboot", "Main && id", "Main\$(id) ", "Main`id`", "Main/x", "")
            .forEach { assertFalse(it, Security.isValidActivity(it)) }
    }

    @Test fun soundNamesBlockTraversal() {
        assertTrue(Security.isValidSoundName("homecoming.mp3"))
        assertTrue(Security.isValidSoundName("My Song (1).ogg"))
        listOf("../../data/x.mp3", "a/b.mp3", "..mp3", ".hidden.mp3", "x.txt", "x.mp3\u0000", "")
            .forEach { assertFalse(it, Security.isValidSoundName(it)) }
    }

    @Test fun adbKeyMustBeOneLine() {
        val blob = "A".repeat(700)
        assertTrue(Security.isValidAdbKey("$blob= user@host"))
        assertTrue(Security.isValidAdbKey(blob))
        assertFalse(Security.isValidAdbKey("$blob user@host\n$blob evil"))
        assertFalse(Security.isValidAdbKey("short"))
        assertFalse(Security.isValidAdbKey("$blob; rm -rf /"))
    }

    @Test fun hostHeaderGuard() {
        listOf(null, "", "192.168.1.5:8000", "127.0.0.1", "localhost:8000", "[::1]:8000", "dock.local")
            .forEach { assertTrue("$it", Security.isAllowedHost(it)) }
        listOf("evil.com", "evil.com:8000", "192.168.1.5.evil.com", "dock.local.evil.com")
            .forEach { assertFalse(it, Security.isAllowedHost(it)) }
    }

    @Test fun shQuote() {
        assertEquals("'abc'", Security.shQuote("abc"))
        assertEquals("'a'\\''b'", Security.shQuote("a'b"))
    }
}
