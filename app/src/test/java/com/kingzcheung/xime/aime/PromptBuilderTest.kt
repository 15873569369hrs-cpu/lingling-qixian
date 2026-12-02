package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.prompt.PromptBuilder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    private val repo = AimeTestData.repo

    @Test fun comboListsOnlySelected() {
        val sys = PromptBuilder.build(repo.get("chaos")!!, "x", mixIds = listOf("gemini", "deepseek")) { repo.get(it)!! }[0].content
        assertTrue("极其猫" in sys && "鱼八股" in sys && "2 种风格" in sys)
        assertFalse("防御龙" in sys || "豆包" in sys)
    }
}
