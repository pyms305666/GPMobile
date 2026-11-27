// 应用核心 ViewModel：持有曲谱状态、播放状态镜像、音轨/选段/音源控制
// 播放状态只从 alphaTab 的 api 回调读取，不自建第二套状态机
@file:OptIn(kotlin.contracts.ExperimentalContracts::class, kotlin.ExperimentalUnsignedTypes::class)

package com.pockettab.app

import alphaTab.AlphaTabView
import alphaTab.LayoutMode
import alphaTab.Settings
import alphaTab.collections.List as AlphaList
import alphaTab.core.ecmaScript.Uint8Array
import alphaTab.importer.ScoreLoader
import alphaTab.model.Score
import alphaTab.model.Track
import alphaTab.synth.PlaybackRange
import alphaTab.synth.PlayerState
import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pockettab.app.data.RecentFilesStore
import com.pockettab.app.data.RecentItem
import com.pockettab.app.data.SoundfontManager
import com.pockettab.app.data.SoundfontSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 单条音轨的 UI 状态 */
data class TrackItem(
    val track: Track,
    val name: String,
    val index: Int,
    val muted: Boolean,
    val solo: Boolean,
    val volumePct: Int, // 0..100，实际下发时换算为 alphaTab 的 0..16
    val visible: Boolean,
    val gainLabel: String?, // 自动增强标注（如"已自动增强 75%"），null = 无增强
)

