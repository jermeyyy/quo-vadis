package com.jermey.quo.vadis.compiler.validation

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactory1
import org.jetbrains.kotlin.diagnostics.KtDiagnosticFactoryToRendererMap
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.diagnostics.error1
import org.jetbrains.kotlin.diagnostics.rendering.BaseDiagnosticRendererFactory
import org.jetbrains.kotlin.diagnostics.rendering.CommonRenderers
import org.jetbrains.kotlin.diagnostics.warning1
import org.jetbrains.kotlin.ir.IrDiagnosticReporter
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.util.file

/** The compiler diagnostics of this plugin. Their names work in `@Suppress`. */
internal object QuoVadisDiagnostics : KtDiagnosticsContainer() {
    val QUO_VADIS_ERROR by error1<PsiElement, String>()
    val QUO_VADIS_WARNING by warning1<PsiElement, String>()

    override fun getRendererFactory(): BaseDiagnosticRendererFactory = Renderers

    private object Renderers : BaseDiagnosticRendererFactory() {
        override val MAP by KtDiagnosticFactoryToRendererMap("QuoVadis") { map ->
            map.put(QUO_VADIS_ERROR, "{0}", CommonRenderers.STRING)
            map.put(QUO_VADIS_WARNING, "{0}", CommonRenderers.STRING)
        }
    }
}

/** Collects problems with declarations of the module being compiled, and reports them. */
internal class ProblemReporter(private val reporter: IrDiagnosticReporter) {

    private val errors = mutableMapOf<IrDeclaration, MutableList<String>>()
    private val warnings = mutableMapOf<IrDeclaration, MutableList<String>>()

    val hasErrors: Boolean get() = errors.isNotEmpty()

    fun error(declaration: IrDeclaration, problem: String, fix: String) {
        errors.getOrPut(declaration, ::mutableListOf) += "$problem. Fix: $fix"
    }

    fun warning(declaration: IrDeclaration, problem: String, fix: String) {
        warnings.getOrPut(declaration, ::mutableListOf) += "$problem. Fix: $fix"
    }

    /** Reports one diagnostic for each declaration, because the compiler only shows the first one at a position. */
    fun report() {
        report(QuoVadisDiagnostics.QUO_VADIS_ERROR, errors)
        report(QuoVadisDiagnostics.QUO_VADIS_WARNING, warnings)
    }

    private fun report(factory: KtDiagnosticFactory1<String>, problems: Map<IrDeclaration, List<String>>) {
        problems.forEach { (declaration, messages) ->
            reporter.at(declaration, declaration.file).report(factory, messages.joinToString("\n"))
        }
    }
}
