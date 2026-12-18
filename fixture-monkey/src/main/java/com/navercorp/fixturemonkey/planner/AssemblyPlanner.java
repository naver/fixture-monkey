/*
 * Fixture Monkey
 *
 * Copyright (c) 2021-present NAVER Corp.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.navercorp.fixturemonkey.planner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import org.apiguardian.api.API;
import org.apiguardian.api.API.Status;
import org.jspecify.annotations.Nullable;

import com.navercorp.fixturemonkey.api.generator.ArbitraryContainerInfo;
import com.navercorp.fixturemonkey.api.instantiator.InstantiatorProcessResult;
import com.navercorp.fixturemonkey.api.option.FixtureMonkeyOptions;
import com.navercorp.fixturemonkey.api.property.Property;
import com.navercorp.fixturemonkey.api.type.Types;
import com.navercorp.fixturemonkey.customizer.PathDirective;
import com.navercorp.fixturemonkey.customizer.Scope;
import com.navercorp.fixturemonkey.customizer.ScopeChain;
import com.navercorp.fixturemonkey.customizer.ScopeSet;
import com.navercorp.fixturemonkey.customizer.SizeDirective;
import com.navercorp.fixturemonkey.customizer.TiedScopeResolver;
import com.navercorp.fixturemonkey.plugin.LeafTypeRegistry;
import com.navercorp.fixturemonkey.property.JvmNodePropertyFactory;
import com.navercorp.fixturemonkey.seed.LazyEvaluationScope;
import com.navercorp.fixturemonkey.seed.LazySeedScopeSource;
import com.navercorp.fixturemonkey.seed.MonkeySeedScopeSource;
import com.navercorp.fixturemonkey.tracing.TraceContext;
import com.navercorp.fixturemonkey.tracing.TraceContextResolutionListener;
import com.navercorp.fixturemonkey.tree.ContainerSizeResolverFactory;
import com.navercorp.fixturemonkey.tree.DefaultNodeTreeFactory;
import com.navercorp.fixturemonkey.tree.NodeContextFactory;
import com.navercorp.fixturemonkey.tree.NodeTreeFactory;
import com.navercorp.fixturemonkey.tree.TreeContextCache;
import com.navercorp.objectfarm.api.expression.PathExpression;
import com.navercorp.objectfarm.api.input.ContainerDetector;
import com.navercorp.objectfarm.api.input.InlinedValueResolver;
import com.navercorp.objectfarm.api.node.ConcreteTypeResolver;
import com.navercorp.objectfarm.api.node.GenericTypeResolver;
import com.navercorp.objectfarm.api.node.InterfaceResolver;
import com.navercorp.objectfarm.api.node.JvmNode;
import com.navercorp.objectfarm.api.node.JvmNodeContext;
import com.navercorp.objectfarm.api.node.JvmNodePromoter;
import com.navercorp.objectfarm.api.node.LeafTypeResolver;
import com.navercorp.objectfarm.api.node.NodeCustomizer;
import com.navercorp.objectfarm.api.node.SeedScope;
import com.navercorp.objectfarm.api.nodecandidate.FirstMatchNodeCandidateGenerator;
import com.navercorp.objectfarm.api.nodecandidate.JvmNodeCandidate;
import com.navercorp.objectfarm.api.nodecandidate.JvmNodeCandidateGenerator;
import com.navercorp.objectfarm.api.tree.AncestorAwareResolver;
import com.navercorp.objectfarm.api.tree.ExpansionContext;
import com.navercorp.objectfarm.api.tree.JvmNodeCandidateTreeContext;
import com.navercorp.objectfarm.api.tree.JvmNodeTree;
import com.navercorp.objectfarm.api.tree.PathResolver;
import com.navercorp.objectfarm.api.tree.PathResolverContext;
import com.navercorp.objectfarm.api.tree.ResolutionListener;
import com.navercorp.objectfarm.api.type.JvmType;
import com.navercorp.objectfarm.api.type.ReflectiveJvmType;

/**
 * Default assembly planner. Also exposes {@link NodeTreeFactory} and {@link LeafTypeRegistry}.
 * <p>
 * This implementation:
 * <ol>
 *   <li>Analyzes {@link PathDirective}s to extract interface/generic type resolution info,
 *       including {@link SizeDirective} → {@code ContainerSizeResolver} translation</li>
 *   <li>Builds a {@code JvmNodeCandidateTree} from the root type</li>
 *   <li>Transforms the candidate tree into a {@code JvmNodeTree} with resolved types and
 *       container sizes</li>
 * </ol>
 * <p>
 * The {@link PathResolverContext} produced for each plan is carried back inside
 * {@link AssemblyPlan} and passed explicitly to {@link NodeTreeFactory#createAnonymousNodeTree}
 * at the call site, replacing the previous {@code ThreadLocal} smuggling channel.
 * <p>
 * Directive order is preserved end-to-end via {@link PathDirective#sequence()}, so later
 * directives override earlier ones at the same path.
 */
