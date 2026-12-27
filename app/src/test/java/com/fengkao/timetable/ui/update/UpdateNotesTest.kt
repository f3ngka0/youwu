package com.fengkao.timetable.ui.update

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import com.fengkao.timetable.data.update.UpdateInfo
import org.commonmark.node.Heading
import org.commonmark.ext.gfm.tables.TableBlock
import org.junit.Assert.*
import org.junit.Test

class UpdateNotesTest {
    @Test fun rendersGitHubNotes() {
        val root = parseNotes("\uFEFF# 更新\n\n**加粗** `v1_a` [详情](https://github.com) ~~旧版~~\n\n- [x] 已修复\n\n| 项 | 值 |\n|---|---|\n| 1 | 2 |")
        assertTrue(root.firstChild is Heading)
        val out = noteText(root.firstChild.next, Color.Blue, Color.Gray)
        assertEquals("加粗 v1_a 详情 旧版", out.text)
        assertTrue(out.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(out.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
        assertEquals(1, out.getLinkAnnotations(0, out.length).size)
        assertTrue(noteText(root.firstChild.next.next, Color.Blue, Color.Gray).text.contains("☑"))
        assertTrue(root.lastChild is TableBlock)
    }

    @Test fun nonWebNotesStayPlainText() {
        val out = noteText(parseNotes("[打开](intent://test)").firstChild, Color.Blue, Color.Gray)
        assertEquals("打开", out.text)
        assertTrue(out.getLinkAnnotations(0, out.length).isEmpty())
    }

    @Test fun mirrorOnlyForPublicReleaseApks() {
        val url = "https://github.com/f3ngka0/youwu/releases/download/v2.0.2/youwu-2.0.2.apk"
        val info = UpdateInfo("2.0.2", "", "", "", url, true)
        assertEquals("https://gh-proxy.com/$url", info.mirrorUrl)
        for (bad in listOf(null, "$url?token=secret", url.replace("github.com", "github.com.evil.example"),
            url.replace("f3ngka0", "other"), url.replace("https:", "http:"), "$url.zip")) {
            assertNull(info.copy(apkUrl = bad).mirrorUrl)
        }
    }

    @Test
    fun `version compare`() {
        assert(com.fengkao.timetable.data.update.UpdateChecker.isNewer("1.3", "1.2.9"))
        assert(com.fengkao.timetable.data.update.UpdateChecker.isNewer("1.2.1", "1.2.0"))
        assert(!com.fengkao.timetable.data.update.UpdateChecker.isNewer("1.2.0", "1.2.0"))
        assertEquals("1.2.0", com.fengkao.timetable.data.update.UpdateChecker.normalizeVersion("v1.2.0"))
    }
}
