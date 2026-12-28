package com.jermey.quo.vadis.compiler.validation

import com.jermey.quo.vadis.compiler.model.NavigationModel

/** Checks a module's navigation declarations before code is generated for them. */
internal class NavigationValidator(
    private val model: NavigationModel,
    private val isApiModule: Boolean,
    private val problems: ProblemReporter
) {
    /** Reports all problems and returns whether code can be generated. */
    fun validate(): Boolean {
        ContainerChecks(model, problems).run()
        TabChecks(model, problems).run()
        DestinationChecks(model, problems).run()
        FunctionChecks(model, isApiModule, problems).run()
        problems.report()
        return !problems.hasErrors
    }
}
