/*
 * This file is part of Burningwave Graph.
 *
 * Author: Roberto Gentili
 *
 * Hosted at: https://github.com/burningwave/graph
 *
 * --
 *
 * The MIT License (MIT)
 *
 * Copyright (c) 2019 Roberto Gentili
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
 * documentation files (the "Software"), to deal in the Software without restriction, including without
 * limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
 * the Software, and to permit persons to whom the Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or substantial
 * portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT
 * LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO
 * EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN
 * AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE
 * OR OTHER DEALINGS IN THE SOFTWARE.
 */
package org.burningwave.graph;

import static org.burningwave.core.assembler.StaticComponentContainer.ByFieldOrByMethodPropertyAccessor;
import static org.burningwave.core.assembler.StaticComponentContainer.ByMethodOrByFieldPropertyAccessor;
import static org.burningwave.core.assembler.StaticComponentContainer.Classes;
import static org.burningwave.core.assembler.StaticComponentContainer.Driver;
import static org.burningwave.core.assembler.StaticComponentContainer.IterableObjectHelper;
import static org.burningwave.core.assembler.StaticComponentContainer.Members;
import static org.burningwave.core.assembler.StaticComponentContainer.Strings;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.burningwave.core.Component;
import org.burningwave.core.Virtual;
import org.burningwave.core.assembler.ComponentSupplier;
import org.burningwave.core.classes.ClassFactory;
import org.burningwave.core.classes.FunctionSourceGenerator;
import org.burningwave.core.classes.LoadOrBuildAndDefineConfig;
import org.burningwave.core.classes.MethodCriteria;
import org.burningwave.core.classes.PojoSourceGenerator;
import org.burningwave.core.classes.TypeDeclarationSourceGenerator;
import org.burningwave.core.classes.UnitSourceGenerator;
import org.burningwave.core.extension.CommandWrapper;
import org.burningwave.graph.ControllableContext.Directive;


/**
 * Builds the groups of functions from their configurations ({@link Config}) and creates the contexts of their
 * execution. It keeps the groups that it builds and the contexts that {@link #createContext()} creates, and closes them
 * when it is closed:
 * <pre>{@code
 * Config config = Config.Factory.getInstance().build("graphConfig/main.graph");
 * Map<String, Object> services = new LinkedHashMap<>();
 * services.put("service", new Service());
 * Factory factory = Factory.getInstance();
 * Functions functions = factory.build(config, services);
 * Context context = factory.createContext();
 * functions.executeOn(context);
 * factory.close(functions);
 * factory.close(context);
 * }</pre>
 */
public class Factory implements Component {
	ComponentSupplier componentSupplier;
	List<Functions> functionList;
	List<Context> contextList;

	private Factory(ComponentSupplier componentSupplier) {
		this.componentSupplier = componentSupplier;
		functionList = new CopyOnWriteArrayList<>();
		contextList = new CopyOnWriteArrayList<>();
	}

	/**
	 * Creates a factory that uses the components of a component supplier of Burningwave Core.
	 *
	 * @param componentSupplier the component supplier
	 * @return the new factory
	 */
	public static Factory create(ComponentSupplier componentSupplier) {
		return new Factory(componentSupplier);
	}

	/**
	 * Returns the factory of a component supplier of Burningwave Core, creating it at the first call.
	 *
	 * @param componentSupplier the component supplier
	 * @return the factory
	 */
	public static Factory getOrCreateFrom(ComponentSupplier componentSupplier) {
		return componentSupplier.getOrCreate(Factory.class, () -> new Factory(componentSupplier));
	}

	/**
	 * Returns the factory of the component supplier of Burningwave Core ({@link ComponentSupplier#getInstance()}).
	 *
	 * @return the factory
	 */
	public static Factory getInstance() {
		return getOrCreateFrom(ComponentSupplier.getInstance());
	}

	List<Directive> getAllDirectives() {
		List<Directive> directives = new ArrayList<>();
		directives.addAll(
			Stream.of(Directive.Functions.values()).collect(Collectors.toList()));
		directives.addAll(
			Stream.of(Directive.Functions.ForCollection.values()).collect(Collectors.toList()));
		return directives;
	}

	Map<String, Directive> getDirectives(Config.OnException[] onException) {
		Map<String, Directive> directives = new LinkedHashMap<>();
		if (onException != null) {
			for (Config.OnException temp : onException) {
				for (Directive directive : getAllDirectives()) {
					if (directive.getName().equals(temp.getDirective())) {
						for (String target : temp.getTargets()) {
							directives.put(target, directive);
						}
						break;
					}
				}
			}
		}
		return directives;
	}

