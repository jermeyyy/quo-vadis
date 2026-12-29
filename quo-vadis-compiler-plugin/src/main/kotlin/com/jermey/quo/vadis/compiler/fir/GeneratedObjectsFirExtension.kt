@file:OptIn(ExperimentalTopLevelDeclarationsGenerationApi::class)

package com.jermey.quo.vadis.compiler.fir

import com.jermey.quo.vadis.compiler.GeneratedMembers
import com.jermey.quo.vadis.compiler.GeneratedNames
import com.jermey.quo.vadis.compiler.QuoVadisClassIds
import org.jetbrains.kotlin.GeneratedDeclarationKey
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Visibilities
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.expressions.FirAnnotation
import org.jetbrains.kotlin.fir.expressions.builder.buildAnnotation
import org.jetbrains.kotlin.fir.expressions.impl.FirEmptyAnnotationArgumentMapping
import org.jetbrains.kotlin.fir.extensions.ExperimentalTopLevelDeclarationsGenerationApi
import org.jetbrains.kotlin.fir.extensions.FirDeclarationGenerationExtension
import org.jetbrains.kotlin.fir.extensions.MemberGenerationContext
import org.jetbrains.kotlin.fir.moduleData
import org.jetbrains.kotlin.fir.plugin.createDefaultPrivateConstructor
import org.jetbrains.kotlin.fir.plugin.createMemberFunction
import org.jetbrains.kotlin.fir.plugin.createTopLevelClass
import org.jetbrains.kotlin.fir.symbols.impl.FirClassLikeSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirClassSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirConstructorSymbol
import org.jetbrains.kotlin.fir.symbols.impl.FirNamedFunctionSymbol
import org.jetbrains.kotlin.fir.types.ConeAttributes
import org.jetbrains.kotlin.fir.types.ConeKotlinType
import org.jetbrains.kotlin.fir.types.CustomAnnotationTypeAttribute
import org.jetbrains.kotlin.fir.types.builder.buildResolvedTypeRef
import org.jetbrains.kotlin.fir.types.constructClassLikeType
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.name.StandardClassIds

/** Marks declarations created by this plugin. */
internal object QuoVadisDeclarationKey : GeneratedDeclarationKey() {
    override fun toString() = "QuoVadis"
}

/**
 * Declares the module's navigation config and deep link handler, so that user code can refer to them.
 * [com.jermey.quo.vadis.compiler.ir.QuoVadisIrGenerationExtension] fills in the bodies.
 */
internal class GeneratedObjectsFirExtension(
    session: FirSession,
    names: GeneratedNames,
    dependencyConfigs: DependencyConfigs
) : FirDeclarationGenerationExtension(session) {

    init {
        dependencyConfigs.sessions += session
    }

    private val types = GeneratedMemberTypes(session)
    private val objects = mapOf(
        names.navigationConfig to
            GeneratedObject(QuoVadisClassIds.GENERATED_NAVIGATION_CONFIG, types.navigationConfigFunctions()),
        names.deepLinkHandler to
            GeneratedObject(QuoVadisClassIds.GENERATED_DEEP_LINK_REGISTRY, types.deepLinkHandlerFunctions())
    )

    // Each source set of a multiplatform module has its own session. Declaring the objects only in the root one
    // (commonMain) makes them visible everywhere, without duplicates.
    override fun getTopLevelClassIds(): Set<ClassId> =
        if (session.moduleData.dependsOnDependencies.isEmpty()) objects.keys else emptySet()

    override fun hasPackage(packageFqName: FqName): Boolean = packageFqName == GeneratedNames.PACKAGE

    override fun generateTopLevelClassLikeDeclaration(classId: ClassId): FirClassLikeSymbol<*>? {
        val generated = objects[classId] ?: return null
        return createTopLevelClass(classId, QuoVadisDeclarationKey, ClassKind.OBJECT) {
            superType(generated.superclass.constructClassLikeType())
        }.symbol
    }

    override fun getCallableNamesForClass(classSymbol: FirClassSymbol<*>, context: MemberGenerationContext): Set<Name> {
        val generated = objects[classSymbol.classId] ?: return emptySet()
        return generated.functions.keys + SpecialNames.INIT
    }

    override fun generateConstructors(context: MemberGenerationContext): List<FirConstructorSymbol> =
        listOf(createDefaultPrivateConstructor(context.owner, QuoVadisDeclarationKey).symbol)

    override fun generateFunctions(
        callableId: CallableId,
        context: MemberGenerationContext?
    ): List<FirNamedFunctionSymbol> {
        val owner = context?.owner
        val declared = objects[owner?.classId]?.functions?.get(callableId.callableName)
        if (owner == null || declared == null) return emptyList()
        val function = createMemberFunction(
            owner,
            QuoVadisDeclarationKey,
            callableId.callableName,
            declared.returnType
        ) {
            visibility = Visibilities.Protected
            status { isOverride = true }
            declared.parameters.forEach { (name, type) -> valueParameter(Name.identifier(name), type) }
        }
        if (declared.isComposable) function.replaceAnnotations(listOf(types.composableAnnotation()))
        return listOf(function.symbol)
    }

    companion object {
        fun factory(
            names: GeneratedNames,
            dependencyConfigs: DependencyConfigs
        ): (FirSession) -> GeneratedObjectsFirExtension =
            { session -> GeneratedObjectsFirExtension(session, names, dependencyConfigs) }
    }
}

