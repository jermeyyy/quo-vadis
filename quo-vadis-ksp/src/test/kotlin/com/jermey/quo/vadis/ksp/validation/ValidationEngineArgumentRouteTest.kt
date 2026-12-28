package com.jermey.quo.vadis.ksp.validation

import com.google.devtools.ksp.symbol.Modifier
import com.jermey.quo.vadis.ksp.models.DestinationInfo
import com.jermey.quo.vadis.ksp.models.ParamInfo
import com.jermey.quo.vadis.ksp.testutil.FakeKSClassDeclaration
import com.jermey.quo.vadis.ksp.testutil.FakeKSPLogger
import com.jermey.quo.vadis.ksp.testutil.fakeKSType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.string.shouldContain

/** Tests how [ValidationEngine] matches `@Argument` parameters with the placeholders of a route. */
class ValidationEngineArgumentRouteTest : FunSpec({

    fun argument(name: String, key: String = name, hasDefault: Boolean = false, isNullable: Boolean = false) =
        ParamInfo(
            name = name,
            type = fakeKSType("kotlin.String", isNullable),
            hasDefault = hasDefault,
            isArgument = true,
            argumentKey = key,
        )

    fun validate(route: String, routeParams: List<String>, vararg params: ParamInfo): FakeKSPLogger {
        val logger = FakeKSPLogger()
        val destination = DestinationInfo(
            classDeclaration = FakeKSClassDeclaration(
                name = "Search",
                qualifiedName = "com.example.Search",
                modifiers = setOf(Modifier.DATA),
                annotationNames = listOf("Destination"),
            ),
            className = "Search",
            qualifiedName = "com.example.Search",
            route = route,
            routeParams = routeParams,
            isObject = false,
            isDataObject = false,
            isDataClass = true,
            isSealedClass = false,
            constructorParams = params.toList(),
            parentSealedClass = null,
        )
        ValidationEngine(logger).validate(
            stacks = emptyList(),
            tabs = emptyList(),
            panes = emptyList(),
            screens = emptyList(),
            allDestinations = listOf(destination),
        )
        return logger
    }

    // The destination has no @Screen, which is reported too
    fun FakeKSPLogger.argumentErrors() = errors.filter { "@Argument" in it }
    fun FakeKSPLogger.routeWarnings() = warnings.filter { "Route param" in it }

    test("a key that differs from the property name matches its placeholder") {
        val logger = validate("search?q={query}", listOf("query"), argument("searchTerm", key = "query"))

        logger.argumentErrors().shouldBeEmpty()
        logger.routeWarnings().shouldBeEmpty()
    }

    test("arguments with a default or a nullable type may be missing in the route") {
        val logger = validate(
            "detail/{id}",
            listOf("id"),
            argument("id"),
            argument("referrer", key = "ref", hasDefault = true),
            argument("note", isNullable = true),
        )

        logger.argumentErrors().shouldBeEmpty()
    }

    test("a required argument that is missing in the route is an error") {
        val errors = validate("detail/{id}", listOf("id"), argument("id"), argument("extra")).argumentErrors()

        errors shouldHaveSize 1
        errors.single() shouldContain "@Argument param 'extra' in Search is not in route pattern 'detail/{id}'"
    }

    test("a required argument whose key is missing in the route is an error") {
        val errors = validate("profile/{id}", listOf("id"), argument("user", key = "userId")).argumentErrors()

        errors shouldHaveSize 1
        errors.single() shouldContain "@Argument key 'userId' on 'user' in Search is not in route pattern"
    }
})
