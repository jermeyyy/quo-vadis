package com.jermey.quo.vadis.core.codegen

import com.jermey.quo.vadis.core.InternalQuoVadisApi
import com.jermey.quo.vadis.core.navigation.destination.percentDecode
import com.jermey.quo.vadis.core.navigation.destination.percentEncode

/** Returns the percent-encoded text of [value] for a deep link URI. Enums are written by name. */
@InternalQuoVadisApi
fun encodeRouteValue(value: Any?): String = percentEncode(if (value is Enum<*>) value.name else value.toString())

/** Decodes the percent-encoded [value] of a path parameter. */
@InternalQuoVadisApi
fun decodeRouteValue(value: String): String = percentDecode(value)
