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

import static org.burningwave.core.assembler.StaticComponentContainer.Driver;
import static org.burningwave.core.assembler.StaticComponentContainer.Strings;

import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.burningwave.core.Component;
import org.burningwave.core.Strings;
import org.burningwave.core.assembler.ComponentSupplier;
import org.burningwave.core.io.PathHelper;
import org.burningwave.graph.Config.Constraint.Violation;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;


/**
 * The configuration of a graph of functions, usually read from a JSON file by {@link Config.Factory#build(String)}.
 * Each configuration is a function, that is a method ({@link #getMethod()}), or a group of functions, the
 * configurations returned by {@link #getFunctions()}: a group executes its functions one after another or in parallel
 * ({@link #isAsync()}), once or for each item of a collection or of an array ({@link #getIterableObject()}). For
 * example:
 * <pre>{@code
 * {
 *     "name": "main",
 *     "functions": [
 *         {
 *             "name": "loader",
 *             "method": "#service::loadPersons"
 *         },{
 *             "name": "personsUpdater",
 *             "async": true,
 *             "threadsNumber": "3",
 *             "iterableObject": "context[persons]",
 *             "loopResult": "context[results]",
 *             "functions": [
 *                 {
 *                     "name": "nameSetter",
 *                     "method": "#service::setNameOnPerson"
 *                 }
 *             ]
 *         }
 *     ]
 * }
 * }</pre>
 * The groups and the functions are built from the configuration by
 * {@link org.burningwave.graph.Factory#build(Config, Object...)}.
 */
public class Config implements Serializable {

	private static final long serialVersionUID = -1420680417555794733L;

	/**
	 * The name of this function or group.
	 */
	private String name;
	/**
	 * Whether this group is executed asynchronously.
	 */
	private boolean async;
	/**
	 * The number of threads of this group, or {@code auto}.
	 */
	private String threadsNumber;
	/**
	 * The directives that this group puts in the context when one of its functions throws an exception.
	 */
	private OnException[] onException;
	/**
	 * The path of the object over which this group iterates.
	 */
	private String iterableObject;
	/**
	 * The path where this group stores the results of its iterations.
	 */
	private String loopResult;
	/**
	 * The method executed by this function.
	 */
	private String method;
	/**
	 * The configuration of the group that contains this one.
	 */
	private Config parent;
	/**
	 * The configurations of the functions of this group.
	 */
	private Config[] functions;
	/**
	 * Returns the name of this function or group, which the directives use to target a group
	 * ({@link OnException#getTargets()}) and the log messages report.
	 *
	 * @return the name, or {@code null}
	 */
	public String getName() {
		return name;
	}
	/**
	 * Sets the name of this function or group, which is the {@code name} property in JSON.
	 *
	 * @param name the name
	 */
	public void setName(String name) {
		this.name = name;
	}
	/**
	 * Returns whether this group is executed asynchronously: a group that iterates over an object
	 * ({@link #getIterableObject()}) executes its iterations in parallel, and each iteration executes the functions one
	 * after another; any other group executes all its functions in parallel.
	 *
	 * @return {@code true} if the group is executed asynchronously
	 */
	public boolean isAsync() {
		return async;
	}
	/**
	 * Sets whether this group is executed asynchronously, which is the {@code async} property in JSON.
	 *
	 * @param async {@code true} to execute the group asynchronously
	 */
	public void setAsync(boolean async) {
		this.async = async;
	}
	/**
	 * Returns the number of threads that execute this group, if it is asynchronous: a number or {@code auto}. When
	 * {@link Config.Factory#build(String)} reads the configuration, it replaces {@code auto}, and a missing value, with
	 * a number computed for each asynchronous group that has functions: if the parent group is asynchronous and
	 * iterates over an object, the number of threads of the parent multiplied by the number of functions of this group,
	 * plus one; otherwise, for a group that iterates over an object, the number of available processors; otherwise the
	 * number of functions of this group.
	 *
	 * @return the number of threads, {@code auto} or {@code null}
	 */
	public String getThreadsNumber() {
		return threadsNumber;
	}
	/**
	 * Returns the number of threads that execute this group as an integer.
	 *
	 * @return the number of threads, or {@code null} if it is not set
	 * @throws NumberFormatException if it is not a number, for example {@code auto}
	 */
	public Integer getThreadsNumberAsInteger() {
		return Optional.ofNullable(threadsNumber).map((thNum) -> Integer.valueOf(thNum)).orElse(null);
	}
	/**
	 * Sets the number of threads that execute this group, which is the {@code threadsNumber} property in JSON: a number
	 * or {@code auto}. It can be set only for an asynchronous group.
	 *
	 * @param threadsNumber the number of threads or {@code auto}
	 */
	public void setThreadsNumber(String threadsNumber) {
		this.threadsNumber = threadsNumber;
	}

