package com.jermey.navplayground.demo

import com.jermey.navplayground.navigation.ContainerDemoDestination
import com.jermey.navplayground.navigation.ExploreTab
import com.jermey.navplayground.navigation.SearchDestination
import com.jermey.quo.vadis.core.navigation.destination.NavDestination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Runs the deep link handlers generated for the demo modules. */
class GeneratedDeepLinksTest {

    private val links = NavigationModule().navigationConfig().deepLinkRegistry

    private fun assertRoundTrip(uri: String, destination: NavDestination) {
        assertEquals(destination, links.resolve(uri))
        assertEquals(uri, links.createUri(destination, "app"))
    }

    @Test
    fun pathParametersAreExtracted() {
        assertRoundTrip("app://explore/detail/42", ExploreTab.Detail(itemId = "42"))
        assertRoundTrip(
            "app://explore/filters/name/4/books",
            ExploreTab.Filters(sortOrder = "name", ratingFilter = "4", category = "books")
        )
    }

    @Test
    fun pathParametersAreConvertedToTheirType() {
        assertRoundTrip("app://container-demo/7", ContainerDemoDestination(itemId = 7))
        assertNull(links.resolve("app://container-demo/seven"))
    }

    @Test
    fun queryParametersAreConvertedToTheirType() {
        assertRoundTrip(
            "app://search/results?query=kotlin&page=2&sortAsc=false",
            SearchDestination.Results(query = "kotlin", page = 2, sortAsc = false)
        )
        assertEquals(
            SearchDestination.Results(query = "kotlin", sortAsc = false),
            links.resolve("app://search/results?query=kotlin&sortAsc=FALSE")
        )
    }

    @Test
    fun missingOrInvalidOptionalParametersKeepTheirDefault() {
        val defaults = SearchDestination.Results(query = "kotlin")

        assertEquals(defaults, links.resolve("app://search/results?query=kotlin"))
        assertEquals(defaults, links.resolve("app://search/results?query=kotlin&page=two&sortAsc=maybe"))
    }

    @Test
    fun missingRequiredQueryParameterDoesNotMatch() {
        assertNull(links.resolve("app://search/results?page=2"))
    }

    @Test
    fun queryNamesAreMappedToParameters() {
        assertRoundTrip(
            "app://search/detail/42?highlight=kotlin&related=false",
            SearchDestination.Detail(itemId = "42", highlightTerm = "kotlin", showRelated = false)
        )
        assertRoundTrip("app://search/detail/42?related=true", SearchDestination.Detail(itemId = "42"))
    }

    @Test
    fun specialCharactersAreEncoded() {
        assertRoundTrip("app://explore/detail/a%2Fb%20%C5%BC", ExploreTab.Detail(itemId = "a/b ż"))
        assertRoundTrip(
            "app://search/detail/50%25?highlight=a%26b%3Dc%2Bd&related=true",
            SearchDestination.Detail(itemId = "50%", highlightTerm = "a&b=c+d")
        )
    }

    @Test
    fun inheritedPathParametersHaveNoUri() {
        assertEquals(ContainerDemoDestination.Info, links.resolve("app://container-demo/7/info"))
        assertNull(links.createUri(ContainerDemoDestination.Info, "app"))
    }
}