/** 段落信息（Intro / Verse / Chorus 等段落标记所在小节） */
data class SectionInfo(val barIndex: Int, val label: String)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    // ---------- 界面状态（Compose 可观察） ----------
    var hasScore by mutableStateOf(false); private set
    var scoreTitle by mutableStateOf<String?>(null); private set
    var trackItems by mutableStateOf<List<TrackItem>>(emptyList()); private set
    var isPlaying by mutableStateOf(false); private set
    var playerReady by mutableStateOf(false); private set
    var positionMs by mutableStateOf(0.0); private set
    var durationMs by mutableStateOf(0.0); private set
    var speedPct by mutableStateOf(100); private set
    var masterVolumePct by mutableStateOf(100); private set
    var metronomeOn by mutableStateOf(false); private set
    var countInOn by mutableStateOf(false); private set
    var loopEnabled by mutableStateOf(false); private set
    var barCount by mutableStateOf(0); private set
    var sections by mutableStateOf<List<SectionInfo>>(emptyList()); private set

    // 选段面板：第一次点选 = 起点，第二次点选 = 循环终点
    var selStartBar by mutableStateOf<Int?>(null); private set
    var selEndBar by mutableStateOf<Int?>(null); private set

    var errorMessage by mutableStateOf<String?>(null); private set
    var recents by mutableStateOf<List<RecentItem>>(emptyList()); private set

    // 当前使用的音源（用户在主页音源卡片里切换）
    var soundfontSource by mutableStateOf(SoundfontSource.DEFAULT); private set
    var hasLocalSoundfont by mutableStateOf(false); private set

    // 面板开关（UI 直接赋值关闭即可）
    var showTrackPanel by mutableStateOf(false)
    var showSectionPanel by mutableStateOf(false)
    var showPlayerSettings by mutableStateOf(false)

    // ---------- 内部 ----------
    private var alphaTabView: AlphaTabView? = null
    private var currentScore: Score? = null
    private var masterBarStarts: List<Double> = emptyList() // 每个小节的起始 tick，用于选段跳转
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastPositionUiUpdate = 0L

    private val recentsStore = RecentFilesStore(application)
    private val soundfontManager = SoundfontManager(application, viewModelScope)

    init {
        recents = recentsStore.load()
        soundfontSource = soundfontManager.loadSelected()
        hasLocalSoundfont = soundfontManager.hasLocalFile()
    }

    /** alphaTab 的事件可能来自工作线程，统一投递到主线程 */
    private fun post(block: () -> Unit) {
        mainHandler.post(block)
    }

    private fun showError(msg: String) {
        post { errorMessage = msg }
    }

    fun clearError() {
        errorMessage = null
    }

    // ---------------- AlphaTabView 生命周期 ----------------

    /** Compose AndroidView 创建后回调：绑定事件并应用当前状态 */
    fun attachAlphaTabView(view: AlphaTabView) {
        alphaTabView = view
        view.settings = buildSettings()

        view.api.playerReady.on { post { playerReady = true } }
        view.api.playerStateChanged.on { e ->
            post { isPlaying = e.state == PlayerState.Playing }
        }
        view.api.playerPositionChanged.on { e ->
            post {
                durationMs = e.endTime
                // 位置回调约 10ms 一次，进度条 UI 每 200ms 刷新一次即可
                val now = System.currentTimeMillis()
                if (now - lastPositionUiUpdate >= 200) {
                    lastPositionUiUpdate = now
                    positionMs = e.currentTime
                }
            }
        }
        // 换音源后需要重新加载 MIDI 数据（MIDI 重生成会重置音量，随后重新下发自动增益）
        view.api.soundFontLoaded.on {
            post {
                alphaTabView?.api?.loadMidiForScore()
                applyAutoGainToTracks()
            }
        }

        applyScoreToView()
        applySoundfontToView()
    }

    /** 用户切换音源：保存选择并立即应用到合成器（命名避开属性 setter 的 JVM 签名） */
    fun chooseSoundfontSource(source: SoundfontSource) {
        if (source == SoundfontSource.LOCAL_FILE && !soundfontManager.hasLocalFile()) return
        soundfontSource = source
        soundfontManager.saveSelected(source)
        applySoundfontToView()
    }

    /** Compose AndroidView 离开组合时回调 */
    fun detachAlphaTabView(view: AlphaTabView) {
        if (alphaTabView === view) {
            alphaTabView = null
            playerReady = false
            isPlaying = false
        }
    }

    /** alphaTab 渲染/播放设置：横向滚动、skia 引擎、启用播放器 */
    private fun buildSettings(): Settings = Settings().apply {
        player.enablePlayer = true
        player.enableCursor = true
        player.enableUserInteraction = true
        player.enableSeekToClick = true
        player.enablePlaybackRangeSelection = true
        player.resetPlaybackRangeOnClick = true
        display.layoutMode = LayoutMode.Horizontal
        display.scale = 0.8
        core.engine = "skia"
        // 中文制谱器生成的 GP5 文本按 UTF-8 存储，默认的 windows-1252 会乱码
        importer.gp3To5encoding = "utf-8"
    }

    /** 把当前可见音轨交给 AlphaTabView 渲染（setter 内部自动触发重渲染 + MIDI 加载） */
    private fun applyScoreToView() {
        val view = alphaTabView ?: return
        val score = currentScore ?: return
        val visible = trackItems.filter { it.visible }.map { it.track }
        if (visible.isEmpty()) return // 至少保留一条可见音轨，避免渲染空谱
        view.tracks = visible
        // MIDI 重生成使用曲谱原始音量，随后重下发自动增益覆盖
        applyAutoGainToTracks()
    }

    // ---------------- 文件打开 ----------------

    /** 从 SAF Uri 读取并解析 GP 文件（gp3/gp4/gp5/gpx/gp 均由 alphaTab 自动识别） */
    fun openFile(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("无法读取文件")
                val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "曲谱"
                val score = ScoreLoader.loadScoreFromBytes(
                    Uint8Array(bytes.asUByteArray()),
                    buildSettings(),
                )
                withContext(Dispatchers.Main) { onScoreLoaded(score, name, uri.toString()) }
            } catch (e: Exception) {
                showError("打开失败：${e.message ?: "文件损坏或格式不支持"}")
            }
        }
    }

    /** 打开 APK 内置的示例曲谱 */
    fun openDemoScore() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                val bytes = context.assets.open("demo-canon.gp5").use { it.readBytes() }
                val score = ScoreLoader.loadScoreFromBytes(
                    Uint8Array(bytes.asUByteArray()),
                    buildSettings(),
                )
                withContext(Dispatchers.Main) { onScoreLoaded(score, "示例 · Canon Rock", null) }
            } catch (e: Exception) {
                showError("示例加载失败：${e.message}")
            }
        }
    }

    private fun onScoreLoaded(score: Score, name: String, uriString: String?) {
        currentScore = score
        scoreTitle = if (score.title.isNotBlank()) "${score.title} - ${score.artist}" else name

        // 音轨列表（带自动增益）
        val items = ArrayList<TrackItem>()
        var i = 0
        for (t in score.tracks) {
            val (volumePct, gainLabel) = computeAutoGain(t)
            items.add(
                TrackItem(
                    track = t,
                    name = t.name.ifBlank { "音轨 ${i + 1}" },
                    index = i,
                    muted = false,
                    solo = false,
                    volumePct = volumePct,
                    visible = true,
                    gainLabel = gainLabel,
                )
            )
            i++
        }
        trackItems = items

        // 段落标记与小节总数、每小节起始 tick
        val sectionList = ArrayList<SectionInfo>()
        val starts = ArrayList<Double>()
        var bar = 0
        for (mb in score.masterBars) {
            val sec = mb.section
            if (sec != null) {
                val label = sec.text.ifBlank { sec.marker }
                if (label.isNotBlank()) sectionList.add(SectionInfo(bar, label))
            }
            starts.add(mb.start)
            bar++
        }
        sections = sectionList
        barCount = bar
        masterBarStarts = starts

        selStartBar = null
        selEndBar = null
        hasScore = true
        applyScoreToView()

        if (uriString != null) {
            recents = recentsStore.addRecent(RecentItem(name, uriString, System.currentTimeMillis()))
        }
    }

    /** 返回主页（关闭当前曲谱） */
    fun closeScore() {
        alphaTabView?.api?.stop()
        hasScore = false
        currentScore = null
        scoreTitle = null
        trackItems = emptyList()
        sections = emptyList()
        masterBarStarts = emptyList()
        barCount = 0
        playerReady = false
        isPlaying = false
        positionMs = 0.0
        durationMs = 0.0
    }

    /**
     * 音轨自动增益（2026-11-15 用户反馈混音里吉他和鼓偏轻）：
     * 鼓 +60%、吉他（GM 音色编号 24~31）+75%，其余音轨不变。
     * 曲谱原始音量 × 系数后超过 alphaTab 单轨上限 16 的部分会被截断——
     * 若曲谱本身已把音量拉满，实际增强幅度会小于设定值。
     */
    private fun computeAutoGain(track: Track): Pair<Int, String?> {
        val origVol = track.playbackInfo.volume // 曲谱设定的音量，0..16
        val gain = when {
            track.isPercussion -> 1.60
            track.playbackInfo.program in 24.0..31.0 -> 1.75
            else -> 1.0
        }
        val effective = (origVol * gain).coerceIn(0.0, 16.0)
        val volumePct = (effective / 16.0 * 100).toInt()
        val gainLabel = if (gain > 1.0) {
            "已自动增强 ${((gain - 1.0) * 100).toInt()}%"
        } else {
            null
        }
        return volumePct to gainLabel
    }

    /** 把每条音轨的（含自动增益的）音量下发到合成器 */
    private fun applyAutoGainToTracks() {
        val view = alphaTabView ?: return
        for (item in trackItems) {
            view.api.changeTrackVolume(alphaListOf(item.track), item.volumePct / 100.0 * 16.0)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            getApplication<Application>().contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) {
            null
        }
    }

    // ---------------- 播放控制 ----------------

    fun playPause() {
        alphaTabView?.api?.playPause()
    }

    fun stop() {
        alphaTabView?.api?.stop()
    }

    /** 进度条拖动结束：跳转到指定毫秒位置 */
    fun seekTo(ms: Float) {
        positionMs = ms.toDouble()
        alphaTabView?.api?.timePosition = ms.toDouble()
    }

    // 注意：不能命名为 setSpeedPct/setMasterVolumePct，会与上面属性的 JVM setter 签名冲突
    fun applySpeedPct(pct: Int) {
        val v = pct.coerceIn(25, 200)
        speedPct = v
        alphaTabView?.api?.playbackSpeed = v / 100.0
    }

    fun applyMasterVolumePct(pct: Int) {
        masterVolumePct = pct
        alphaTabView?.api?.masterVolume = pct / 100.0
    }

    fun setMetronome(on: Boolean) {
        metronomeOn = on
        alphaTabView?.api?.metronomeVolume = if (on) 1.0 else 0.0
    }

    fun setCountIn(on: Boolean) {
        countInOn = on
        alphaTabView?.api?.countInVolume = if (on) 1.0 else 0.0
    }

    fun toggleLoop() {
        loopEnabled = !loopEnabled
        alphaTabView?.api?.isLooping = loopEnabled
    }

    // ---------------- 选段播放 ----------------

    /** 选段面板里点小节：第一次点 = 起点，第二次点 = 循环终点，再点则重新开始选 */
    fun selectBar(bar: Int) {
        if (selStartBar == null) {
            selStartBar = bar
        } else if (selEndBar == null) {
            selEndBar = bar
        } else {
            selStartBar = bar
            selEndBar = null
        }
    }

    fun resetSelection() {
        selStartBar = null
        selEndBar = null
    }

    /** 从选中的小节开始播放（清除循环区间） */
    fun playFromStartBar() {
        val view = alphaTabView ?: return
        val start = selStartBar ?: return
        view.api.playbackRange = null
        view.api.isLooping = false
        loopEnabled = false
        view.api.tickPosition = barStartTick(start)
        view.api.play()
        showSectionPanel = false
    }

    /** 把选中的小节区间设为循环区间并立即从起点开始循环播放 */
    fun applyLoopSelection() {
        val view = alphaTabView ?: return
        val a = selStartBar ?: return
        val b = selEndBar ?: return
        val lo = minOf(a, b)
        val hi = maxOf(a, b)
        val range = PlaybackRange()
        range.startTick = barStartTick(lo)
        range.endTick = barEndTick(hi)
        view.api.playbackRange = range
        view.api.isLooping = true
        loopEnabled = true
        view.api.tickPosition = range.startTick
        view.api.play()
        showSectionPanel = false
    }

    /** 清除循环区间 */
    fun clearLoop() {
        val view = alphaTabView ?: return
        view.api.playbackRange = null
        view.api.isLooping = false
        loopEnabled = false
        selEndBar = null
    }

    private fun barStartTick(bar: Int): Double = masterBarStarts.getOrElse(bar) { 0.0 }

    /** 小节结束 tick = 下一小节起点；最后一小节按 4/4 一小节（4 拍 × 960 tick）估算 */
    private fun barEndTick(bar: Int): Double {
        val next = masterBarStarts.getOrNull(bar + 1)
        return next ?: (barStartTick(bar) + 4.0 * 960.0)
    }

    // ---------------- 音轨控制 ----------------

    /** alphaTab 的音轨 API 参数是它自己的 collections.List，这里做个转换 */
    private fun alphaListOf(track: Track): AlphaList<Track> = AlphaList<Track>().apply { push(track) }

    fun toggleTrackMute(index: Int) {
        trackItems = trackItems.map { if (it.index == index) it.copy(muted = !it.muted) else it }
        trackItems.firstOrNull { it.index == index }?.let {
            alphaTabView?.api?.changeTrackMute(alphaListOf(it.track), it.muted)
        }
    }

    fun toggleTrackSolo(index: Int) {
        trackItems = trackItems.map { if (it.index == index) it.copy(solo = !it.solo) else it }
        trackItems.firstOrNull { it.index == index }?.let {
            alphaTabView?.api?.changeTrackSolo(alphaListOf(it.track), it.solo)
        }
    }

    fun setTrackVolume(index: Int, pct: Int) {
        trackItems = trackItems.map { if (it.index == index) it.copy(volumePct = pct) else it }
        trackItems.firstOrNull { it.index == index }?.let {
            // alphaTab 音轨音量范围 0..16
            alphaTabView?.api?.changeTrackVolume(alphaListOf(it.track), pct / 100.0 * 16.0)
        }
    }

    /** 显示/隐藏音轨：重设可见音轨列表触发重新渲染 */
    fun toggleTrackVisible(index: Int) {
        trackItems = trackItems.map { if (it.index == index) it.copy(visible = !it.visible) else it }
        applyScoreToView()
    }

    // ---------------- 音源 ----------------

    /** 导入本地音源文件（zip/sf2/sf3），成功后自动切换为自定义音源 */
    fun importLocalSoundfont(uri: Uri) {
        soundfontManager.importFromUri(uri) { newSource, error ->
            post {
                if (newSource != null) {
                    hasLocalSoundfont = true
                    soundfontSource = newSource
                    applySoundfontToView()
                } else {
                    errorMessage = "导入失败：$error"
                }
            }
        }
    }

    /** 把当前选中音源的字节喂给合成器（替换已加载音源）；30MB 级文件读取放 IO 线程 */
    private fun applySoundfontToView() {
        val view = alphaTabView ?: return
        val source = soundfontSource
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val data = soundfontManager.readBytes(source)
                post { view.api.loadSoundFont(Uint8Array(data.asUByteArray()), false) }
            } catch (e: Exception) {
                post { errorMessage = "音源加载失败：${e.message}" }
            }
        }
    }

    // ---------------- 最近打开 ----------------

    fun removeRecent(item: RecentItem) {
        recents = recentsStore.removeRecent(item)
    }
}
