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
    @Test fun dialogOmitsOnlyTheVersionAndDownloadLinksItAlreadyDisplays() {
        val url = "https://github.com/f3ngka0/youwu/releases/download/v2.0.2/youwu-2.0.2.apk"
        val info = UpdateInfo("2.0.2", "有梧 2.0.2", "", "", url, true)
        val notes = "\uFEFF# 有梧 2.0.2\n\n[下载]($url) | [镜像](${info.mirrorUrl})\n\n## 修复\n\n- 设备管理"
        val root = dialogNotes(info.copy(notes = notes))
        assertEquals("修复", noteText(root.firstChild, Color.Blue, Color.Gray).text)
        assertEquals("设备管理", noteText(root.lastChild, Color.Blue, Color.Gray).text)

        val custom = dialogNotes(info.copy(notes = "# 新功能\n\n[教程](https://example.org)"))
        assertEquals("新功能", noteText(custom.firstChild, Color.Blue, Color.Gray).text)
        val mixed = dialogNotes(info.copy(notes = "[下载]($url) | [教程](https://example.org)"))
        assertEquals("下载 | 教程", noteText(mixed.firstChild, Color.Blue, Color.Gray).text)
        val noApk = dialogNotes(info.copy(notes = "[下载]($url)", apkUrl = null))
        assertNotNull(noApk.firstChild)
    }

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
