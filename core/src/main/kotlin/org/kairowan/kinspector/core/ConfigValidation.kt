package org.kairowan.kinspector.core

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** kariowan: One schema validation error with a JSON-path-like location. */
data class ConfigValidationError(
    val path: String,
    val message: String,
)

/** kariowan: Aggregates config validation failures into one readable exception payload. */
class ConfigValidationException(
    val errors: List<ConfigValidationError>,
) : IllegalArgumentException(
        buildString {
            appendLine("Invalid KInspector config:")
            errors.forEach { error ->
                appendLine("- ${error.path}: ${error.message}")
            }
        }.trim(),
    )

/** kariowan: Lightweight schema validator for KInspector config files before typed decoding. */
object KInspectorConfigSchemaValidator {
    fun validate(element: JsonElement): List<ConfigValidationError> {
        val errors = mutableListOf<ConfigValidationError>()
        validateRoot("$", element, errors)
        return errors
    }

    private fun validateRoot(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val root = requireObject(path, element, "Config root must be an object.", errors) ?: return

        validateAllowedKeys(path, root, rootKeys, errors)

        root["rules"]?.let { validateRules("$path.rules", it, errors) }
        root["architecture"]?.let { validateArchitecture("$path.architecture", it, errors) }
        root["gates"]?.let { validateGates("$path.gates", it, errors) }
        root["reporting"]?.let { validateReporting("$path.reporting", it, errors) }
    }

    private fun validateRules(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val rules = requireObject(path, element, "`rules` must be an object keyed by rule id.", errors) ?: return

        rules.forEach { (ruleId, ruleConfig) ->
            val rulePath = "$path.$ruleId"
            val ruleObject = requireObject(rulePath, ruleConfig, "Rule configuration must be an object.", errors) ?: return@forEach

            validateAllowedKeys(rulePath, ruleObject, ruleConfigKeys, errors)
            ruleObject["enabled"]?.let { validateBoolean("$rulePath.enabled", it, errors, "enabled") }
            ruleObject["severity"]?.let { validateSeverity("$path.$ruleId.severity", it, errors) }
            ruleObject["params"]?.let { validateStringMap("$path.$ruleId.params", it, errors, expectedValueLabel = "scalar", allowNonStringPrimitive = true) }
        }
    }

    private fun validateArchitecture(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val architecture = requireObject(path, element, "`architecture` must be an object.", errors) ?: return

        validateAllowedKeys(path, architecture, architectureKeys, errors)
        architecture["allowedDependencies"]?.let { validateStringArrayMap("$path.allowedDependencies", it, errors) }
        architecture["moduleLayerOverrides"]?.let { validateStringMap("$path.moduleLayerOverrides", it, errors) }
        architecture["moduleOwners"]?.let { validateStringMap("$path.moduleOwners", it, errors) }
        architecture["packageOwners"]?.let { validateStringMap("$path.packageOwners", it, errors) }
        architecture["ownerAllowlist"]?.let { validateStringArrayMap("$path.ownerAllowlist", it, errors) }
        architecture["moduleAllowlist"]?.let { validateStringArrayMap("$path.moduleAllowlist", it, errors) }
        architecture["dependencyRules"]?.let { validateDependencyRules("$path.dependencyRules", it, errors) }
    }

    private fun validateDependencyRules(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val rules = element as? JsonArray
        if (rules == null) {
            errors += ConfigValidationError(path, "`dependencyRules` must be an array.")
            return
        }

        rules.forEachIndexed { index, item ->
            val rulePath = "$path[$index]"
            val ruleObject = requireObject(rulePath, item, "Dependency rule must be an object.", errors) ?: return@forEachIndexed

            validateAllowedKeys(rulePath, ruleObject, dependencyRuleKeys, errors)
            ruleObject["name"]?.let { validateStringValue("$rulePath.name", it, errors) }
            val fromSelector = ruleObject["from"]
            if (fromSelector == null) {
                errors += ConfigValidationError("$rulePath.from", "`from` is required.")
            } else {
                validateArchitectureSelector("$rulePath.from", fromSelector, errors, allowEmpty = false)
            }

            val hasAllow = ruleObject["allow"] != null
            val hasDeny = ruleObject["deny"] != null
            if (!hasAllow && !hasDeny) {
                errors += ConfigValidationError(rulePath, "Dependency rule must define at least one of `allow` or `deny`.")
            }
            ruleObject["allow"]?.let { validateArchitectureSelector("$rulePath.allow", it, errors, allowEmpty = false) }
            ruleObject["deny"]?.let { validateArchitectureSelector("$rulePath.deny", it, errors, allowEmpty = false) }
        }
    }

