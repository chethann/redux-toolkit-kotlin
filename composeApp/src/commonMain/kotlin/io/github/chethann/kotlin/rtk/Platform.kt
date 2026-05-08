package io.github.chethann.kotlin.rtk

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform