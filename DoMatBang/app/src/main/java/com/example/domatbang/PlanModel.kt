package com.example.domatbang

import org.json.JSONArray
import org.json.JSONObject

enum class OpeningType { DOOR, WINDOW }

data class Opening(
    val id: String = java.util.UUID.randomUUID().toString(),
    val type: OpeningType = OpeningType.DOOR,
    val offsetMm: Float = 0f,
    val widthMm: Float = 900f
)

data class Wall(
    val id: String = java.util.UUID.randomUUID().toString(),
    val label: String,
    val lengthMm: Float = 4000f,
    val thicknessMm: Float = 100f,
    val endOffsetMm: Float = 0f,
    val openings: List<Opening> = emptyList()
)

data class StrokePath(val points: List<Pair<Float, Float>>, val color: Long = 0xFF1565C0)
data class Plan(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "Mặt bằng mới",
    val walls: List<Wall> = listOf(
        Wall(label = "A", lengthMm = 4200f),
        Wall(label = "B", lengthMm = 3600f),
        Wall(label = "C", lengthMm = 4200f),
        Wall(label = "D", lengthMm = 3600f)
    ),
    val sketch: List<StrokePath> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name)
        put("walls", JSONArray().apply {
            walls.forEach { w -> put(JSONObject().apply {
                put("id", w.id); put("label", w.label); put("lengthMm", w.lengthMm.toDouble())
                put("thicknessMm", w.thicknessMm.toDouble()); put("endOffsetMm", w.endOffsetMm.toDouble())
                put("openings", JSONArray().apply {
                    w.openings.forEach { o -> put(JSONObject().apply {
                        put("id", o.id); put("type", o.type.name)
                        put("offsetMm", o.offsetMm.toDouble()); put("widthMm", o.widthMm.toDouble())
                    }) }
                })
            }) }
        })
        put("sketch", JSONArray().apply {
            sketch.forEach { s -> put(JSONObject().apply {
                put("color", s.color.toString())
                put("points", JSONArray().apply { s.points.forEach { p -> put(JSONArray().put(p.first.toDouble()).put(p.second.toDouble())) } })
            }) }
        })
    }

    companion object {
        fun fromJson(j: JSONObject): Plan {
            val walls = mutableListOf<Wall>()
            val wa = j.optJSONArray("walls") ?: JSONArray()
            for (i in 0 until wa.length()) {
                val w = wa.getJSONObject(i)
                val openings = mutableListOf<Opening>()
                val oa = w.optJSONArray("openings") ?: JSONArray()
                for (k in 0 until oa.length()) {
                    val o = oa.getJSONObject(k)
                    openings.add(Opening(o.optString("id"), runCatching { OpeningType.valueOf(o.optString("type")) }.getOrDefault(OpeningType.DOOR), o.optDouble("offsetMm").toFloat(), o.optDouble("widthMm", 900.0).toFloat()))
                }
                walls.add(Wall(w.optString("id"), w.optString("label", "A"), w.optDouble("lengthMm", 4000.0).toFloat(), w.optDouble("thicknessMm", 100.0).toFloat(), w.optDouble("endOffsetMm").toFloat(), openings))
            }
            val strokes = mutableListOf<StrokePath>()
            val sa = j.optJSONArray("sketch") ?: JSONArray()
            for (i in 0 until sa.length()) {
                val s = sa.getJSONObject(i)
                val pts = mutableListOf<Pair<Float, Float>>()
                val pa = s.optJSONArray("points") ?: JSONArray()
                for (k in 0 until pa.length()) {
                    val p = pa.getJSONArray(k)
                    if (p.length() >= 2) pts.add(p.getDouble(0).toFloat() to p.getDouble(1).toFloat())
                }
                strokes.add(StrokePath(pts, s.optString("color", "427.0").toLongOrNull() ?: 0xFF1565C0))
            }
            return Plan(j.optString("id", java.util.UUID.randomUUID().toString()), j.optString("name", "Mặt bằng"), walls, strokes)
        }
    }
}