private class GeneratedObject(val superclass: ClassId, val functions: Map<Name, GeneratedFunction>)

private class GeneratedFunction(
    val returnType: ConeKotlinType,
    val parameters: List<Pair<String, ConeKotlinType>>,
    val isComposable: Boolean = false
)

/** Signatures of the functions that generated objects override. They mirror the base classes in `quo-vadis-core`. */
private class GeneratedMemberTypes(private val session: FirSession) {

    private val unit get() = session.builtinTypes.unitType.coneType
    private val string get() = session.builtinTypes.stringType.coneType
    private val destination get() = QuoVadisClassIds.NAV_DESTINATION.constructClassLikeType()
    private val nullableDestination
        get() = QuoVadisClassIds.NAV_DESTINATION.constructClassLikeType(isMarkedNullable = true)

    fun navigationConfigFunctions(): Map<Name, GeneratedFunction> = mapOf(
        GeneratedMembers.CONFIGURE to GeneratedFunction(
            unit,
            listOf("spec" to QuoVadisClassIds.GENERATED_CONFIG_SPEC.constructClassLikeType())
        ),
        GeneratedMembers.ADD_DEPENDENCIES to GeneratedFunction(
            unit,
            listOf("dependencies" to QuoVadisClassIds.GENERATED_DEPENDENCIES.constructClassLikeType())
        ),
        GeneratedMembers.DEEP_LINK_HANDLER to GeneratedFunction(
            QuoVadisClassIds.DEEP_LINK_REGISTRY.constructClassLikeType(),
            emptyList()
        ),
        GeneratedMembers.HAS_SCREEN to GeneratedFunction(
            session.builtinTypes.booleanType.coneType,
            listOf("destination" to destination)
        ),
        GeneratedMembers.SCREEN_CONTENT to GeneratedFunction(
            unit,
            listOf(
                "destination" to destination,
                "navigator" to QuoVadisClassIds.NAVIGATOR.constructClassLikeType(isMarkedNullable = true),
                "sharedTransitionScope" to
                    QuoVadisClassIds.SHARED_TRANSITION_SCOPE.constructClassLikeType(isMarkedNullable = true),
                "animatedVisibilityScope" to
                    QuoVadisClassIds.ANIMATED_VISIBILITY_SCOPE.constructClassLikeType(isMarkedNullable = true)
            ),
            isComposable = true
        ),
        GeneratedMembers.TABS_WRAPPER to wrapper(QuoVadisClassIds.TABS_CONTAINER_SCOPE),
        GeneratedMembers.PANE_WRAPPER to wrapper(QuoVadisClassIds.PANE_CONTAINER_SCOPE)
    )

    fun deepLinkHandlerFunctions(): Map<Name, GeneratedFunction> = mapOf(
        GeneratedMembers.CONFIGURE to GeneratedFunction(
            unit,
            listOf("routes" to QuoVadisClassIds.GENERATED_ROUTES.constructClassLikeType())
        ),
        GeneratedMembers.CREATE_DESTINATION to GeneratedFunction(
            nullableDestination,
            listOf(
                "routeIndex" to session.builtinTypes.intType.coneType,
                "params" to QuoVadisClassIds.GENERATED_ROUTE_PARAMS.constructClassLikeType()
            )
        ),
        GeneratedMembers.CREATE_PATH to GeneratedFunction(
            StandardClassIds.String.constructClassLikeType(isMarkedNullable = true),
            listOf("destination" to destination)
        )
    )

    fun composableAnnotation(): FirAnnotation = buildAnnotation {
        annotationTypeRef = buildResolvedTypeRef { coneType = QuoVadisClassIds.COMPOSABLE.constructClassLikeType() }
        argumentMapping = FirEmptyAnnotationArgumentMapping
    }

    private fun wrapper(scope: ClassId) = GeneratedFunction(
        unit,
        listOf("key" to string, "scope" to scope.constructClassLikeType(), "content" to composableLambda()),
        isComposable = true
    )

    /** `@Composable () -> Unit` */
    private fun composableLambda(): ConeKotlinType = StandardClassIds.FunctionN(0).constructClassLikeType(
        typeArguments = arrayOf(unit),
        attributes = ConeAttributes.create(listOf(CustomAnnotationTypeAttribute(listOf(composableAnnotation()))))
    )
}