	Object retrieveBean(Object beanContainer, String beanClassNameOrContextName)
			throws ClassNotFoundException, IllegalAccessException, IllegalArgumentException, InvocationTargetException {
		Object instance = null;
		if (beanContainer instanceof Map) {
			beanClassNameOrContextName = beanClassNameOrContextName.split("#")[1];
			instance = ((Map<?, ?>) beanContainer).get(beanClassNameOrContextName);
		} else if (Class.forName("org.springframework.context.ApplicationContext").isInstance(beanContainer)) {
			Class<?> targetClass = (beanContainer != null ? beanContainer instanceof Class? (Class<?>)beanContainer : beanContainer.getClass() : null);
			instance = Members.findOne(
				MethodCriteria.forEntireClassHierarchy().name(
					methodName -> methodName.matches("getBean")
				).and().returnType(
					returnType -> returnType == Object.class
				).and().parameterTypes(
					parameterTypes -> parameterTypes.length == 1
				).and().parameterType(
					(parameterTypes, idx) -> idx == 0 && parameterTypes[idx] == String.class
				),
				targetClass
			).invoke(beanContainer, beanClassNameOrContextName.split("#")[1]);
		}

		return instance;
	}

	Function<Config, Functions> createAsyncFunctionsForCollection() {
		return (config) -> Functions.ForCollection.Async.create(
			ByFieldOrByMethodPropertyAccessor,
			ByMethodOrByFieldPropertyAccessor,
			IterableObjectHelper,
			config.getIterableObject(),
			config.getLoopResult(),
			config.getThreadsNumberAsInteger()
		);
	}

	Function<Config, Functions> createAsyncFunctionsForCollectionWithSystemManagedThreads() {
		return (config) -> Functions.ForCollection.Async.create(
			ByFieldOrByMethodPropertyAccessor,
			ByMethodOrByFieldPropertyAccessor,
			IterableObjectHelper,
			config.getIterableObject(), config.getLoopResult()
		);
	}


	Function<Config, Functions> createFunctionsForCollection() {
		return (config) -> Functions.ForCollection.create(
			ByFieldOrByMethodPropertyAccessor,
			ByMethodOrByFieldPropertyAccessor,
			IterableObjectHelper,
			config.getIterableObject(), config.getLoopResult());
	}


	Function<Config, Functions> createAsyncFunctions() {
		return (config) -> Functions.Async.create(
			ByFieldOrByMethodPropertyAccessor,
			ByMethodOrByFieldPropertyAccessor,
			IterableObjectHelper,
			config.getThreadsNumberAsInteger());
	}


	java.util.function.Supplier<Functions> createAsyncFunctionsWithSystemManagedThreads() {
		return () -> Functions.Async.create(
			ByFieldOrByMethodPropertyAccessor,
			ByMethodOrByFieldPropertyAccessor,
			IterableObjectHelper
		);
	}


	java.util.function.Supplier<Functions> createFunctions() {
		return () -> Functions.create(
			ByFieldOrByMethodPropertyAccessor,
			ByMethodOrByFieldPropertyAccessor,
			IterableObjectHelper
		);
	}


	/**
	 * Creates an empty context, which this factory closes when it is closed.
	 *
	 * @return the new context
	 */
	public Context createContext() {
		Context context = Context.Simple.create();
		contextList.add(context);
		return context;
	}