@API(since = "1.2.0", status = Status.EXPERIMENTAL)
public final class AssemblyPlanner implements LeafTypeRegistry {
	private static final ContainerDetector CONTAINER_DETECTOR = ContainerDetector.standard();

	private final MonkeySeedScopeSource monkeySeedScopeSource;

	// Performance optimization cache for (JvmNodeContext, JvmNodeCandidateTree) — keyed by (type, options identity).
	// NOTE: AssemblyPlan/JvmNodeTree are NOT cached because container sizes must vary on each call.

	private final TreeContextCache treeCache;

	private final ConcurrentHashMap<Object, Object> typeMetadataCache = new ConcurrentHashMap<>();

	// Additional leaf type resolvers (e.g., KotlinLeafTypeResolver for Kotlin support).
	// Held here for isLeafType lookups; node-context construction reads them via NodeContextFactory.
	private final List<LeafTypeResolver> additionalLeafTypeResolvers;

	// Resolves what each field of a value passed to set(...) holds while it is decomposed into child
	// paths. Installed by JVM language plugins whose declared properties differ from the raw JVM
	// fields.
	private final InlinedValueResolver inlinedValueResolver;

	private final ContainerSizeResolverFactory containerSizeResolverFactory;
	private final ContainerValuePruner containerValuePruner;
	private final NamedScopeResolver namedScopeResolver;
	private final PathResolverContextFactory pathResolverContextFactory;

	/**
	 * Creates a new planner taking its scopes from the seed claim in use on each thread.
	 */
	public AssemblyPlanner() {
		this(
			Collections.emptyList(),
			Collections.emptyList(),
			null,
			InlinedValueResolver.noOp(),
			MonkeySeedScopeSource.ofThread()
		);
	}

	/**
	 * Creates a new planner with all configurable components.
	 *
	 * @param additionalPromoters        additional node promoters (e.g., KotlinNodePromoter)
	 * @param additionalLeafTypeResolvers additional leaf type resolvers (e.g., KotlinLeafTypeResolver)
	 * @param candidateGeneratorWrapper  wraps the candidate generator with platform-specific
	 *                                   isSupported checks (e.g., KotlinNodeCandidateGenerator)
	 * @param inlinedValueResolver       reconstructs value types a JVM language inlined into the
	 *                                   owning member's field while a value passed to
	 *                                   {@code set(...)} is decomposed
	 * @param monkeySeedScopeSource      the source of the seed scopes of the {@code FixtureMonkey} the planner
	 *                                   plans for, which builder scopes and the unspecified container sizes of
	 *                                   {@code fixed()} builders are taken from
	 */
	public AssemblyPlanner(
		List<JvmNodePromoter> additionalPromoters,
		List<LeafTypeResolver> additionalLeafTypeResolvers,
		@Nullable UnaryOperator<JvmNodeCandidateGenerator> candidateGeneratorWrapper,
		InlinedValueResolver inlinedValueResolver,
		MonkeySeedScopeSource monkeySeedScopeSource
	) {
		this.inlinedValueResolver = inlinedValueResolver;
		this.monkeySeedScopeSource = monkeySeedScopeSource;
		List<JvmNodePromoter> resolvedPromoters = additionalPromoters != null
			? additionalPromoters
			: Collections.emptyList();
		this.additionalLeafTypeResolvers =
			additionalLeafTypeResolvers != null ? additionalLeafTypeResolvers : Collections.emptyList();
		this.containerSizeResolverFactory = new ContainerSizeResolverFactory();
		this.containerValuePruner = new ContainerValuePruner(CONTAINER_DETECTOR);
		NodeContextFactory nodeContextFactory = new NodeContextFactory(
			containerSizeResolverFactory,
			resolvedPromoters,
			this.additionalLeafTypeResolvers,
			candidateGeneratorWrapper
		);
		this.treeCache = new TreeContextCache(new JvmNodeCandidateTreeContext(), nodeContextFactory);
		this.namedScopeResolver = new NamedScopeResolver();
		this.pathResolverContextFactory = new PathResolverContextFactory(
			containerSizeResolverFactory,
			monkeySeedScopeSource
		);
	}

