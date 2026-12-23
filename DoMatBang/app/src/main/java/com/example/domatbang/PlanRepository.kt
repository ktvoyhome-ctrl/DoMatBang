package com.example.domatbang

import android.content.Context
import org.json.JSONArray

class PlanRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("plans_v1", Context.MODE_PRIVATE)

    fun loadAll(): List<Plan> {
        val raw = prefs.getString("plans", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { Plan.fromJson(array.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun save(plan: Plan) {
        val current = loadAll().toMutableList()
        val index = current.indexOfFirst { it.id == plan.id }
        if (index >= 0) current[index] = plan else current.add(plan)
        prefs.edit().putString("plans", JSONArray().apply { current.forEach { put(it.toJson()) } }.toString()).apply()
    }

    fun delete(id: String) {
        val remaining = loadAll().filterNot { it.id == id }
        prefs.edit().putString("plans", JSONArray().apply { remaining.forEach { put(it.toJson()) } }.toString()).apply()
    }
}
