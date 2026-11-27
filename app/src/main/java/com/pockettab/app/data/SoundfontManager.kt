// 音源管理：三个可选来源（内置默认 / 内置高质量 GeneralUser GS / 本地导入），切换立即生效
// GeneralUser GS v1.471 (S. Christian Collins) 已内置到 assets/soundfonts/，来源 GitHub 镜像
package com.pockettab.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * 音源来源选项（UI 上直接展示）
 * @param assetPath 内置音源在 APK assets 里的路径；LOCAL_FILE 为 null（读私有目录文件）
 */
enum class SoundfontSource(val label: String, val assetPath: String?) {
    DEFAULT("内置默认", "sonivox.sf2"),
    GENERAL_USER("GeneralUser GS", "soundfonts/GeneralUserGS.sf2"),
    MS_BASIC("MS Basic", "soundfonts/MSBasic.sf3"),
    FLUIDR3("FluidR3", "soundfonts/FluidR3.sf2"),
    LOCAL_FILE("自定义文件", null),
}

class SoundfontManager(
    private val context: Context,
    private val scope: CoroutineScope,
) {

    private val prefs = context.getSharedPreferences("pockettab", Context.MODE_PRIVATE)

    // 本地导入的音源统一存这个文件（内容可以是 sf2 或 sf3，加载器自动识别）
    private val customFile = File(context.filesDir, "custom_soundfont.sf2")

    /** 启动时恢复上次选择的音源 */
    fun loadSelected(): SoundfontSource {
        val saved = prefs.getString("soundfont_source", null)
        val source = saved?.let { runCatching { SoundfontSource.valueOf(it) }.getOrNull() }
            ?: SoundfontSource.DEFAULT
        // 自定义文件被清理（如重装）后回落到内置默认
        if (source == SoundfontSource.LOCAL_FILE && !customFile.exists()) {
            return SoundfontSource.DEFAULT
        }
        return source
    }

    fun saveSelected(source: SoundfontSource) {
        prefs.edit().putString("soundfont_source", source.name).apply()
    }

    /** 读取当前选中音源的字节，交给合成器 loadSoundFont */
    fun readBytes(source: SoundfontSource): ByteArray = when (source) {
        SoundfontSource.LOCAL_FILE -> customFile.readBytes()
        // 内置音源统一从 APK assets 读取（alphaTab AAR 的默认音源也合并进了 APK assets）
        else -> context.assets.open(source.assetPath!!).use { it.readBytes() }
    }

    fun hasLocalFile(): Boolean = customFile.exists() && customFile.length() > 0

    /**
     * 从文件管理器导入音源并自动切换为自定义文件来源：
     * 自动识别 zip（解出第一个 sf2/sf3）或裸 sf2/sf3 文件（RIFF 头校验）
     */
    fun importFromUri(uri: Uri, onResult: (SoundfontSource?, String?) -> Unit) {
        scope.launch(Dispatchers.IO) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("无法读取所选文件")

                val part = File(context.filesDir, "custom_soundfont.sf2.part")
                val isZip = raw.size >= 4 &&
                    raw[0] == 'P'.code.toByte() && raw[1] == 'K'.code.toByte()

                if (isZip) {
                    // zip 包：解出第一个 sf2/sf3 条目
                    var found = false
                    ZipInputStream(raw.inputStream()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val name = entry.name.lowercase()
                            if (name.endsWith(".sf2") || name.endsWith(".sf3")) {
                                FileOutputStream(part).use { zis.copyTo(it) }
                                found = true
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                    if (!found || part.length() == 0L) {
                        throw IllegalStateException("压缩包内未找到 sf2/sf3 音源文件")
                    }
                } else {
                    // 裸音源文件：sf2/sf3 的标准 RIFF 头校验
                    if (!(raw.size > 12 && String(raw, 0, 4) == "RIFF")) {
                        throw IllegalStateException("所选文件不是 sf2/sf3 音源（缺少 RIFF 头），如是 zip 压缩包请确认包内有 sf2/sf3")
                    }
                    FileOutputStream(part).use { it.write(raw) }
                }

                customFile.delete()
                if (!part.renameTo(customFile)) {
                    throw IllegalStateException("音源文件保存失败")
                }
                onResult(SoundfontSource.LOCAL_FILE, null)
            } catch (e: Exception) {
                onResult(null, e.message ?: "导入失败")
            }
        }
    }
}