	/**
	 * Creates a context that also implements the given interfaces, whose getters and setters read and write the values
	 * of the context: for example {@code setInputCollection(value)} stores the value with the key
	 * {@code inputCollection}, and {@code getInputCollection()} returns it; a getter can also start with {@code is}.
	 * The class of the context, which extends {@link Context.Simple}, is generated at the first call for the same
	 * interfaces. Unlike the context created by {@link #createContext()}, this one is not closed by this factory.
	 *
	 * @param <T> the type of the context
	 * @param interfaces the interfaces, whose methods are getters and setters
	 * @return the new context
	 */
	@SuppressWarnings("unchecked")
	public <T> T createContext(Class<?>... interfaces) {
		ClassFactory classFactory = componentSupplier.getClassFactory();
		String className =
			Factory.class.getPackage().getName() + "." +
			Virtual.class.getSimpleName().toLowerCase() + "." +
			String.join("", Stream.of(interfaces).map(interf -> interf.getSimpleName()).toArray(String[]::new)) + "Impl";
		List<java.lang.Class<?>> classes = new ArrayList<>(Arrays.asList(interfaces));
		classes.add(Context.Simple.class);
		Class<?> cls = classFactory.loadOrBuildAndDefine(
			LoadOrBuildAndDefineConfig.forUnitSourceGenerator(
				UnitSourceGenerator.create(Classes.retrievePackageName(className)).addClass(
					PojoSourceGenerator.create().setSetterMethodsBodyBuilder(
						(pSG, clSG, methodSG, method, options) -> {
							String paramName = Strings.lowerCaseFirstCharacter(method.getName().replaceFirst("set", ""));
							methodSG.addBodyCodeLine("put(\"" + paramName + "\", "+ paramName + ");");
						}
					).setGetterMethodsBodyBuilder(
						(pSG, clSG, methodSG, method, options) -> {
							String prefix = method.getName().startsWith("get")? "get" : "is";
							String paramName = Strings.lowerCaseFirstCharacter(method.getName().replaceFirst(prefix, ""));
							methodSG.addBodyCodeLine("return (" +
								(pSG.isUseFullyQualifiedClassNamesEnabled(options)?
									method.getReturnType().getName():
									method.getReturnType().getSimpleName()
								) +
							")get(\"" + paramName + "\");");
						}
					).setExtraElementsBuilder(
						(pSG, clSG, superClass, interfs, options) -> {
							FunctionSourceGenerator createSimmetricCloneMethod =
								FunctionSourceGenerator.create("createSymmetricClone")
								.addModifier(Modifier.PUBLIC).setReturnType(TypeDeclarationSourceGenerator.create(Context.class.getName()))
								.addBodyCodeLine(Classes.retrieveSimpleName(className)).addBodyCode("data = new")
								.addBodyCode(Classes.retrieveSimpleName(className)).addBodyCode("(container, executionDirectiveForGroupName, mutexManager);")
								.addBodyCodeLine("data.parent = this;")
								.addBodyCodeLine("return data;").addOuterCodeLine("@Override");
							clSG.addMethod(createSimmetricCloneMethod);
						}
					).setFieldsBuilder(
						null
					).generate(
						className,
						PojoSourceGenerator.BUILDING_METHODS_CREATION_ENABLED | PojoSourceGenerator.USE_OF_FULLY_QUALIFIED_CLASS_NAMES_ENABLED,
						classes.toArray(new java.lang.Class<?>[classes.size()])
					)
				)
			).useClassLoader(this.getClass().getClassLoader())
		).get(className);
		//Class<?> cls = classFactory.getOrBuild(codeGeneratorForContext.generate(className, Context.Simple.class, interfaces), this.getClass().getClassLoader());
		try {
			return (T)Members.findOne(
				MethodCriteria.withoutConsideringParentClasses().name(
					"create"::equals
				).and().parameterTypes(
					paramsType -> paramsType.length == 0
				),
				cls
			).invoke(null);
		} catch (Exception exc) {
			return Driver.throwException(exc);
		}
	}


	/**
	 * Builds the group of functions of a configuration, with its nested groups and its functions, and keeps it so as to
	 * close it when this factory is closed. The objects whose methods are named with {@code #} in the configuration
	 * ({@link Config#getMethod()}) are searched by name in the bean containers, in their order: a container can be a
	 * {@link Map}, whose keys are the names, or an {@code ApplicationContext} of Spring, whose {@code getBean(String)}
	 * method is called; any other container requires Spring in the class path.
	 *
	 * @param config the configuration
	 * @param beanContainers the bean containers
	 * @return the group
	 * @throws Throwable if a class or a method of the configuration cannot be found or bound to the group, or if an
	 * object cannot be created
	 */
	public Functions build(Config config, Object... beanContainers) throws Throwable {
		Functions functions = buildFunctions(config, beanContainers);
		functionList.add(functions);
		return functions;
	}

	private Functions buildFunctions(Config config, Object... beanContainers) throws Throwable {
		Functions functions = createMainFunctions(config);
		createChildren(config, functions, beanContainers);
		return functions;
	}

