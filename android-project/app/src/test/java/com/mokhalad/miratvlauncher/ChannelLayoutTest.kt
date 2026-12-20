package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.data.AppChannel
import com.mokhalad.miratvlauncher.data.AppChannelProgram
import com.mokhalad.miratvlauncher.data.channelProgramEntries
import com.mokhalad.miratvlauncher.data.channelsByVisibleApp
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.sanitized
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ChannelLayoutTest {
    private val program = AppChannelProgram("Program", "", "https://example.com")
    private fun channel(id: Long, owner: String, programs: List<AppChannelProgram> = listOf(program)) =
        AppChannel(id, "Channel $id", owner, programs)

    @Test fun channelsBelongToVisibleOwnerOnly() {
        val a = channel(1, "app.a")
        val b = channel(2, "app.b")
        val c = channel(3, "app.a")
        val hidden = channel(4, "hidden")
        val empty = channel(5,"app.b", emptyList())
        val result = channelsByVisibleApp(listOf(a,b,c,hidden,empty), setOf("app.a","app.b"))
        assertEquals(listOf(a,c), result["app.a"])
        assertEquals(listOf(b), result["app.b"])
        assertFalse(result.containsKey("hidden"))
        assertTrue(channelsByVisibleApp(listOf(a), emptySet()).isEmpty())
    }

    @Test fun programIdentityIsStableEvenForDuplicateTitles() {
        val entries = channelProgramEntries(listOf(channel(1,"app.a",listOf(program,program)),channel(2,"app.a")))
        assertEquals(listOf("1:0","1:1","2:0"),entries.map{it.key})
        assertEquals(listOf(1L,1L,2L),entries.map{it.channel.id})
        assertEquals(listOf(program,program,program),entries.map{it.program})
    }

    @Test fun channelAppearancePreservesPreviousSettingsAndClampsOpacity() {
        val legacy = Json.decodeFromString<MiraSettings>("""{"cardOpacity":0.42,"showAppChannels":true}""").sanitized()
        assertNull(legacy.channelCardOpacity)
        assertTrue(legacy.showChannelCardBackground)
        assertEquals(.42f, legacy.channelCardOpacity ?: legacy.cardOpacity, .0001f)
        val custom = legacy.copy(channelCardOpacity=1.5f,showChannelCardBackground=false).sanitized()
        assertEquals(1f,custom.channelCardOpacity!!,.0001f)
        assertFalse(custom.showChannelCardBackground)
        assertNull(legacy.copy(channelCardOpacity=Float.NaN).sanitized().channelCardOpacity)
    }
}
