package com.kelasnotif.app.api

import org.json.JSONObject

data class Category(
    val id: Int,
    val nama: String
) {
    override fun toString(): String = nama

    companion object {
        fun fromJson(o: JSONObject): Category = Category(
            id = o.optInt("id"),
            nama = o.optString("nama")
        )
    }
}