	/**
	 * Returns the directives that this group puts in the context when one of its functions throws an exception: each
	 * one stores a directive for the groups that it targets, see {@link ControllableContext}.
	 *
	 * @return the directives, or {@code null}
	 */
	public OnException[] getOnException() {
		return onException;
	}
	/**
	 * Sets the directives that this group puts in the context when one of its functions throws an exception, which is
	 * the {@code onException} property in JSON.
	 *
	 * @param onException the directives
	 */
	public void setOnException(OnException[] onException) {
		this.onException = onException;
	}
	/**
	 * Returns the path of the object over which this group iterates, executing its functions for each item: a
	 * collection or an array, read from the context of the execution. In the configuration, {@code context[persons]} is
	 * the value stored in the context with the key {@code persons}, and {@code context.currentIteratedObject} is the
	 * item of the current iteration of the parent group; {@link Config.Factory#build(String)} rewrites these paths into
	 * the ones that are read from the context, {@code container[persons]} and {@code currentIteratedObject}. A map can
	 * be set too: its items are the values of its entries.
	 *
	 * @return the path, or {@code null} if the group does not iterate
	 */
	public String getIterableObject() {
		return iterableObject;
	}
	/**
	 * Sets the path of the object over which this group iterates, which is the {@code iterableObject} property in JSON.
	 *
	 * @param iterableObject the path
	 */
	public void setIterableObject(String iterableObject) {
		this.iterableObject = iterableObject;
	}
	/**
	 * Returns the path where this group stores the results of its iterations: before the iterations, it stores there an
	 * array with an element for each item, and each iteration can set its element with
	 * {@link IterableObjectSupport#setCurrentIterationResult(Object)}. In the configuration, {@code context[results]}
	 * is the value stored in the context with the key {@code results}, and {@code context.currentIterationResult} is
	 * the result of the current iteration of the parent group; {@link Config.Factory#build(String)} rewrites these
	 * paths as it does for {@link #getIterableObject()}.
	 *
	 * @return the path, or {@code null} if the group does not store the results
	 */
	public String getLoopResult() {
		return loopResult;
	}
	/**
	 * Sets the path where this group stores the results of its iterations, which is the {@code loopResult} property in
	 * JSON. It can be set only together with the object over which the group iterates.
	 *
	 * @param loopResult the path
	 */
	public void setLoopResult(String loopResult) {
		this.loopResult = loopResult;
	}
	/**
	 * Returns the method executed by this function, in one of these forms:
	 * <ul>
	 * <li>{@code com.example.Service::method}, a static method of a class;</li>
	 * <li>{@code new com.example.Service::method}, a method of a new instance of the class, created with its public
	 * constructor without parameters;</li>
	 * <li>{@code #service::method}, a method of the object named {@code service} in the bean containers passed to
	 * {@link org.burningwave.graph.Factory#build(Config, Object...)}.</li>
	 * </ul>
	 * The method receives the context of the execution as its only parameter: a static method can also have no
	 * parameters.
	 *
	 * @return the method, or {@code null} for a group
	 */
	public String getMethod() {
		return method;
	}
	/**
	 * Sets the method executed by this function, which is the {@code method} property in JSON. A function with a method
	 * can be neither a group nor asynchronous.
	 *
	 * @param method the method
	 */
	public void setMethod(String method) {
		this.method = method;
	}
	/**
	 * Returns the configuration of the group that contains this one, set by {@link #setFunctions(Config[])} of that
	 * group.
	 *
	 * @return the parent, or {@code null} for the root
	 */
	public Config getParent() {
		return parent;
	}
	/**
	 * Returns the configurations of the functions of this group, in their order of execution.
	 *
	 * @return the functions, or {@code null} for a function
	 */
	public Config[] getFunctions() {
		return functions;
	}
	/**
	 * Sets the configurations of the functions of this group, which is the {@code functions} property in JSON, and
	 * makes this configuration their parent.
	 *
	 * @param functions the functions
	 */
	public void setFunctions(Config[] functions) {
		this.functions = functions;
		for (Config config : functions) {
			config.parent = this;
		}
	}

