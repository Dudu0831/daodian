package com.abc.daodian.shared.theme

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * 主题配置编解码：用于本地持久化、剪贴板分享码和 JSON 导入导出。
 *
 * 分享码格式：`「主题名」 #daodian-theme:v1:<base64url-deflated-json>#`
 * 前后带聊天文字也能自动抠出主题码；同时也支持直接粘贴原始 JSON。
 */
object ThemeCodec {

    private const val VERSION = 1
    private val SHARE_PATTERN = Regex("""#daodian-theme:v(\d+):([A-Za-z0-9_-]+)#""")
    private val mapper = ObjectMapper()

    sealed interface Result {
        data class Ok(val spec: ThemeSpec) : Result
        data class Err(val message: String) : Result
    }

    /** 生成适合发微信 / 群聊的紧凑分享文本 */
    fun encodeShareText(spec: ThemeSpec): String {
        val json = toJson(spec, compact = true)
        val compressed = deflate(json.toByteArray(Charsets.UTF_8))
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        return "「${spec.name}」 #daodian-theme:v$VERSION:$encoded#"
    }

    /** 导出可读 JSON */
    fun toJson(spec: ThemeSpec, compact: Boolean = false): String {
        val root = linkedMapOf<String, Any>(
            "v" to VERSION,
            (if (compact) "n" else "name") to spec.name
        )
        root.putAll(knobsToMap(spec, compact))
        if (!compact && spec.id.isNotBlank()) {
            root["id"] = spec.id
        }
        return if (compact) mapper.writeValueAsString(root)
        else mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root)
    }

    /** 自动识别分享码（哪怕混在聊天消息里）或原始 JSON */
    fun decode(raw: String): Result {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.Err("请先粘贴主题分享码或 JSON")

        val jsonText = SHARE_PATTERN.find(trimmed)?.let { m ->
            val v = m.groupValues[1].toIntOrNull() ?: return Result.Err("分享码版本号无效")
            if (v > VERSION) return Result.Err("这份主题码来自更新的版本（v$v），请先升级到点")
            val payload = m.groupValues[2]
            val bytes = runCatching { Base64.getUrlDecoder().decode(payload) }.getOrNull()
                ?: return Result.Err("主题分享码已损坏（编码不完整）")
            val inflated = runCatching { inflate(bytes) }.getOrNull()
                ?: return Result.Err("主题分享码已损坏（解压失败）")
            inflated.toString(Charsets.UTF_8)
        } ?: trimmed

        val node = runCatching { mapper.readTree(jsonText) }.getOrNull()
            ?: return Result.Err("没认出主题内容，请检查分享码是否复制完整")
        if (!node.isObject) return Result.Err("主题格式不对，需要是一个对象")


        return parseObject(node, preserveId = false)
    }

    /** 内部持久化用：序列化自定义主题列表 */
    internal fun encodeList(themes: List<ThemeSpec>): String {
        val list = themes.map { spec ->
            linkedMapOf<String, Any>("id" to spec.id, "name" to spec.name) + knobsToMap(spec, compact = false)
        }
        return mapper.writeValueAsString(list)
    }

    /** 内部持久化用：反序列化自定义主题列表 */
    internal fun decodeList(raw: String?): List<ThemeSpec> {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = runCatching { mapper.readTree(raw) }.getOrNull()?.takeIf { it.isArray } ?: return emptyList()
        return arr.mapNotNull { item ->
            (parseObject(item, preserveId = true) as? Result.Ok)?.spec
        }
    }

    private fun parseObject(node: JsonNode, preserveId: Boolean): Result {
        val name = (node.get("name") ?: node.get("n"))?.asText()?.trim().orEmpty()
            .ifBlank { "自选" }
            .take(24)
        fun field(longKey: String, shortKey: String): JsonNode? =
            (node.get(longKey) ?: node.get(shortKey))?.takeUnless { it.isNull }
        fun hex(longKey: String, shortKey: String): Int? = PaletteDerivation.parseHex(field(longKey, shortKey)?.asText())

        // 12-04 以前存的是主色 / 浓淡 / 按钮 / 深浅（还没发版，只认个大概）：主色当印色，没写纸就按深浅给米纸或墨纸
        val accent = hex("accent", "a") ?: hex("color", "c") ?: return Result.Err("配色格式无效（缺印色 accent）")
        val legacyDark = field("dark", "k")?.asBoolean() ?: false
        val paper = hex("paper", "p") ?: if (legacyDark) 0xFF141821.toInt() else 0xFFF2EFE6.toInt()
        val bottom = hex("paperBottom", "q")
        val bubble = Bubble.of(field("bubble", "u")?.asText()) ?: Bubble.of(field("button", "b")?.asText()) ?: Bubble.Ink
        val overrides = linkedMapOf<PaletteSlot, Int>()
        val ovNode = field("overrides", "o")
        if (ovNode != null && ovNode.isObject) {
            val fields = ovNode.fields()
            while (fields.hasNext()) {
                val (k, v) = fields.next()
                val slot = PaletteSlot.of(k) ?: continue
                val parsed = PaletteDerivation.parseHex(v.asText()) ?: continue
                overrides[slot] = if (slot.hasAlpha) parsed else PaletteDerivation.opaque(parsed)
            }
        }
        val id = if (preserveId) {
            node.get("id")?.asText()?.trim().takeUnless { it.isNullOrBlank() } ?: newId()
        } else {
            newId()
        }
        val knobs = ThemeKnobs(paper, accent, bubble, bottom).clean()
        return Result.Ok(ThemeSpec(id = id, name = name, knobs = knobs, overrides = overrides))
    }

    private fun knobsToMap(spec: ThemeSpec, compact: Boolean): Map<String, Any> {
        val k = spec.knobs
        val m = linkedMapOf<String, Any>(
            (if (compact) "p" else "paper") to PaletteDerivation.formatHex(k.paper),
            (if (compact) "a" else "accent") to PaletteDerivation.formatHex(k.accent),
            (if (compact) "u" else "bubble") to k.bubble.key
        )
        k.paperBottom?.let { m[if (compact) "q" else "paperBottom"] = PaletteDerivation.formatHex(it) }
        if (spec.overrides.isNotEmpty()) {
            m[if (compact) "o" else "overrides"] = spec.overrides.entries.associate { (slot, argb) ->
                slot.key to PaletteDerivation.formatHex(argb, includeAlpha = slot.hasAlpha)
            }
        }
        return m
    }

    fun newId(): String = "custom_${UUID.randomUUID().toString().take(8)}"

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream(input.size)
        val buf = ByteArray(512)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n > 0) out.write(buf, 0, n) else break
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun inflate(input: ByteArray): ByteArray {
        val inflater = Inflater(true)
        inflater.setInput(input)
        val out = ByteArrayOutputStream(input.size * 2)
        val buf = ByteArray(512)
        var total = 0
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n > 0) {
                total += n
                require(total <= 65_536) { "payload too large" }
                out.write(buf, 0, n)
            } else if (inflater.needsInput() || inflater.needsDictionary()) {
                break
            }
        }
        inflater.end()
        return out.toByteArray()
    }
}
