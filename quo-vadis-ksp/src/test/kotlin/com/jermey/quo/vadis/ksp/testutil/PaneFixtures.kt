package com.jermey.quo.vadis.ksp.testutil

import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.Modifier
import com.jermey.quo.vadis.ksp.models.AdaptStrategy
import com.jermey.quo.vadis.ksp.models.DestinationInfo
import com.jermey.quo.vadis.ksp.models.PaneBackBehavior
import com.jermey.quo.vadis.ksp.models.PaneInfo
import com.jermey.quo.vadis.ksp.models.PaneItemInfo
import com.jermey.quo.vadis.ksp.models.PaneRole

/** A `@Pane` sealed class `com.example.Mail` with [items]. */
fun paneInfo(
    vararg items: PaneItemInfo,
    backBehavior: PaneBackBehavior = PaneBackBehavior.PopUntilScaffoldValueChange,
) = PaneInfo(
    classDeclaration = FakeKSClassDeclaration(
        name = "Mail",
        qualifiedName = "com.example.Mail",
        modifiers = setOf(Modifier.SEALED),
    ),
    name = "mail",
    className = "Mail",
    packageName = "com.example",
    backBehavior = backBehavior,
    panes = items.toList(),
)

/** A `@PaneItem` destination `com.example.<name>`: an object or a class, with or without the `data` modifier. */
fun paneItem(
    name: String,
    role: PaneRole,
    classKind: ClassKind = ClassKind.OBJECT,
    isData: Boolean = true,
) = PaneItemInfo(
    destination = DestinationInfo(
        classDeclaration = FakeKSClassDeclaration(
            name = name,
            qualifiedName = "com.example.$name",
            classKind = classKind,
            modifiers = if (isData) setOf(Modifier.DATA) else emptySet(),
        ),
        className = name,
        qualifiedName = "com.example.$name",
        route = null,
        routeParams = emptyList(),
        isObject = classKind == ClassKind.OBJECT,
        isDataObject = isData && classKind == ClassKind.OBJECT,
        isDataClass = isData && classKind == ClassKind.CLASS,
        isSealedClass = false,
        constructorParams = emptyList(),
        parentSealedClass = "Mail",
    ),
    role = role,
    adaptStrategy = AdaptStrategy.HIDE,
)
