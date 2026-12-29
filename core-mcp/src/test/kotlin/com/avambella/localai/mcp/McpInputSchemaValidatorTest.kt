package com.avambella.localai.mcp

import org.junit.Assert.assertThrows
import org.junit.Test

class McpInputSchemaValidatorTest {
    @Test
    fun acceptsArgumentsMatchingNestedObjectSchema() {
        val schema = """{
            "type":"object",
            "properties":{
                "query":{"type":"string","minLength":1,"maxLength":80},
                "options":{"type":"object","properties":{"limit":{"type":"integer","minimum":1,"maximum":10}},"required":["limit"],"additionalProperties":false}
            },
            "required":["query","options"],
            "additionalProperties":false
        }"""
        McpInputSchemaValidator.validate(
            schema,
            """{"query":"weather","options":{"limit":5}}"""
        )
    }

    @Test
    fun rejectsMissingRequiredAndUnexpectedProperties() {
        val schema = """{"type":"object","properties":{"name":{"type":"string"}},"required":["name"],"additionalProperties":false}"""
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(schema, """{}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(schema, """{"name":"odin","admin":true}""")
        }
    }

    @Test
    fun rejectsWrongTypesAndOutOfRangeValues() {
        val schema = """{"type":"object","properties":{"count":{"type":"integer","minimum":1,"maximum":3}},"required":["count"]}"""
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(schema, """{"count":"2"}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(schema, """{"count":4}""")
        }
    }

    @Test
    fun rejectsMalformedRemoteSchemaDefinitions() {
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"object","properties":{"name":{"type":"unsupported"}}}""",
                """{"name":"odin"}"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"object","maxLength":"unbounded"}""",
                """{}"""
            )
        }
    }

    @Test
    fun rejectsEveryPropertyWhenAdditionalPropertiesIsFalseWithoutProperties() {
        val schema = """{"type":"object","additionalProperties":false}"""
        McpInputSchemaValidator.validate(schema, """{}""")
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(schema, """{"unexpected":true}""")
        }
    }

    @Test
    fun rejectsUnsupportedValidationKeywords() {
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"object","patternProperties":{".*":{"type":"string"}}}""",
                """{"anything":"value"}"""
            )
        }
    }
    @Test
    fun rejectsRequiredPropertiesThatAreNotDeclared() {
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"object","properties":{},"required":["missing"]}""",
                """{}"""
            )
        }
    }

    @Test
    fun rejectsConstraintsAppliedToIncompatibleTypes() {
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"number","minLength":1}""",
                """3"""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"string","items":{"type":"string"}}""",
                """"hello""""
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"array","maxItems":999999999999}""",
                """[]"""
            )
        }
    }

    @Test
    fun rejectsEmptyEnumAndNonFiniteNumericBounds() {
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate("""{"type":"string","enum":[]}""", """"odin"""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            McpInputSchemaValidator.validate(
                """{"type":"number","minimum":1e999}""",
                """1"""
            )
        }
    }

}
