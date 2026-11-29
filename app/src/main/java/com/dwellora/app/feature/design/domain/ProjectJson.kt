package com.dwellora.app.feature.design.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

object ProjectJson {
    val json=Json { encodeDefaults=true; ignoreUnknownKeys=false }
    inline fun <reified T> encode(value:T)=json.encodeToString(value)
    inline fun <reified T> decode(value:String):T {
        require(value.length<=4_194_304) { "This document is too large." }
        return json.decodeFromString(value)
    }
}