	/**
	 * A directive that a group puts in the context when one of its functions throws an exception, for the groups that
	 * it targets. The {@code onException} property in JSON is an array of these objects:
	 * <pre>{@code
	 * "onException": [
	 *     {
	 *         "directive": "STOP_PROCESSING",
	 *         "targets": ["main"]
	 *     }
	 * ]
	 * }</pre>
	 */
	public static class OnException implements Serializable  {
		private static final long serialVersionUID = -1638659620384801346L;

		/**
		 * The name of the directive.
		 */
		private String directive;
		/**
		 * The names of the groups that the directive targets.
		 */
		private String[] targets;
		/**
		 * Returns the name of the directive: {@code CONTINUE_PROCESSING}, {@code STOP_PROCESSING} or
		 * {@code STOP_ITERATION}, see {@link ControllableContext.Directive}.
		 *
		 * @return the name of the directive
		 */
		public String getDirective() {
			return directive;
		}
		/**
		 * Sets the name of the directive, which is the {@code directive} property in JSON.
		 *
		 * @param directive the name of the directive
		 */
		public void setDirective(String directive) {
			this.directive = directive;
		}
		/**
		 * Returns the names of the groups for which the directive is stored in the context.
		 *
		 * @return the names of the groups
		 */
		public String[] getTargets() {
			return targets;
		}
		/**
		 * Sets the names of the groups for which the directive is stored in the context, which is the {@code targets}
		 * property in JSON.
		 *
		 * @param targets the names of the groups
		 */
		public void setTargets(String[] targets) {
			this.targets = targets;
		}
	}

	/**
	 * Reads the configurations of the graphs from JSON files with an {@link ObjectMapper} of Jackson, prepares them and
	 * checks them.
	 */
	public static class Factory implements Component {
		private Config.Validator configValidator;
		private ObjectMapper objectMapper;
		private PathHelper pathHelper;

		private Factory(PathHelper pathHelper, Validator configValidator, ObjectMapper objectMapper) {
			this.configValidator = configValidator;
			this.pathHelper =  pathHelper;
			this.objectMapper = objectMapper;
		}


		/**
		 * Creates a factory.
		 *
		 * @param pathHelper the path helper, which finds the files in the class paths
		 * @param objectMapper the object mapper, which reads the JSON
		 * @return the new factory
		 */
		public static Factory create(PathHelper pathHelper, ObjectMapper objectMapper) {
			return new Factory(pathHelper, Validator.create(), objectMapper);
		}

		/**
		 * Creates a factory.
		 *
		 * @param stringHelper not used
		 * @param pathHelper the path helper, which finds the files in the class paths
		 * @param configValidator the validator of the configurations, a type of this package
		 * @param objectMapper the object mapper, which reads the JSON
		 * @return the new factory
		 * @deprecated the type of the validator is not public, so outside this package no validator can be passed: use
		 * {@link #create(PathHelper, ObjectMapper)}
		 */
		@Deprecated
		public static Factory create(Strings stringHelper, PathHelper pathHelper, Validator configValidator, ObjectMapper objectMapper) {
			return new Factory(pathHelper, configValidator, objectMapper);
		}

		/**
		 * Returns the factory of the component supplier of Burningwave Core ({@link ComponentSupplier#getInstance()}),
		 * creating it at the first call with the path helper of that supplier and a new {@link ObjectMapper}.
		 *
		 * @return the factory
		 */
		public static Factory getInstance() {
			ComponentSupplier componentSupplier = ComponentSupplier.getInstance();
			return componentSupplier.getOrCreate(Factory.class, () ->
				new Factory(
					componentSupplier.getPathHelper(),
					componentSupplier.getOrCreate(Validator.class, () ->
						Validator.create()
					),
					new ObjectMapper()
				)
			);
		}

		/**
		 * Reads a configuration from a JSON file, found among the resources of the class paths
		 * ({@link PathHelper#getAbsolutePathOfResource(String)}), and prepares it: for each group, it rewrites the
		 * paths of {@link Config#getIterableObject()} and {@link Config#getLoopResult()} and, if the group is
		 * asynchronous and has functions, it computes the number of threads when it is missing or {@code auto}, see
		 * {@link Config#getThreadsNumber()}. Then it checks that {@code threadsNumber} is set only in asynchronous
		 * groups, that {@code loopResult} is set only with {@code iterableObject}, and that a function with
		 * {@code method} has neither {@code functions} nor {@code async}: if a check fails, it throws a
		 * {@link java.lang.Exception}, which it does not declare, with a line for each failure in the message.
		 *
		 * @param fileName the name of the file, as a resource of the class paths
		 * @return the configuration
		 * @throws JsonParseException if the file does not contain valid JSON
		 * @throws JsonMappingException if the JSON does not have the structure of a configuration
		 * @throws IOException if the file cannot be read
		 */
		public Config build(String fileName) throws JsonParseException, JsonMappingException, IOException {
			Config config = objectMapper.readValue(
				Files.readAllBytes(Paths.get(pathHelper.getAbsolutePathOfResource(fileName))),
				Config.class
			);
			adjustFields(config);
			List<Constraint.Violation> violations = configValidator.validate(config);
			if (!violations.isEmpty()) {
				StringBuffer messages = new StringBuffer();
				violations.forEach(violation ->
					messages.append(violation.getMessage() + "\n")
				);
				Driver.throwException(messages.toString());
			}
			return config;
		}

