package com.adventdigital.hisword.data.sword.io

expect object FileSystem {
    fun exists(path: String): Boolean
    fun listDir(path: String): List<String>
    fun readText(path: String): String
    fun mkdirs(path: String): Boolean
    fun writeText(path: String, content: String)
    fun writeBytes(path: String, bytes: ByteArray)
    fun delete(path: String): Boolean
}