	private void createChildren(Config config, Functions functions, Object... beanContainers) throws Throwable {
		if (config.getFunctions() != null && config.getFunctions().length > 0) {
			for (Config innerConfig : config.getFunctions()) {
				Object instance = null;
				final AtomicReference<Class<?>> superClassWrapper = new AtomicReference<>(Object.class);
				final AtomicReference<String> methodNameWrapper = new AtomicReference<>();
				if (Strings.isNotEmpty(innerConfig.getMethod())) {
					String beanClassNameOrContextName = innerConfig.getMethod().split("::")[0];
					methodNameWrapper.set(innerConfig.getMethod().split("::")[1]);
					if ("new".equalsIgnoreCase(beanClassNameOrContextName.split("\\s+")[0])) {
						beanClassNameOrContextName = beanClassNameOrContextName.split("\\s+")[1];
						instance = Class.forName(beanClassNameOrContextName).getConstructor().newInstance();
					} else if (beanClassNameOrContextName.startsWith("#")) {
						for (Object beanContainer : beanContainers) {
							instance = retrieveBean(beanContainer, beanClassNameOrContextName);
							if (instance != null) {
								break;
							}
						}
					} else {
						instance = Class.forName(beanClassNameOrContextName);
					}
				} else if(Strings.isEmpty(innerConfig.getMethod())) {
					instance = buildFunctions(innerConfig, beanContainers);
					superClassWrapper.set(instance.getClass());
					methodNameWrapper.set(
						Strings.isNotEmpty(innerConfig.getMethod())?
							innerConfig.getMethod() : "executeOn");
				}
				Objects.requireNonNull(instance, "Object " + innerConfig.getMethod() + " not found");
				final String methodName = methodNameWrapper.get();
				Class<?> targetClass = (instance != null ? instance instanceof Class? (Class<?>)instance : instance.getClass() : null);
				Method mth = Optional.ofNullable(
					Members.findOne(
						MethodCriteria.byScanUpTo(c ->
							c.getName().equals(superClassWrapper.get().getName())
						).and().name(
							methodName::equals
						).and().parameterTypes((parameterTypes) ->
							parameterTypes.length == 1
						),
						targetClass
					)
				).orElse(
					Members.findOne(
						MethodCriteria.byScanUpTo(c ->
							c.getName().equals(superClassWrapper.get().getName())
						).and().name(
							methodName::equals
						).and().parameterTypes((parameterTypes) ->
							parameterTypes.length == 0
						),
						targetClass
					)
				);

				Object functionalInterface = componentSupplier.getFunctionalInterfaceFactory().getOrCreate(
					Objects.requireNonNull(
						mth, "Could not bind function " + instance.getClass().getName() + "::" + mth.getName() + " to any Wrapper"
					)
				);
				functions.add(
					CommandWrapper.create(
						functionalInterface, instance
					)
				);
			}
		}
	}

	private Functions createMainFunctions(Config config) {
		Functions functions = null;
		if (config.isAsync() && Strings.isNotEmpty(config.getIterableObject())) {
			functions =
				Optional.ofNullable(config.getThreadsNumberAsInteger()).map((threadsNumber) ->
					createAsyncFunctionsForCollection().apply(config)
				).orElseGet(() ->
					createAsyncFunctionsForCollectionWithSystemManagedThreads().apply(config)
				);
		} else if (Strings.isNotEmpty(config.getIterableObject())) {
			functions = createFunctionsForCollection().apply(config);
		} else if (config.isAsync()) {
			functions =
				Optional.ofNullable(config.getThreadsNumberAsInteger()).map((threadsNumber) ->
					createAsyncFunctions().apply(config)
				).orElseGet(() ->
					createAsyncFunctionsWithSystemManagedThreads().get()
				);
		} else {
			functions = createFunctions().get();
		}
		functions.setName(config.getName());
		functions.setOnException(getDirectives(config.getOnException()));
		return functions;
	}

	/**
	 * Closes the given groups of functions and stops keeping them.
	 *
	 * @param functions the groups
	 */
	public void close(Functions... functions) {
		for (Functions function : functions) {
			function.close();
			functionList.remove(function);
		}
	}

	/**
	 * Closes the given contexts and stops keeping them.
	 *
	 * @param contextes the contexts, which must implement {@link Context}
	 */
	public void close(Object... contextes) {
		for (Object context : contextes) {
			((Context)context).close();
			contextList.remove(context);
		}
	}

	@Override
	public void close() {
		if (functionList != null) {
			for (Functions function : functionList) {
				close(function);
			}
			functionList.clear();
			functionList = null;
		}
		if (contextList != null) {
			for (Context context : contextList) {
				close(context);
			}
			contextList.clear();
			contextList = null;
		}
	}
}