		void adjustFields(Config config) {
			if (Strings.isNotEmpty(config.getIterableObject())) {
				if (config.getIterableObject().contains("currentIteratedObject")) {
					config.setIterableObject(config.getIterableObject().replace("context.", ""));
				}
				if (config.getIterableObject().contains("context[")) {
					config.setIterableObject(config.getIterableObject().replace("context[", "container["));
				}
			}
			if (Strings.isNotEmpty(config.getLoopResult())) {
				if (config.getLoopResult().contains("currentIterationResult")) {
					config.setLoopResult(config.getLoopResult().replace("context.", ""));
				}
				if (config.getLoopResult().contains("context[")) {
					config.setLoopResult(config.getLoopResult().replace("context[", "container["));
				}
			}
			if (config.isAsync() && config.getFunctions() != null && isThreadNumberAutoSet(config)) {
				config.setThreadsNumber(
					Integer.toString(computeThreadsNumber(config))
				);
			}
			if (config.getFunctions() != null) {
				Stream.of(config.getFunctions()).forEach(conf -> {
					adjustFields(conf);
				});
			}
		}

		private Integer computeThreadsNumber(Config config) {
			Config parent = config.getParent();
			if (parent != null && parent.isAsync() && Strings.isNotEmpty(parent.getIterableObject())) {
				return (parent.getThreadsNumberAsInteger() * config.getFunctions().length) + 1;
			}
			if (config.isAsync() && Strings.isNotEmpty(config.getIterableObject()) && isThreadNumberAutoSet(config)) {
				return Runtime.getRuntime().availableProcessors();
			}
			return config.getFunctions().length;
		}

		private boolean isThreadNumberAutoSet(Config config) {
			return Strings.isEmpty(config.getThreadsNumber()) || "auto".equalsIgnoreCase(config.getThreadsNumber());
		}
	}

	static class Validator implements Component {
		private Validator() {
		}

		static Validator create() {
			return new Validator();
		}

		public List<Violation> validate(Config config){
			List<Constraint.Violation> constraintViolations = (check(config));
			if (config.getFunctions() != null && config.getFunctions().length > 0) {
				Stream.of(config.getFunctions()).forEach(confChild ->
					constraintViolations.addAll(validate(confChild))
				);
			}
			return constraintViolations;
		}

		private List<Violation> check(Config config) {
			List<Constraint.Violation> constraintViolations = new ArrayList<>();
			if (!config.isAsync() && Strings.isNotEmpty(config.getThreadsNumber())) {
				constraintViolations.add(
					Violation.create("\"threadsNumber\" property must be null when \"async\" property is false (" + config.getName() + ")")
				);
			}
			if (Strings.isEmpty(config.getIterableObject()) && Strings.isNotEmpty(config.getLoopResult())) {
				constraintViolations.add(
					Violation.create("\"iterableObject\" property must be valorized when \"loopResult\" property is valorized (" + config.getName() + ")")
				);
			}
			if (Strings.isNotEmpty(config.getMethod()) && config.getFunctions() != null) {
				constraintViolations.add(
					Violation.create("\"functions\" array property must be null when \"method\" property is valorized (" + config.getName() + ")")
				);
			}
			if (Strings.isNotEmpty(config.getMethod()) && config.isAsync()) {
				constraintViolations.add(
					Violation.create("\"async\" property must be false or null when \"method\" property is valorized (" + config.getName() + ")")
				);
			}
			return constraintViolations;
		}

	}

	static class Constraint {

		static class Violation {
			private String message;

			private Violation(String message) {
				this.message = message;
			}

			static Violation create(String message) {
				return new Violation(message);
			}

			public String getMessage() {
				return message;
			}
		}

	}
}