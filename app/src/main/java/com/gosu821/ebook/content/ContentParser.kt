package com.gosu821.ebook.content

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class ContentFormatException(message: String) : Exception(message)

object ContentParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun manifest(text: String): Manifest = decode(Manifest.serializer(), text)
    fun roadmap(text: String): Roadmap = decode(Roadmap.serializer(), text)
    fun lesson(text: String): Lesson = decode(Lesson.serializer(), text)
    fun guide(text: String): com.gosu821.ebook.guide.Guide = decode(com.gosu821.ebook.guide.Guide.serializer(), text)
    fun glossary(text: String): List<GlossaryEntry> =
        decode(ListSerializer(GlossaryEntry.serializer()), text)

    private fun <T> decode(serializer: KSerializer<T>, text: String): T =
        try {
            json.decodeFromString(serializer, text)
        } catch (e: SerializationException) {
            throw ContentFormatException(e.message ?: "invalid content")
        } catch (e: IllegalArgumentException) {
            throw ContentFormatException(e.message ?: "invalid content")
        }
}