    private fun validateArchitectureSelector(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
        allowEmpty: Boolean,
    ) {
        val selector = requireObject(path, element, "Selector must be an object.", errors) ?: return

        validateAllowedKeys(path, selector, architectureSelectorKeys, errors)
        selector["modules"]?.let { validateStringArray("$path.modules", it, errors) }
        selector["layers"]?.let { validateStringArray("$path.layers", it, errors) }
        selector["owners"]?.let { validateStringArray("$path.owners", it, errors) }

        val hasSelector =
            selector["modules"] != null ||
                selector["layers"] != null ||
                selector["owners"] != null
        if (!allowEmpty && !hasSelector) {
            errors += ConfigValidationError(path, "Selector must declare at least one of `modules`, `layers`, or `owners`.")
        }
    }

    private fun validateGates(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val gates = requireObject(path, element, "`gates` must be an object.", errors) ?: return

        validateAllowedKeys(path, gates, gateKeys, errors)
        validateBooleanKeys(path, gates, setOf("failOnError", "failOnNewError", "failOnUnownedModule", "failOnOwnerDrift"), errors)
        gates["failOnOwnerDriftStatuses"]?.let {
            validateEnumArray(
                path = "$path.failOnOwnerDriftStatuses",
                element = it,
                allowedValues = ownerDriftStatuses,
                errors = errors,
            )
        }
    }

    private fun validateReporting(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val reporting = requireObject(path, element, "`reporting` must be an object.", errors) ?: return

        validateAllowedKeys(path, reporting, reportingKeys, errors)
        reporting["locale"]?.let {
            validateEnumValue(
                path = "$path.locale",
                element = it,
                allowedValues = reportLocales,
                errors = errors,
            )
        }
        reporting["prComment"]?.let { validatePrComment("$path.prComment", it, errors) }
    }

    private fun validatePrComment(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val prComment = requireObject(path, element, "`prComment` must be an object.", errors) ?: return

        validateAllowedKeys(path, prComment, prCommentKeys, errors)
        prComment["mode"]?.let {
            validateEnumValue(path = "$path.mode", element = it, allowedValues = markdownSummaryModes, errors = errors)
        }
        prComment["maxItems"]?.let {
            val value = (it as? JsonPrimitive)?.content?.toIntOrNull()
            if (value == null || value <= 0) {
                errors += ConfigValidationError("$path.maxItems", "`maxItems` must be a positive integer.")
            }
        }
        prComment["overflowStrategy"]?.let {
            validateEnumValue(
                path = "$path.overflowStrategy",
                element = it,
                allowedValues = markdownOverflowStrategies,
                errors = errors,
            )
        }
        prComment["issueSortStrategy"]?.let {
            validateEnumValue(
                path = "$path.issueSortStrategy",
                element = it,
                allowedValues = compactIssueSortStrategies,
                errors = errors,
            )
        }
    }

    private fun validateSeverity(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val value = (element as? JsonPrimitive)?.content?.replace('-', '_')?.uppercase()
        if (value !in severities) {
            errors += ConfigValidationError(path, "`severity` must be one of INFO, WARNING, ERROR.")
        }
    }

    private fun validateEnumValue(
        path: String,
        element: JsonElement,
        allowedValues: Set<String>,
        errors: MutableList<ConfigValidationError>,
    ) {
        val value = (element as? JsonPrimitive)?.content?.replace('-', '_')?.uppercase()
        if (value !in allowedValues) {
            errors += ConfigValidationError(path, "Expected one of ${allowedValues.sorted().joinToString()}.")
        }
    }

    private fun validateEnumArray(
        path: String,
        element: JsonElement,
        allowedValues: Set<String>,
        errors: MutableList<ConfigValidationError>,
    ) {
        val array = element as? JsonArray
        if (array == null) {
            errors += ConfigValidationError(path, "Expected an array.")
            return
        }

        array.forEachIndexed { index, item ->
            validateEnumValue("$path[$index]", item, allowedValues, errors)
        }
    }

