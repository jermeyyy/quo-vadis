package com.jermey.quo.vadis.ksp.generators

import com.jermey.quo.vadis.ksp.models.DestinationInfo
import com.jermey.quo.vadis.ksp.models.ParamInfo
import com.jermey.quo.vadis.ksp.models.SerializerType
import com.jermey.quo.vadis.ksp.testutil.FakeCodeGenerator
import com.jermey.quo.vadis.ksp.testutil.FakeKSClassDeclaration
import com.jermey.quo.vadis.ksp.testutil.FakeKSPLogger
import com.jermey.quo.vadis.ksp.testutil.fakeKSType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

/**
 * Tests the parts of the generated handler that the demo app has no example for.
 *
 * `GeneratedDeepLinksTest` in `composeApp` runs a real generated handler.
 */
class DeepLinkHandlerGeneratorTest : FunSpec({

    fun param(
        name: String,
        type: SerializerType = SerializerType.STRING,
        key: String = name,
        hasDefault: Boolean = false,
        isNullable: Boolean = false,
    ) = ParamInfo(
        name = name,
        type = fakeKSType("com.example.Sort", isNullable),
        hasDefault = hasDefault,
        isArgument = true,
        argumentKey = key,
        serializerType = type,
    )

    fun generate(route: String, vararg params: ParamInfo, logger: FakeKSPLogger = FakeKSPLogger()): String {
        val files = FakeCodeGenerator()
        val destination = DestinationInfo(
            classDeclaration = FakeKSClassDeclaration(name = "Search", qualifiedName = "com.example.Search"),
            className = "Search",
            qualifiedName = "com.example.Search",
            route = route,
            routeParams = Regex("\\{([^}]+)\\}").findAll(route).map { it.groupValues[1] }.toList(),
            isObject = false,
            isDataObject = false,
            isDataClass = true,
            isSealedClass = false,
            constructorParams = params.toList(),
            parentSealedClass = null,
        )
        DeepLinkHandlerGenerator(files, logger, "App").generate(listOf(destination))
        return files.fileContent("AppDeepLinkHandler")
    }

    test("a key provides the property it annotates") {
        val code = generate("search?q={query}", param("text", key = "query"))

        code shouldContain """text = params["query"] ?: return@AppRoutePattern null"""
        code shouldContain "q=\${encodeRouteValue(destination.text)}"
    }

    test("a nullable parameter without a default receives null") {
        val code = generate("search?page={page}", param("page", SerializerType.INT, isNullable = true))

        code shouldContain """page = params["page"]?.toIntOrNull()"""
        code shouldNotContain "return@AppRoutePattern"
        code shouldContain "if (destination.page == null) null else"
    }

    test("enums are read and written by name") {
        val code = generate("search/{sort}", param("sort", SerializerType.ENUM))

        code shouldContain "enumValues<Sort>().firstOrNull { it.name == name }"
        code shouldContain "\${encodeRouteValue(destination.sort)}"
    }

    test("path values are decoded after matching") {
        generate("search/{id}", param("id")) shouldContain "matchResult.groupValues.drop(1).map(::decodeRouteValue)"
    }

    test("the handler opts in to the internal API that it calls") {
        generate("search/{id}", param("id")) shouldContain "@file:OptIn(InternalQuoVadisApi::class)"
    }

    test("a nullable path parameter without a value has no URI") {
        generate("search/{id}", param("id", isNullable = true)) shouldContain "if (destination.id == null) null else"
    }

    test("a parameter of an unsupported type keeps its default and is reported") {
        val logger = FakeKSPLogger()
        val code = generate(
            "search/{id}",
            param("id"),
            param("filters", SerializerType.JSON, hasDefault = true),
            logger = logger,
        )

        code shouldNotContain "filters"
        logger.warnings shouldHaveSize 1
        logger.warnings.single() shouldContain "'filters' of Search can't be read from deep links"
    }
})
