package com.kingzcheung.xime.aime

import com.kingzcheung.xime.aime.engine.Debouncer
import com.kingzcheung.xime.aime.engine.TransformEngine
import com.kingzcheung.xime.aime.engine.TransformRequest
import com.kingzcheung.xime.aime.engine.TransformResult
import com.kingzcheung.xime.aime.engine.TransformState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransformEngineTest {
    /** backgroundScope 的任务不受 advanceUntilIdle 驱动，显式推进虚拟时间。 */
    private fun TestScope.settle() { advanceTimeBy(5_000); runCurrent() }
    private fun req(pid: String, text: String = "今天好累") = TransformRequest(pid, null, text, 1, manual = false)
    private fun ok(r: TransformRequest, out: String) = TransformResult(r, listOf(out), 10, retried = false, fellBack = false, error = null)

    @Test fun debounceFiresOnceAfterPause() = runTest {
        val fired = mutableListOf<String>()
        val d = Debouncer(backgroundScope) { 800 }
        for (i in 1..5) { d.onTextChanged("今天$i") { fired += it }; advanceTimeBy(100) }
        advanceTimeBy(699); runCurrent()  // 距最后一次输入 799ms
        assertEquals(emptyList<String>(), fired)
        advanceTimeBy(2); runCurrent()
        assertEquals(listOf("今天5"), fired)
    }

    @Test fun newInputCancelsInFlight() = runTest {
        var calls = 0; var completed = 0
        val engine = TransformEngine(backgroundScope) { r -> calls++; delay(1000); completed++; ok(r, "x${r.text}") }
        engine.submit(req("claude", "甲")); runCurrent()
        engine.submit(req("claude", "乙")); settle()
        assertEquals(2, calls); assertEquals(1, completed)
        assertEquals("x乙", (engine.state.value as TransformState.Done).result.candidates[0])
    }

    @Test fun cacheHitSkipsNetwork() = runTest {
        var calls = 0
        val engine = TransformEngine(backgroundScope) { r -> calls++; ok(r, "y") }
        engine.submit(req("claude")); settle()
        engine.submit(req("gemini")); settle()
        engine.submit(req("claude")); settle()
        assertEquals(2, calls)
        assertEquals("claude", (engine.state.value as TransformState.Done).result.request.personaId)
    }

    /** 用户 12-02：同一句话手动再转一次要有差异，手动转换不走缓存。 */
    @Test fun manualConvertAlwaysAsksAgain() = runTest {
        var calls = 0
        val engine = TransformEngine(backgroundScope) { r -> calls++; ok(r, "v$calls") }
        engine.submit(req("claude").copy(manual = true)); settle()
        engine.submit(req("claude").copy(manual = true)); settle()
        assertEquals(2, calls)
        assertEquals("v2", (engine.state.value as TransformState.Done).result.candidates[0])
        // 自动转换仍可用上次的结果，省一次请求
        engine.submit(req("claude")); settle()
        assertEquals(2, calls)
    }

    /** Review Focus 2：gpt 在途时切到 gemini，gpt 的结果不能显示出来。 */
    @Test fun staleResultForOtherPersonaIsDropped() = runTest {
        val gate = CompletableDeferred<Unit>()
        val engine = TransformEngine(backgroundScope) { r ->
            if (r.personaId == "gpt") { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { gate.await() } }
            ok(r, r.personaId)
        }
        engine.submit(req("gpt")); runCurrent()
        engine.submit(req("gemini")); runCurrent()
        gate.complete(Unit); settle()
        val s = engine.state.value
        assertTrue(s.toString(), s is TransformState.Done && s.result.request.personaId == "gemini")
    }

    @Test fun fellBackBecomesFailed() = runTest {
        val engine = TransformEngine(backgroundScope) { r -> TransformResult(r, listOf(r.text), 5, true, true, "HTTP 500") }
        engine.submit(req("claude")); settle()
        assertTrue(engine.state.value is TransformState.Failed)
    }
}
