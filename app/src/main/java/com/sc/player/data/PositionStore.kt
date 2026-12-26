package com.sc.player.data

import android.content.Context

/**
 * بيحفظ آخر موضع مشاهدة لكل فيلم/حلقة (بالرابط) عشان نكمّل منه. بيحتفظ بآخر 150 عنصر بس.
 * ومع الموضع بنحفظ اسم/بوستر/تصنيف العنصر (لو المشغّل بعتهم) عشان صف «أكمل المشاهدة»
 * يقدر يعرض الحلقات كمان، اللي رابطها مش موجود في قائمة القنوات أصلًا.
 */
class PositionStore(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("sc_positions", Context.MODE_PRIVATE)
    private val meta = context.applicationContext.getSharedPreferences("sc_positions_meta", Context.MODE_PRIVATE)

    /** عنصر لسه في نص المشاهدة، ببياناته الحقيقية لو معروفة. */
    data class Entry(
        val url: String,
        val progress: Float,
        val updatedAt: Long,
        val name: String?,
        val logo: String?,
        val group: String?,
    ) {
        /** قناة جاهزة للتشغيل من البيانات المحفوظة، أو null لو الاسم مش معروف (بيانات قديمة). */
        fun toChannel(): Channel? =
            name?.takeIf { it.isNotBlank() }?.let { Channel(it, url, group.orEmpty(), logo, null) }
    }

    /** الموضع اللي نكمّل منه بالمللي ثانية، أو null لو مفيش أو لو خلّص تقريبًا. */
    fun resumeAt(url: String): Long? {
        val parts = sp.getString(url, null)?.split(',') ?: return null
        val pos = parts.getOrNull(0)?.toLongOrNull() ?: return null
        return pos.takeIf { it >= MIN_RESUME_MS }
    }

    fun save(
        url: String,
        positionMs: Long,
        durationMs: Long,
        name: String? = null,
        logo: String? = null,
        group: String? = null,
    ) {
        val e = sp.edit()
        if (positionMs < MIN_RESUME_MS || durationMs - positionMs < END_MARGIN_MS) {
            e.remove(url)
            meta.edit().remove(url).apply()
        } else {
            e.putString(url, "$positionMs,$durationMs,${System.currentTimeMillis()}")
            if (!name.isNullOrBlank()) {
                val clean = { v: String? -> v.orEmpty().replace('\n', ' ') }
                meta.edit().putString(url, "${clean(name)}\n${clean(logo)}\n${clean(group)}").apply()
            }
            val all = sp.all
            if (all.size >= MAX_ITEMS) {
                // نشيل الأقدم (ومعه بياناته)
                val drop = all.entries
                    .sortedBy { (it.value as? String)?.split(',')?.getOrNull(2)?.toLongOrNull() ?: 0L }
                    .take(all.size - MAX_ITEMS + 20)
                    .map { it.key }
                drop.forEach { e.remove(it) }
                if (drop.isNotEmpty()) meta.edit().apply { drop.forEach { remove(it) } }.apply()
            }
        }
        e.apply()
    }

    /** روابط اللي لسه بيتكمّل، الأحدث مشاهدة الأول. */
    fun inProgress(): List<String> = entries().map { it.url }

    /** اللي لسه بيتكمّل ببياناته، الأحدث مشاهدة الأول. */
    fun entries(): List<Entry> =
        sp.all.entries
            .mapNotNull { e ->
                val p = (e.value as? String)?.split(',') ?: return@mapNotNull null
                val pos = p.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
                if (pos < MIN_RESUME_MS) return@mapNotNull null
                val dur = p.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                val m = meta.getString(e.key, null)?.split('\n')
                Entry(
                    url = e.key,
                    progress = (pos.toFloat() / dur).coerceIn(0f, 1f),
                    updatedAt = p.getOrNull(2)?.toLongOrNull() ?: 0L,
                    name = m?.getOrNull(0)?.takeIf { it.isNotBlank() },
                    logo = m?.getOrNull(1)?.takeIf { it.isNotBlank() },
                    group = m?.getOrNull(2)?.takeIf { it.isNotBlank() },
                )
            }
            .sortedByDescending { it.updatedAt }

    /** نسبة التقدّم 0..1 لو معروفة. */
    fun progress(url: String): Float? {
        val p = sp.getString(url, null)?.split(',') ?: return null
        val pos = p.getOrNull(0)?.toLongOrNull() ?: return null
        val dur = p.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0 } ?: return null
        return (pos.toFloat() / dur).coerceIn(0f, 1f)
    }

    fun clear() {
        sp.edit().clear().apply()
        meta.edit().clear().apply()
    }

    private companion object {
        const val MIN_RESUME_MS = 10_000L
        const val END_MARGIN_MS = 30_000L
        const val MAX_ITEMS = 150
    }
}