	public AssemblyPlan plan(
		JvmType rootType,
		ScopeSet scopeSet,
		boolean fixed,
		@Nullable FixtureMonkeyOptions options,
		@Nullable TraceContext traceContext,
		SeedScope sampleScope
	) {
		ResolutionListener resolutionListener = TraceContextResolutionListener.of(traceContext);

		return buildAssemblyPlan(rootType, scopeSet, fixed, options, resolutionListener, sampleScope);
	}

	/**
	 * Returns the defined scopes that apply to one sample: the ones without a name, and of the named ones with the
	 * same selector, the ones the sampled builder selected or one chosen from the sample's seed.
	 *
	 * @param definedScopes the defined scopes that may apply to the sample, in declared order
	 * @param selectedNames the names the sampled builder selected, the one selected last at the end
	 * @param weightsByName the weight each name is registered with
	 * @param sampleScope   the seed scope of the sample
	 * @return the defined scopes that apply, in declared order
	 */
	public List<Scope> resolveDefinedScopes(
		List<Scope> definedScopes,
		List<String> selectedNames,
		Map<String, Integer> weightsByName,
		SeedScope sampleScope
	) {
		for (Scope scope : definedScopes) {
			if (scope.getName() != null) {
				return namedScopeResolver.resolve(definedScopes, selectedNames, weightsByName, sampleScope);
			}
		}
		return definedScopes;
	}

	/**
	 * Returns the seed scope of a new builder. A builder created while a lazy value is being evaluated — by
	 * {@code setLazy} or {@code thenApply} — takes a scope nested in the evaluation's, so how many samples came before
	 * does not change it; any other builder takes the next builder scope of the {@code FixtureMonkey}'s seed scope
	 * source.
	 *
	 * @return the new builder's seed scope
	 */
	public SeedScope newBuilderScope() {
		LazySeedScopeSource lazySeedScopeSource = LazyEvaluationScope.currentSource();
		if (lazySeedScopeSource != null) {
			return lazySeedScopeSource.nextBuilder();
		}
		return monkeySeedScopeSource.nextBuilder();
	}

	private AssemblyPlan buildAssemblyPlan(
		JvmType rootType,
		ScopeSet scopeSet,
		boolean fixed,
		@Nullable FixtureMonkeyOptions options,
		ResolutionListener resolutionListener,
		SeedScope sampleScope
	) {

		@SuppressWarnings({"argument", "methodref.return", "return"})
		Function<Property, String> nameResolver = options != null
			? property -> options.getPropertyNameResolver(property).resolve(property)
			: (Property p) -> p.getName();
		long analyzeStart = System.nanoTime();
		AnalysisResult analysisResult = ManipulatorAnalyzer.analyze(
			scopeSet.getRootScope(),
			nameResolver,
			inlinedValueResolver,
			sampleScope,
			containerSizeResolverFactory
		);
		long analyzeTimeNanos = System.nanoTime() - analyzeStart;

		JvmType resolvedRootType = resolveRootType(rootType, analysisResult, options, sampleScope);

		Map<PathExpression, @Nullable Object> prunedValuesByPath =
			containerValuePruner.pruneValuesExceedingContainerSize(
				analysisResult.getValuesByPath(),
				analysisResult.getLatestSizeDirectiveByPath(),
				analysisResult.getValueOrderByPath(),
				analysisResult.getJustPaths()
			);

		ContainerValuePruner.pruneChildrenOfJustPaths(prunedValuesByPath, analysisResult.getJustPaths());

		List<AnalyzedScope> analyzedDefinedScopes =
			ManipulatorAnalyzer.analyze(scopeSet.getDefinedScopes());
		List<Map.Entry<AnalyzedScope, Map<PathExpression, ArbitraryContainerInfo>>> definedScopeContainerSizes =
			pathResolverContextFactory.resolveContainerSizes(analyzedDefinedScopes);
		TiedScopeResolver tiedScopeResolver = TiedScopeResolver.of(scopeSet.getDefinedScopes(), sampleScope);

		Map<Class<?>, InstantiatorProcessResult> instantiators = scopeSet.getGlobalInstantiators();

		PathResolverContext resolverContext = pathResolverContextFactory.build(
			analysisResult,
			definedScopeContainerSizes,
			scopeSet,
			resolutionListener,
			fixed,
			options,
			definedScopeInstantiatorChildCandidateResolver(scopeSet, resolvedRootType, options, tiedScopeResolver),
			sampleScope,
			tiedScopeResolver
		);

		ExpansionContext expansionContext = null;
		Set<PathExpression> rootValuePaths = analysisResult.getValuesByPath().keySet();
		if (!rootValuePaths.isEmpty()) {
			expansionContext = new ExpansionContext(rootValuePaths);
		}

		long treeBuildStart = System.nanoTime();
		DefaultNodeTreeFactory nodeTreeFactory =
			new DefaultNodeTreeFactory(treeCache, options, resolverContext, instantiators, expansionContext);
		JvmNodeTree nodeTree = nodeTreeFactory.createConcreteNodeTree(
			resolvedRootType,
			rootType,
			PathExpression.root(),
			Collections.emptyList()
		);
		long treeBuildTimeNanos = System.nanoTime() - treeBuildStart;

		ValueProjection valueProjection = ValueProjection.fromPathExpressionMap(nodeTree, prunedValuesByPath);

		return new AssemblyPlan(
			valueProjection,
			analysisResult,
			analyzedDefinedScopes,
			scopeSet,
			nodeTreeFactory,
			inlinedValueResolver,
			typeMetadataCache,
			analyzeTimeNanos,
			treeBuildTimeNanos,
			sampleScope,
			tiedScopeResolver
		);
	}

