package com.kingzcheung.xime.aime.service

import android.content.Context
import android.util.Log
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.mutableStateOf
import com.kingzcheung.xime.aime.backend.BackendMode
import com.kingzcheung.xime.aime.backend.ProviderConfig
import com.kingzcheung.xime.aime.backend.RemoteBackend
import com.kingzcheung.xime.aime.engine.Debouncer
import com.kingzcheung.xime.aime.engine.TransformEngine
import com.kingzcheung.xime.aime.engine.TransformRequest
import com.kingzcheung.xime.aime.engine.TransformState
import com.kingzcheung.xime.aime.engine.Transformer
import com.kingzcheung.xime.aime.persona.PersonaRepository
import com.kingzcheung.xime.aime.persona.PersonaSource
import com.kingzcheung.xime.aime.prefs.AimePrefs
import com.kingzcheung.xime.aime.prefs.SharedPrefsStore
import com.kingzcheung.xime.aime.provider.ProviderStore
import com.kingzcheung.xime.aime.theme.AIME_THEME_PREFIX
import com.kingzcheung.xime.aime.theme.AimeSkinState
import com.kingzcheung.xime.aime.theme.AimeThemeLoader
import com.kingzcheung.xime.aime.theme.ComboBackground
import com.kingzcheung.xime.settings.FrostedGlassPreferences
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.plugin.SecureValueCipher
import com.kingzcheung.xime.settings.SettingsPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 输入法服务提供给七嘴八舌的最小能力。所有方法在主线程调用。 */
interface AimeHost {
    /** 整框文字及其范围；拿不到返回 null。 */
    fun wholeText(): Pair<String, IntRange>?
    fun textBeforeCursor(): String?
    fun replace(range: IntRange, text: String): Boolean
    fun isComposing(): Boolean
    fun editorInfo(): EditorInfo?
}

/** 把引擎、偏好、皮肤和输入法服务串起来。UI 读这里的 Compose 状态。 */
object AimeController {
    const val TAG = "Aime"
    val ORDER = listOf("claude", "gpt", "gemini", "deepseek", "grok", "doubao", "chaos")

    private lateinit var app: Context
    private var host: AimeHost? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var prefs: AimePrefs; private set
    lateinit var providers: ProviderStore; private set
    val backend = RemoteBackend()
    @Volatile private var repo: PersonaRepository? = null

    // —— UI 状态 ——
    val barVisible = mutableStateOf(true)
    /** 人格条上的顺序：内置 7 位 + 导入的人格。 */
    val personaIds = mutableStateOf(ORDER)
    val persona = mutableStateOf("deepseek")
    val mixIds = mutableStateOf(listOf<String>())
    val autoConvert = mutableStateOf(false)
    val stale = mutableStateOf(false)
    val notice = mutableStateOf<String?>(null)
    val panel = mutableStateOf(Panel.NONE)
    /** PICK：结果条上点小立绘，临时显示人格条换人格。 */
    enum class Panel { NONE, MIX, CONSENT, PICK }

    private var snapshot: Snapshot? = null
    /** 自动替换后可撤销的那一次替换；转换条上显示「已替换 · 撤销」。 */
    val undo = mutableStateOf<UndoReplace?>(null)
    /** 刚回填过候选：回填引起的那次文字变化不能再触发自动转换。 */
    private var pickedPending = false
    private var afterPick: String? = null

    val engine = TransformEngine(scope) { req ->
        val r = repo ?: withContext(Dispatchers.IO) { loadRepo() }
        val t = Transformer(r, backend, providerFor = { providerFor(req.personaId) }, mode = { prefs.backendMode },
            timeoutMs = { if (req.manual) 8000L else 5000L })
        val cfg = providerFor(req.personaId)
        Log.i(TAG, "convert persona=${req.personaId} mode=${prefs.backendMode} provider=${cfg?.id} model=${cfg?.model} " +
            "keyLen=${cfg?.apiKey?.length ?: -1} len=${req.text.length}")
        withContext(Dispatchers.IO) { t.run(req) }.also { r ->
            // 错误信息已在 RemoteBackend 里脱敏，不含 Key。
            Log.i(TAG, "result fellBack=${r.fellBack} retried=${r.retried} ms=${r.latencyMs} err=${r.error}")
        }
    }
    private val debouncer = Debouncer(scope) { prefs.debounceMs }