    private fun validateStringMap(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
        expectedValueLabel: String = "string",
        allowNonStringPrimitive: Boolean = false,
    ) {
        val map = requireObject(path, element, "Expected an object.", errors) ?: return

        map.forEach { (key, value) ->
            val valuePath = "$path.$key"
            when {
                value !is JsonPrimitive -> errors += ConfigValidationError(valuePath, "Expected a $expectedValueLabel value.")
                !allowNonStringPrimitive && !value.isString -> errors += ConfigValidationError(valuePath, "Expected a $expectedValueLabel value.")
            }
        }
    }

    private fun validateStringArrayMap(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val map = requireObject(path, element, "Expected an object.", errors) ?: return

        map.forEach { (key, value) ->
            validateStringArray("$path.$key", value, errors)
        }
    }

    private fun validateStringArray(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val array = element as? JsonArray
        if (array == null) {
            errors += ConfigValidationError(path, "Expected an array of strings.")
            return
        }

        array.forEachIndexed { index, item ->
            val primitive = item as? JsonPrimitive
            if (primitive == null || !primitive.isString) {
                errors += ConfigValidationError("$path[$index]", "Expected a string.")
            }
        }
    }

    private fun validateAllowedKeys(
        path: String,
        objectValue: JsonObject,
        allowedKeys: Set<String>,
        errors: MutableList<ConfigValidationError>,
    ) {
        objectValue.keys
            .filterNot { it in allowedKeys }
            .forEach { unknownKey ->
                errors += ConfigValidationError(path, "Unknown property `$unknownKey`.")
            }
    }

    private fun validateBooleanKeys(
        path: String,
        objectValue: JsonObject,
        keys: Set<String>,
        errors: MutableList<ConfigValidationError>,
    ) {
        keys.forEach { key ->
            objectValue[key]?.let { validateBoolean("$path.$key", it, errors, key) }
        }
    }

    private fun validateBoolean(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
        key: String,
    ) {
        if (element !is JsonPrimitive || !element.isBoolean()) {
            errors += ConfigValidationError(path, "`$key` must be boolean.")
        }
    }

    private fun validateStringValue(
        path: String,
        element: JsonElement,
        errors: MutableList<ConfigValidationError>,
    ) {
        val primitive = element as? JsonPrimitive
        if (primitive == null || !primitive.isString) {
            errors += ConfigValidationError(path, "Expected a string.")
        }
    }

    private fun requireObject(
        path: String,
        element: JsonElement,
        message: String,
        errors: MutableList<ConfigValidationError>,
    ): JsonObject? {
        val objectValue = element as? JsonObject
        if (objectValue == null) {
            errors += ConfigValidationError(path, message)
        }
        return objectValue
    }

    private fun JsonPrimitive.isBoolean(): Boolean {
        return content == "true" || content == "false"
    }

    private val rootKeys = setOf("rules", "architecture", "gates", "reporting")
    private val ruleConfigKeys = setOf("enabled", "severity", "params")
    private val architectureKeys =
        setOf(
            "allowedDependencies",
            "moduleLayerOverrides",
            "moduleOwners",
            "packageOwners",
            "ownerAllowlist",
            "moduleAllowlist",
            "dependencyRules",
        )
    private val dependencyRuleKeys = setOf("name", "from", "allow", "deny")
    private val architectureSelectorKeys = setOf("modules", "layers", "owners")
    private val gateKeys = setOf("failOnError", "failOnNewError", "failOnUnownedModule", "failOnOwnerDrift", "failOnOwnerDriftStatuses")
    private val reportingKeys = setOf("locale", "prComment")
    private val prCommentKeys = setOf("mode", "maxItems", "overflowStrategy", "issueSortStrategy")
    private val severities = setOf("INFO", "WARNING", "ERROR")
    private val reportLocales = ReportLocale.entries.map { it.name }.toSet()
    private val ownerDriftStatuses = OwnerDriftStatus.entries.map { it.name }.toSet()
    private val markdownSummaryModes = MarkdownSummaryMode.entries.map { it.name }.toSet()
    private val markdownOverflowStrategies = MarkdownOverflowStrategy.entries.map { it.name }.toSet()
    private val compactIssueSortStrategies = CompactIssueSortStrategy.entries.map { it.name }.toSet()
}
