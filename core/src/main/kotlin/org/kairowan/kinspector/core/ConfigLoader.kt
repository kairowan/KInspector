package org.kairowan.kinspector.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.yaml.snakeyaml.Yaml
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.exists
import kotlin.io.path.readText

/** kariowan: Loads JSON or YAML config, validates it, and normalizes enums before deserialization. */
object KInspectorConfigLoader {
    private val json =
        Json {
            ignoreUnknownKeys = false
        }

    fun load(path: Path?): KInspectorConfig {
        if (path == null || !path.exists()) return KInspectorConfig()

        val rawConfig = parseConfig(path)
        validateConfig(rawConfig)
        return decodeConfig(rawConfig)
    }

    private fun parseConfig(path: Path): JsonElement {
        return parseRawConfig(path.extension.lowercase(), path.readText())
    }

    private fun validateConfig(rawConfig: JsonElement) {
        val errors = KInspectorConfigSchemaValidator.validate(rawConfig)
        if (errors.isNotEmpty()) {
            throw ConfigValidationException(errors)
        }
    }

    private fun decodeConfig(rawConfig: JsonElement): KInspectorConfig {
        return json.decodeFromJsonElement(KInspectorConfig.serializer(), normalizeConfig(rawConfig))
    }

    private fun parseRawConfig(
        extension: String,
        rawText: String,
    ): JsonElement {
        return when (extension) {
            "yaml", "yml" -> yamlToJsonElement(Yaml().load(rawText))
            "json", "" -> json.parseToJsonElement(rawText)
            else -> throw IllegalArgumentException("Unsupported config format: .$extension")
        }
    }

    private fun normalizeConfig(element: JsonElement): JsonElement {
        return when (element) {
            is JsonObject -> normalizeConfigObject(element)
            is JsonArray -> normalizeConfigArray(element)
            is JsonPrimitive -> element
            JsonNull -> JsonNull
        }
    }

    private fun normalizeConfigObject(element: JsonObject): JsonObject {
        return buildJsonObject {
            element.forEach { (key, value) ->
                put(key, normalizeConfigEntry(key, value))
            }
        }
    }

    private fun normalizeConfigEntry(
        key: String,
        value: JsonElement,
    ): JsonElement {
        return when (key) {
            "rules" -> normalizeRules(value)
            "gates" -> normalizeGates(value)
            "reporting" -> normalizeReporting(value)
            else -> normalizeConfig(value)
        }
    }

    private fun normalizeConfigArray(element: JsonArray): JsonArray {
        return buildJsonArray {
            element.forEach { add(normalizeConfig(it)) }
        }
    }

    private fun normalizeRules(element: JsonElement): JsonElement {
        if (element !is JsonObject) return element

        return transformObject(element) { key, value ->
            key to normalizeRuleConfig(value)
        }
    }

    private fun normalizeRuleConfig(element: JsonElement): JsonElement {
        if (element !is JsonObject) return element

        return transformObject(element) { key, value ->
            key to when (key) {
                "severity" -> uppercasePrimitive(value)
                "params" -> normalizeParams(value)
                else -> normalizeConfig(value)
            }
        }
    }

    private fun normalizeGates(element: JsonElement): JsonElement {
        if (element !is JsonObject) return element

        return transformObject(element) { key, value ->
            key to when (key) {
                "failOnOwnerDriftStatuses" -> normalizeEnumArray(value)
                else -> normalizeConfig(value)
            }
        }
    }

    private fun normalizeReporting(element: JsonElement): JsonElement {
        if (element !is JsonObject) return element

        return transformObject(element) { key, value ->
            key to when (key) {
                "locale" -> normalizeReportLocale(value)
                "prComment" -> normalizePrComment(value)
                else -> normalizeConfig(value)
            }
        }
    }

    private fun normalizeReportLocale(element: JsonElement): JsonPrimitive {
        return JsonPrimitive(ReportLocale.normalizedConfigValue(element.jsonPrimitive.content))
    }

    private fun normalizePrComment(element: JsonElement): JsonElement {
        if (element !is JsonObject) return element

        return transformObject(element) { key, value ->
            key to when (key) {
                "mode", "overflowStrategy", "issueSortStrategy" -> uppercasePrimitive(value)
                else -> normalizeConfig(value)
            }
        }
    }

    private fun normalizeParams(element: JsonElement): JsonElement {
        if (element !is JsonObject) return element

        return transformObject(element) { key, value ->
            key to JsonPrimitive(value.jsonPrimitive.content)
        }
    }

    private fun normalizeEnumArray(element: JsonElement): JsonElement {
        if (element !is JsonArray) return element

        return buildJsonArray {
            element.forEach { item ->
                add(JsonPrimitive(item.jsonPrimitive.content.uppercase()))
            }
        }
    }

    private fun uppercasePrimitive(element: JsonElement): JsonPrimitive {
        return JsonPrimitive(element.jsonPrimitive.content.replace('-', '_').uppercase())
    }

    private fun transformObject(
        element: JsonObject,
        transform: (String, JsonElement) -> Pair<String, JsonElement>,
    ): JsonObject {
        return buildJsonObject {
            element.forEach { (key, value) ->
                val (nextKey, nextValue) = transform(key, value)
                put(nextKey, nextValue)
            }
        }
    }

    private fun yamlToJsonElement(value: Any?): JsonElement {
        return when (value) {
            null -> JsonNull
            is Map<*, *> ->
                buildJsonObject {
                    value.forEach { (key, nestedValue) ->
                        put(key.toString(), yamlToJsonElement(nestedValue))
                    }
                }
            is List<*> ->
                buildJsonArray {
                    value.forEach { add(yamlToJsonElement(it)) }
                }
            is Boolean -> JsonPrimitive(value)
            is Number -> JsonPrimitive(value)
            else -> JsonPrimitive(value.toString())
        }
    }
}
