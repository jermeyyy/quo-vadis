package com.jermey.navplayground.navigation

/**
 * Test tags that the Appium suite in `e2e/` uses to find controls of the demo app.
 *
 * Android exposes them as resource ids (`testTagsAsResourceId` in `MainActivity`), iOS as accessibility identifiers.
 * Keep the values in sync with `e2e/src/tags.ts`.
 */
object DemoTestTags {
    const val HOME_MENU = "home.menu"

    const val DETAIL_TITLE = "detail.title"

    const val RESULT_PICK = "result.pick"
    const val RESULT_SELECTED = "result.selected"
    const val RESULT_MESSAGE = "result.message"

    const val BACK_HANDLER_INPUT = "back_handler.input"
    const val BACK_HANDLER_STATUS = "back_handler.status"

    const val EXPLORE_SEARCH = "explore.search"
    const val EXPLORE_SEARCH_SUBMIT = "explore.search.submit"
    const val EXPLORE_CLEAR_FILTERS = "explore.clear_filters"

    const val PROFILE_EDIT = "profile.edit"
    const val PROFILE_NAME = "profile.name"
    const val PROFILE_EMAIL = "profile.email"
    const val PROFILE_BIO = "profile.bio"

    const val SETTINGS_ABOUT = "settings.about"
    const val SETTINGS_DETAIL_BODY = "settings.detail.body"

    /** Item of the bottom navigation bar, for example `nav.home`. */
    fun mainTab(label: String): String = "nav.${label.lowercase()}"

    /** Card on the Home screen that opens a navigation pattern, for example `home.master_detail`. */
    fun homePattern(pattern: String): String = "home.$pattern"

    /** Row of the master list, for example `master.item_3`. */
    fun masterItem(itemId: String): String = "master.$itemId"

    /** Related item on the detail screen, by position. */
    fun relatedItem(index: Int): String = "detail.related.$index"

    /** Item of the result picker. */
    fun pickerItem(itemId: String): String = "picker.$itemId"

    /** Example card on the deep link screen, for example `deep_link.app://process/start`. */
    fun deepLink(uri: String): String = "deep_link.$uri"
}