    fun attach(context: Context, host: AimeHost) {
        this.host = host
        init(context)
    }

    /** 设置页与输入法服务共用；只初始化一次。 */
    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        prefs = AimePrefs.of(app)
        providers = ProviderStore(SharedPrefsStore(app.getSharedPreferences("aime_providers", Context.MODE_PRIVATE)), SecureValueCipher)
        persona.value = prefs.currentPersona
        mixIds.value = prefs.mixIds
        autoConvert.value = prefs.autoConvert
        barVisible.value = prefs.barVisible
        AimeSkinState.effectsWanted = prefs.artEffects
        scope.launch(Dispatchers.IO) { loadRepo() }
        scope.launch { engine.state.collect(::onResult) }
        scope.launch { refreshCombo(prefs.mixIds) }
        // 升级到立绘皮肤后第一次启动：正在用 AI 娘皮肤的，也套用一次立绘皮肤预设。
        if (!prefs.artPresetApplied) {
            prefs.artPresetApplied = true
            if (SettingsPreferences.getKeyboardTheme(app).startsWith(AIME_THEME_PREFIX)) applyArtPreset()
        }
    }

    /**
     * 立绘皮肤预设：CyIME 的「玻璃」会让键盘底变成半透明的宿主界面模糊，立绘只剩两成可见，
     * 和「以立绘为背景」冲突，所以套用立绘皮肤时把它关掉（设置页有说明，用户可再打开）。
     */
    private fun applyArtPreset() {
        runCatching {
            val glass = FrostedGlassPreferences.readProfiles(app)
            if (glass.light.enabled || glass.dark.enabled) FrostedGlassPreferences.saveProfiles(app, glass.withEnabled(false))
        }.onFailure { Log.w(TAG, "art preset: ${it.javaClass.simpleName}") }
    }

    /** 混合组合变了：生成竖条拼图背景并重载主题，混合皮肤立即换成新组合。 */
    private suspend fun refreshCombo(ids: List<String>) {
        val ok = withContext(Dispatchers.IO) { runCatching { ComboBackground.ensure(app, ids) }.getOrDefault(false) }
        if (!ok || AimeThemeLoader.comboIds == ids) return
        AimeThemeLoader.comboIds = ids
        runCatching { KeyboardThemes.reload(app) }.onFailure { Log.w(TAG, "combo reload: ${it.javaClass.simpleName}") }
    }

    /** 设置页：立绘皮肤光效开关。 */
    fun setArtEffects(on: Boolean) {
        prefs.artEffects = on
        AimeSkinState.effectsWanted = on
        AimeSkinState.sync(SettingsPreferences.getKeyboardTheme(app), mixIds.value)
    }

    /** 转换完成且开了「自动替换原文」：直接用第一个候选替换，转换条留着其余候选和撤销。 */
    private fun onResult(state: TransformState) {
        if (state !is TransformState.Done || !prefs.autoReplace || undo.value != null) return
        val s = snapshot ?: return
        if (state.result.request.text != s.text) return
        val first = state.result.candidates.firstOrNull() ?: return
        val h = host ?: return
        if (!ReplaceGuard.canReplace(s, h.wholeText())) { stale.value = true; return }
        if (h.replace(s.range, first)) {
            undo.value = UndoReplace(s.text, s.range.first, first)
            pickedPending = true; debouncer.cancel()
        }
    }

    fun undoReplace() {
        val h = host ?: return
        val u = undo.value ?: return
        if (!u.canUndo(h.wholeText())) { notice.value = "内容已变化，没法撤销"; undo.value = null; return }
        if (h.replace(u.writtenRange, u.original)) {
            undo.value = null; stale.value = false
            pickedPending = true; debouncer.cancel()
        }
    }

    fun detach(host: AimeHost) { if (this.host === host) this.host = null }

    private fun loadRepo(): PersonaRepository {
        repo?.let { return it }
        val assets = PersonaSource("assets") {
            val am = app.assets
            am.list("aime/personas").orEmpty().mapNotNull { id ->
                runCatching { "$id/persona.json" to am.open("aime/personas/$id/persona.json").bufferedReader().use { it.readText() } }.getOrNull()
            }.toMap()
        }
        val user = PersonaSource("user") {
            File(app.filesDir, "aime/personas").listFiles().orEmpty().filter { File(it, "persona.json").isFile }
                .associate { "${it.name}/persona.json" to File(it, "persona.json").readText() }
        }
        return PersonaRepository(listOf(assets, user)).also { r ->
            repo = r
            val extra = r.all().map { it.id }.filter { it !in ORDER }
            scope.launch { personaIds.value = ORDER.dropLast(1) + extra + ORDER.last() }
        }
    }

    /** 「测试连接」：用固定样例句走一次完整转换。返回 (耗时毫秒, 结果或原因)。 */
    suspend fun testProvider(cfg: ProviderConfig, personaId: String = "deepseek"): Pair<Long, String> = withContext(Dispatchers.IO) {
        val t = Transformer(loadRepo(), backend, providerFor = { cfg }, mode = { BackendMode.REMOTE }, timeoutMs = { 10_000L })
        val r = t.run(TransformRequest(personaId, null, SAMPLE, 1, manual = true))
        r.latencyMs to (if (r.fellBack) "失败：${r.error ?: "未知"}" else r.candidates.first())
    }

    const val SAMPLE = "今天加班到十点，真的不想干了。"

    /** 导入人格包后调用。 */
    fun reloadPersonas() {
        repo = null
        com.kingzcheung.xime.aime.ui.AimeImages.invalidate()
        scope.launch(Dispatchers.IO) { loadRepo(); AimeThemeLoader.load(app) }
    }

    private fun providerFor(personaId: String): ProviderConfig? {
        val bind = prefs.personaBinding[personaId]
        val base = bind?.let { providers.get(it.first) } ?: providers.default ?: return null
        return if (bind != null && bind.second.isNotBlank()) base.copy(model = bind.second) else base
    }

    // —— 服务回调 ——
    fun onStartInput(info: EditorInfo?) {
        if (!::app.isInitialized) return
        engine.clear(); snapshot = null; stale.value = false; notice.value = null; afterPick = null; pickedPending = false
        undo.value = null
        // 设置页可能改过偏好：每次弹出键盘时同步一次。
        persona.value = prefs.currentPersona; mixIds.value = prefs.mixIds; autoConvert.value = prefs.autoConvert
        if (prefs.autoConvert && prefs.backendMode != BackendMode.RULES) providerFor(persona.value)?.let(backend::prewarm)
    }

    /**
     * 每次按键/光标变化都会调到这里，所以这里只做内存判断。
     * 读输入框是跨进程调用（getExtractedText），每个键都读会让打字明显卡顿，
     * 所以推迟到停顿后在 [settle] 里读一次。
     */
    fun onFieldChanged() {
        if (!::app.isInitialized || !barVisible.value || host == null) return
        val shown = engine.state.value
        val resultShown = shown is TransformState.Done || shown is TransformState.Failed
        if (!autoConvert.value && !resultShown && !pickedPending) { debouncer.cancel(); return }
        debouncer.onTextChanged("") { settle() }
    }

    private fun settle() {
        val h = host ?: return
        val whole = h.wholeText()
        val shown = engine.state.value
        if (shown is TransformState.Done || shown is TransformState.Failed) {
            val s = snapshot
            if (s != null && !ReplaceGuard.canReplace(s, whole) && undo.value?.canUndo(whole) != true) stale.value = true
        }
        val now = whole?.first ?: h.textBeforeCursor()
        if (pickedPending) { pickedPending = false; afterPick = now; return }
        val info = h.editorInfo()
        if (!AutoConvertGate.allowed(info?.inputType ?: 0, info?.imeOptions ?: 0, info?.packageName, h.isComposing(), prefs)) return
        if (now.isNullOrBlank() || now == snapshot?.text || now == afterPick) return
        convert(manual = false)
    }

    // —— UI 动作 ——
    fun convert(manual: Boolean = true) {
        val h = host ?: return
        notice.value = null
        undo.value = null
        val info = h.editorInfo()
        if (manual && info != null && AutoConvertGate.isSensitive(info.inputType, info.imeOptions)) {
            notice.value = "这个输入框不支持转换"; return
        }
        val s = FieldSnapshot.take(h.wholeText()) { h.textBeforeCursor() } ?: run { if (manual) notice.value = "先打几个字再转换"; return }
        snapshot = s; stale.value = false
        val pid = persona.value
        engine.submit(TransformRequest(pid, if (pid == "chaos") mixIds.value else null, s.text, prefs.candidateCount, manual))
    }

    fun pick(candidate: String) {
        val h = host ?: return
        undo.value?.let { u ->
            // 已自动替换：点别的候选就把替换进去的那段换掉。
            if (!u.canUndo(h.wholeText())) { notice.value = "内容已变化，点 ↻ 重新转换"; undo.value = null; stale.value = true; return }
            if (h.replace(u.writtenRange, candidate)) { undo.value = u.copy(written = candidate); pickedPending = true; debouncer.cancel() }
            return
        }
        val s = snapshot ?: return
        if (!ReplaceGuard.canReplace(s, h.wholeText())) { notice.value = "内容已变化，点 ↻ 重新转换"; stale.value = true; return }
        if (h.replace(s.range, candidate)) { engine.clear(); snapshot = null; pickedPending = true; debouncer.cancel() } else notice.value = "替换失败"
    }

    fun dismiss() { engine.clear(); snapshot = null; stale.value = false; notice.value = null; panel.value = Panel.NONE; undo.value = null }

    fun selectPersona(id: String) {
        persona.value = id; prefs.currentPersona = id
        if (panel.value == Panel.PICK) panel.value = Panel.NONE
        applySkin(id)
        // 已自动替换过：先还原原文，再用新人格转换原文（不转已经换过腔调的字）。
        if (undo.value != null) undoReplace()
        if (engine.state.value !is TransformState.Idle) convert(manual = true)
    }

    fun setMix(ids: List<String>) {
        prefs.mixIds = ids; mixIds.value = prefs.mixIds
        panel.value = Panel.NONE
        selectPersona("chaos")
        val now = mixIds.value
        scope.launch { refreshCombo(now) }
    }

    fun requestAuto(on: Boolean) {
        if (on && !prefs.autoConsentShown) { panel.value = Panel.CONSENT; return }
        prefs.autoConvert = on; autoConvert.value = on
    }

    fun confirmConsent() {
        prefs.autoConsentShown = true; panel.value = Panel.NONE; requestAuto(true)
    }

    fun toggleBar() {
        barVisible.value = !barVisible.value; prefs.barVisible = barVisible.value
        if (!barVisible.value) dismiss()
    }

    private fun applySkin(id: String) {
        if (!prefs.linkSkin) return
        if (AimeThemeLoader.themes.isEmpty()) return
        val theme = AIME_THEME_PREFIX + id
        runCatching {
            if (AimeThemeLoader.themes[id]?.background != null) applyArtPreset()
            SettingsPreferences.setKeyboardTheme(app, theme)
            AimeSkinState.sync(theme, mixIds.value)
        }.onFailure { Log.w(TAG, "skin: ${it.javaClass.simpleName}") }
    }
}
