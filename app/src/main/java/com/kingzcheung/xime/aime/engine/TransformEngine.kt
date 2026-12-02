package com.kingzcheung.xime.aime.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface TransformState {
    data object Idle : TransformState
    data class Loading(val request: TransformRequest) : TransformState
    data class Done(val result: TransformResult) : TransformState
    data class Failed(val result: TransformResult) : TransformState
}

/** 一次只跑一个请求：新请求取消旧的；旧请求（含别的人格）的迟到结果一律丢弃；成功结果进 LRU 缓存（只给自动转换用）。 */
class TransformEngine(
    private val scope: CoroutineScope,
    private val transform: suspend (TransformRequest) -> TransformResult,
) {
    private val _state = MutableStateFlow<TransformState>(TransformState.Idle)
    val state: StateFlow<TransformState> = _state

    private val cache = object : LinkedHashMap<TransformRequest, TransformResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TransformRequest, TransformResult>) = size > CACHE_SIZE
    }
    private var job: Job? = null
    private var generation = 0L

    fun submit(req: TransformRequest) {
        job?.cancel()
        val gen = ++generation
        val key = req.copy(manual = false)
        // 手动转换（点「转换」、↻）每次都重新问模型，同一句话也会有差异（用户 12-02）；自动转换才用缓存省请求。
        if (!req.manual) cache[key]?.let { _state.value = TransformState.Done(it.copy(request = req)); return }
        _state.value = TransformState.Loading(req)
        job = scope.launch {
            val r = transform(req)
            if (gen != generation) return@launch
            if (r.fellBack) _state.value = TransformState.Failed(r)
            else { cache[key] = r; _state.value = TransformState.Done(r) }
        }
    }

    fun clear() { job?.cancel(); generation++; _state.value = TransformState.Idle }

    companion object { const val CACHE_SIZE = 64 }
}

/** 停止输入 delayMs 毫秒后才触发。 */
class Debouncer(private val scope: CoroutineScope, private val delayMs: () -> Long) {
    private var job: Job? = null
    fun onTextChanged(text: String, action: (String) -> Unit) {
        job?.cancel()
        job = scope.launch { delay(delayMs()); action(text) }
    }
    fun cancel() { job?.cancel() }
}
