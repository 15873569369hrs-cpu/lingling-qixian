package com.kingzcheung.xime.aime

import com.kingzcheung.xime.update.AppUpdateCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 泠泠七弦的应用内更新只查自己的 GitHub 仓库，不查原版 CyIME 的 GitHub 和魔搭。 */
class AppUpdateSourceTest {
    private val repo = "15873569369hrs-cpu/lingling-qixian"

    @Test
    fun updatesComeFromOurOwnRepository() {
        assertTrue(AppUpdateCatalog.RELEASES_API.contains("api.github.com/repos/$repo/releases"))
        assertEquals("https://github.com/$repo/releases", AppUpdateCatalog.RELEASES_PAGE)
        // 国内也不去原版的魔搭页面。
        assertEquals(AppUpdateCatalog.RELEASES_PAGE, AppUpdateCatalog.releasesPage(domestic = true))
        assertEquals(listOf(false), AppUpdateCatalog.sources(domestic = true))
        assertEquals(listOf(false), AppUpdateCatalog.sources(domestic = false))
    }

    @Test
    fun ourApkNamesAreRecognised() {
        val list = """[{"tag_name":"1.15.109","draft":false,"prerelease":false,
            "html_url":"https://github.com/$repo/releases/tag/1.15.109","assets":[
            {"name":"LinglingQixian-1.15.109-arm64-v8a.apk","size":82000000,
             "browser_download_url":"https://github.com/$repo/releases/download/1.15.109/LinglingQixian-1.15.109-arm64-v8a.apk"}]}]"""
        val latest = AppUpdateCatalog.latest(list, full = false, abis = listOf("arm64-v8a"))!!
        assertEquals("1.15.109", latest.version)
        assertEquals("LinglingQixian-1.15.109-arm64-v8a.apk", latest.asset!!.name)
        assertEquals("1.15.109", AppUpdateCatalog.versionOfApk("LinglingQixian-1.15.109-arm64-v8a.apk"))
    }
}