	private @Nullable AncestorAwareResolver<List<JvmNodeCandidate>> definedScopeInstantiatorChildCandidateResolver(
		ScopeSet scopeSet,
		JvmType rootType,
		@Nullable FixtureMonkeyOptions options,
		TiedScopeResolver tiedScopeResolver
	) {
		if (!scopeSet.hasScopedInstantiators()) {
			return null;
		}
		Map<Map<Class<?>, InstantiatorProcessResult>, JvmNodeCandidateGenerator> generatorsByInstantiators =
			new IdentityHashMap<>();
		return (node, ancestors) -> {
			List<JvmNode> chain = new ArrayList<>(ancestors);
			chain.add(node);
			Map<Class<?>, InstantiatorProcessResult> scoped = scopeSet.scopedInstantiatorsAt(
				Types.normalizeRawType(node.getConcreteType().getRawType()),
				ScopeChain.ofNodes(chain, JvmNodePropertyFactory.ofChain(chain), tiedScopeResolver)
			);
			if (scoped == null) {
				return null;
			}
			return generatorsByInstantiators
				.computeIfAbsent(
					scoped,
					it -> new FirstMatchNodeCandidateGenerator(
						treeCache.getOrBuildNodeContext(rootType, options, it).getCandidateNodeGenerators()
					)
				)
				.generateNextNodeCandidates(node.getConcreteType());
		};
	}

	/**
	 * Resolves the planning-phase root type by the same rule as the nodes below it, {@link ConcreteTypeResolver},
	 * with the {@code $}-path {@link InterfaceResolver} and {@link GenericTypeResolver} declared latest, such as
	 * the ones from {@code set(concreteValue)}.
	 * <p>
	 * An interface or abstract type left by the rule, such as one that is not a container, is kept, so that its
	 * implementation is chosen at assembly time for each sample, as for a property.
	 */
	private JvmType resolveRootType(
		JvmType rootType,
		AnalysisResult analysisResult,
		@Nullable FixtureMonkeyOptions options,
		SeedScope sampleScope
	) {
		JvmNodeContext context = treeCache.getOrBuildNodeContext(rootType, options, Collections.emptyMap());
		return new ConcreteTypeResolver(context).resolve(
			rootType,
			findLatestAtRoot(analysisResult.getInterfaceResolvers()),
			findLatestAtRoot(analysisResult.getGenericTypeResolvers()),
			sampleScope.at(PathExpression.root())
		);
	}

	private static <T extends NodeCustomizer> @Nullable T findLatestAtRoot(List<PathResolver<T>> resolvers) {
		PathExpression rootPath = PathExpression.root();
		T last = null;
		for (PathResolver<T> resolver : resolvers) {
			if (resolver.matches(rootPath)) {
				last = resolver.getCustomizer();
			}
		}
		return last;
	}

	@Override
	public boolean isLeafType(Class<?> type) {
		if (Types.isJavaType(type)) {
			return true;
		}

		JvmType jvmType = new ReflectiveJvmType(type);
		for (LeafTypeResolver resolver : additionalLeafTypeResolvers) {
			if (resolver.isLeafType(jvmType)) {
				return true;
			}
		}

		return false;
	}
}
