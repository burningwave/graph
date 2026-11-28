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
import static org.burningwave.core.assembler.StaticComponentContainer.ManagedLoggerRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import org.burningwave.core.Component;
import org.burningwave.core.classes.FieldAccessor;
import org.burningwave.core.extension.CommandWrapper;
import org.burningwave.core.extension.Group;
import org.burningwave.core.iterable.IterableObjectHelper;
import org.burningwave.graph.ControllableContext.Directive;


/**
 * A group of functions, built from a configuration by {@link Factory#build(Config, Object...)}: each function wraps a
 * method or a nested group ({@link CommandWrapper}). This class executes the functions one after another on the same
 * context; {@link Functions.Async} executes them in parallel, {@link Functions.ForCollection} executes them for each
 * item of an object, and {@link Functions.ForCollection.Async} executes those iterations in parallel.
 */
public class Functions extends Group<CommandWrapper<?, ?, Context, Context>> {
	/**
	 * The directives that this group stores in the context when one of its functions throws an exception, for the name
	 * of the group that they target.
	 */
	protected Map<String, Directive> onException;

	Functions() {
		super();
		onException = new LinkedHashMap<>();
	}

	void setOnException(Map<String, Directive> onException) {
		this.onException = onException;
	}

	static Functions create(
		FieldAccessor byFieldOrByMethodPropertyAccessor,
		FieldAccessor byMethodOrByFieldPropertyAccessor,
		IterableObjectHelper iterableObjectHelper
	) {
		return new Functions();
	}

	static Context.Abst castContext (Context context) {
		return ((Context.Abst)context);
	}


	/**
	 * Executes the functions of this group one after another, each one on the context returned by the previous one: a
	 * function whose method returns a value passes that value to the next function instead of the context, so such a
	 * method should return the context that it receives. If a function throws an exception, this group logs it, stores
	 * in the context its directives for exceptions ({@link Config#getOnException()}) and goes on. After each function,
	 * if the context holds the directive {@link ControllableContext.Directive.Functions#STOP_PROCESSING} for this
	 * group, the group removes it and stops.
	 *
	 * @param object the context of the execution, a {@link Context}
	 */
	public void executeOn(Object object) {
		Context context = (Context)object;
		ManagedLoggerRepository.logDebug(getClass()::getName, "Start executing functions group {}", getName());
		for (CommandWrapper<?, ?, Context, Context> functionWrapper : elements) {
			try {
				context = functionWrapper.executeOn(context);
			} catch (Throwable exc) {
				ManagedLoggerRepository.logError(getClass()::getName, "Exception occurred", exc);
				castContext(context).putAllDirectives(onException);
			}
			if (context.containsOneOf(getName(), Directive.Functions.STOP_PROCESSING)) {
				context.removeDirective(getName(), Directive.Functions.STOP_PROCESSING);
				ManagedLoggerRepository.logDebug(getClass()::getName, "Stopping processing functions group {}", Optional.ofNullable(getName()).orElse(""));
				break;
			}
		}
		ManagedLoggerRepository.logDebug(getClass()::getName, "End executing functions group {}", getName());
	}

	/**
	 * Returns the handler of the exceptions of the functions executed asynchronously: it logs the cause of the
	 * exception and stores in the context the directives of this group for exceptions.
	 *
	 * @param context the context of the execution
	 * @return the handler, which returns {@code null}
	 */
	protected Function<Throwable, Void> getExceptionHandlingFunction(Context context) {
		return (exc) -> {
			Optional.ofNullable(exc).ifPresent((exception) -> {
				logError("Exception occurred", exception.getCause());
				Optional.ofNullable(onException).ifPresent((onExc) ->
					castContext(context).putAllDirectives(onExc)
				);
			});
			return null;
		};
	}


	/**
	 * A group that executes all its functions in parallel on the same context, with its executor or, without it, with
	 * the common pool of {@link java.util.concurrent.ForkJoinPool}, and waits for their end. After starting each
	 * function, if the context holds the directive {@link ControllableContext.Directive.Functions#STOP_PROCESSING} for
	 * this group, the group removes it and does not start the next functions. The values returned by the functions are
	 * ignored, and their exceptions are handled by {@link #getExceptionHandlingFunction(Context)}.
	 */
	public static class Async extends Functions {
		/**
		 * The executor of the functions, or {@code null} for the common pool.
		 */
		protected ExecutorService executor;

		private Async(
			FieldAccessor byFieldOrByMethodPropertyAccessor,
			FieldAccessor byMethodOrByFieldPropertyAccessor,
			IterableObjectHelper iterableObjectHelper, ExecutorService executor
		) {
			super();
			this.executor = executor;
		}

		/**
		 * Creates a group that executes its functions with the common pool of
		 * {@link java.util.concurrent.ForkJoinPool}.
		 *
		 * @param byFieldOrByMethodPropertyAccessor not used
		 * @param byMethodOrByFieldPropertyAccessor not used
		 * @param iterableObjectHelper not used
		 * @return the new group
		 */
		public static Functions.Async create(
			FieldAccessor byFieldOrByMethodPropertyAccessor,
			FieldAccessor byMethodOrByFieldPropertyAccessor,
			IterableObjectHelper iterableObjectHelper
		) {
			return new Async(byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, null);
		}

		/**
		 * Creates a group that executes its functions with the given executor, which is shut down when the group is
		 * closed.
		 *
		 * @param byFieldOrByMethodPropertyAccessor not used
		 * @param byMethodOrByFieldPropertyAccessor not used
		 * @param iterableObjectHelper not used
		 * @param executor the executor, or {@code null} for the common pool
		 * @return the new group
		 */
		public static Functions.Async create(
				FieldAccessor byFieldOrByMethodPropertyAccessor,
				FieldAccessor byMethodOrByFieldPropertyAccessor,
				IterableObjectHelper iterableObjectHelper,
				ExecutorService executor) {
			return new Async(byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, executor);
		}

		/**
		 * Creates a group that executes its functions with a new pool of a fixed number of threads, which is shut down
		 * when the group is closed.
		 *
		 * @param byFieldOrByMethodPropertyAccessor not used
		 * @param byMethodOrByFieldPropertyAccessor not used
		 * @param iterableObjectHelper not used
		 * @param threadsNumber the number of threads
		 * @return the new group
		 */
		public static Functions.Async create(
				FieldAccessor byFieldOrByMethodPropertyAccessor,
				FieldAccessor byMethodOrByFieldPropertyAccessor,
				IterableObjectHelper iterableObjectHelper,
				int threadsNumber) {
			return new Async(byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, Executors.newFixedThreadPool(threadsNumber));
		}

		@Override
		public void executeOn(Object object) {
			Context context = (Context)object;
			logDebug("Start executing functions group {}", getName());
			List<CompletableFuture<?>> completableFutureList = new CopyOnWriteArrayList<>();
			elements.stream().filter(functionWrapper -> {
				Runnable runnableFunction = () -> functionWrapper.executeOn(context);
				CompletableFuture<?> completableFuture = (executor != null ?
					CompletableFuture.runAsync(runnableFunction, executor):
					CompletableFuture.runAsync(runnableFunction)
				).exceptionally(getExceptionHandlingFunction(context));
				completableFutureList.add(completableFuture);
				completableFuture.thenAcceptAsync(obj -> completableFutureList.remove(completableFuture));
				return context.containsOneOf(getName(), Directive.Functions.STOP_PROCESSING);
			}).findFirst().ifPresent(functionWrapper -> {
				context.removeDirective(getName(), Directive.Functions.STOP_PROCESSING);
				logDebug("Stopping processing functions group {}", Optional.ofNullable(getName()).orElse(""));
			});
			CompletableFuture.allOf(
				completableFutureList.stream().toArray(CompletableFuture<?>[]::new)
			).join();
			completableFutureList.clear();
			logDebug("End executing functions group {}", getName());
		}

		@Override
		public void close() {
			if (executor != null && !executor.isShutdown()) {
				executor.shutdownNow().clear();
				executor = null;
			}
			super.close();
		}
	}

	/**
	 * A group that iterates over an object of the context, a collection or an array, and executes its functions one
	 * after another for each item, on a clone of the context ({@link Context#createSymmetricClone()}) that holds the
	 * item, its index and its result ({@link IterableObjectSupport}). If the group stores the results
	 * ({@link Config#getLoopResult()}), it first stores in the context an array with an element for each item. After
	 * each function, the directive {@link ControllableContext.Directive.Functions#STOP_PROCESSING} for this group stops
	 * the functions of the current item; after each item, the directive
	 * {@link ControllableContext.Directive.Functions.ForCollection#STOP_ITERATION} stops the iteration. If a function
	 * throws an exception, this group logs it, stores in the context its directives for exceptions
	 * ({@link Config#getOnException()}) and goes on with the next item, without executing the next functions of the
	 * current one.
	 *
	 * @param <T> the type of the items
	 */
	public static class ForCollection<T> extends Functions {

		/**
		 * The operations that read the object over which the group iterates and prepare the context of each iteration.
		 */
		protected AlgorithmsSupplier algorithmsSupplier;

		private ForCollection(AlgorithmsSupplier algorithmsSupplier) {
			super();
			this.algorithmsSupplier = algorithmsSupplier;
		}

		/**
		 * Creates a group that uses the given operations.
		 *
		 * @param <T> the type of the items
		 * @param byFieldOrByMethodPropertyAccessor not used
		 * @param byMethodOrByFieldPropertyAccessor not used
		 * @param iterableObjectHelper not used
		 * @param algorithmsSupplier the operations
		 * @return the new group
		 */
		protected static <T> Functions.ForCollection<T> create(
				FieldAccessor byFieldOrByMethodPropertyAccessor,
				FieldAccessor byMethodOrByFieldPropertyAccessor,
				IterableObjectHelper iterableObjectHelper,
				AlgorithmsSupplier algorithmsSupplier) {
			return new Functions.ForCollection<>(algorithmsSupplier);
		}

		/**
		 * Creates a group that iterates over the object at a path of the context.
		 *
		 * @param <T> the type of the items
		 * @param byFieldOrByMethodPropertyAccessor not used
		 * @param byMethodOrByFieldPropertyAccessor the accessor that reads and writes the values at the paths of the
		 * context
		 * @param iterableObjectHelper the helper that iterates over the object and counts its items
		 * @param iterableObjectContextKey the path of the object, in the form read from the context, for example
		 * {@code container[persons]} (see {@link Config#getIterableObject()})
		 * @param loopResultContextKey the path where the group stores the results, or {@code null}
		 * @return the new group
		 */
		public static <T> Functions.ForCollection<T> create(
				FieldAccessor byFieldOrByMethodPropertyAccessor,
				FieldAccessor byMethodOrByFieldPropertyAccessor,
				IterableObjectHelper iterableObjectHelper,
				String iterableObjectContextKey,
				String loopResultContextKey) {
			return create(
					byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper,
					AlgorithmsSupplier.create(byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, iterableObjectContextKey, loopResultContextKey)
			);
		}


		@Override
		@SuppressWarnings("unchecked")
		public void executeOn(Object object) {
			Context context = (Context)object;
			logDebug("Start executing functions group {}", getName());
			algorithmsSupplier.preLoopOperationsRetriever.accept(context);
			AtomicInteger counter = new AtomicInteger(0);
			algorithmsSupplier.iterableObjectStreamRetriever.apply(context).filter(item -> {
				final int idx = counter.getAndIncrement();
				try {
					executeOnItem(context, (T) item, idx);
				} catch (Throwable exc) {
					logError("Exception occurred", exc);
					castContext(context).putAllDirectives(onException);
				}
				return context.containsOneOf(getName(), Directive.Functions.ForCollection.STOP_ITERATION);
			}).findFirst().ifPresent(functionWrapper -> {
				context.removeDirective(getName(), Directive.Functions.ForCollection.STOP_ITERATION);
				logDebug("Stopping iteration of functions group {}", Optional.ofNullable(getName()).orElse(""));
			});
			algorithmsSupplier.postLoopOperationsRetriever.accept(context);
			logDebug("End executing functions group {}", getName());
		}


		void executeOnItem(Context context, T item, int idx) {
			//Clone context
			Context clonedContext = algorithmsSupplier.putIteratedObjectInContextRetriever.apply(new Object[]{context, item, idx});
			elements.stream().filter(functionWrapper -> {
				functionWrapper.executeOn(clonedContext);
				return clonedContext.containsOneOf(getName(), Directive.Functions.STOP_PROCESSING);
			}).findFirst().ifPresent(functionWrapper -> {
				clonedContext.removeDirective(getName(), Directive.Functions.STOP_PROCESSING);
				logDebug("Stopping processing functions group {}", Optional.ofNullable(getName()).orElse(""));
			});
			try {
				clonedContext.close();
			} catch (Exception exc) {
				Driver.throwException(exc);
			}
		}

		@Override
		public void close() {
			algorithmsSupplier.close();
			algorithmsSupplier = null;
			super.close();
		}

		private static class AlgorithmsSupplier implements Component {
			@SuppressWarnings("unused")
			FieldAccessor byFieldOrByMethodPropertyAccessor;
			FieldAccessor byMethodOrByFieldPropertyAccessor;
			IterableObjectHelper iterableObjectHelper;
			String iterableObjectContextKey;
			String loopResultContextKey;

			//preLoopOperations
			Consumer<Context> preLoopOperationsRetriever = context -> {
				Optional.ofNullable(loopResultContextKey).ifPresent((oCDk) -> {
					Object[] resultsContainer =
						new Object[(int)iterableObjectHelper.getSize(retrieve(context, iterableObjectContextKey))];
					byMethodOrByFieldPropertyAccessor.set(context, oCDk, resultsContainer);
				});
			};

			// retrieveIterableObjectStream
			Function<Context, Stream<?>> iterableObjectStreamRetriever = context ->
				iterableObjectHelper.retrieveStream(retrieve(context, iterableObjectContextKey));

			// putIteratedObjectInContext
			Function<Object[], Context> putIteratedObjectInContextRetriever = (objects) -> {
				Context context = (Context)objects[0];
				Context clonedContext = context.createSymmetricClone();
				Object iterableObject = retrieve(context, iterableObjectContextKey);
				castContext(clonedContext).setCurrentIterationObjects(
					iterableObject,
					Optional.ofNullable(loopResultContextKey).map((oCDk) ->
						(Object[])retrieve(context, oCDk)
					).orElse(null),
					!(iterableObject instanceof Map)? objects[1] : ((Map.Entry<?,?>)objects[1]).getValue(),
					(Integer)objects[2],
					!(iterableObject instanceof Map)? (Integer)objects[2] : ((Map.Entry<?,?>)objects[1]).getKey()
				);
				return clonedContext;
			};

			// postLoopOperations
			Consumer<Context> postLoopOperationsRetriever = context -> {

			};


			private AlgorithmsSupplier(
				FieldAccessor byFieldOrByMethodPropertyAccessor,
				FieldAccessor byMethodOrByFieldPropertyAccessor,
				IterableObjectHelper iterableObjectHelper,
				String iterableObjectContextKey,
				String loopResultContextKey) {
				this.byFieldOrByMethodPropertyAccessor=byFieldOrByMethodPropertyAccessor;
				this.byMethodOrByFieldPropertyAccessor=byMethodOrByFieldPropertyAccessor;
				this.iterableObjectHelper = iterableObjectHelper;
				this.iterableObjectContextKey = iterableObjectContextKey;
				this.loopResultContextKey = loopResultContextKey;
			}

			static AlgorithmsSupplier create(
				FieldAccessor byFieldOrByMethodPropertyAccessor,
				FieldAccessor byMethodOrByFieldPropertyAccessor,
				IterableObjectHelper iterableObjectHelper,
				String iterableObjectContextKey,
				String loopResultContextKey) {
				return new AlgorithmsSupplier(byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, iterableObjectContextKey, loopResultContextKey);
			}

			Object retrieve(Context context, String propertyPath) {
				return byMethodOrByFieldPropertyAccessor.get(context, propertyPath);
			}

			@Override
			public void close() {
				this.byFieldOrByMethodPropertyAccessor = null;
				this.byMethodOrByFieldPropertyAccessor = null;
				this.iterableObjectHelper = null;
				this.iterableObjectContextKey = null;
				this.loopResultContextKey = null;
			}
		}

		/**
		 * A group that iterates over an object of the context as {@link Functions.ForCollection} does, but executes the
		 * iterations in parallel, with its executor or, without it, with the common pool of
		 * {@link java.util.concurrent.ForkJoinPool}, and waits for their end. The directive
		 * {@link ControllableContext.Directive.Functions.ForCollection#STOP_ITERATION} is checked after starting each
		 * iteration, and the exceptions of the iterations are handled by
		 * {@link #getExceptionHandlingFunction(Context)}.
		 *
		 * @param <T> the type of the items
		 */
		public static class Async<T> extends Functions.ForCollection<T> {
			/**
			 * The executor of the iterations, or {@code null} for the common pool.
			 */
			protected ExecutorService executor;

			private Async(
					AlgorithmsSupplier algorithmsSupplier,
					ExecutorService executor) {
				super(algorithmsSupplier);
				this.executor = executor;
			}

			/**
			 * Creates a group that uses the given operations and executor.
			 *
			 * @param <T> the type of the items
			 * @param algorithmsSupplier the operations
			 * @param executor the executor, or {@code null} for the common pool
			 * @return the new group
			 */
			protected static <T> ForCollection.Async<T> create(
					AlgorithmsSupplier algorithmsSupplier,
					ExecutorService executor) {
				return new ForCollection.Async<>(algorithmsSupplier, executor);
			}

			/**
			 * Creates a group that iterates over the object at a path of the context with the given executor, which is
			 * shut down when the group is closed.
			 *
			 * @param <T> the type of the items
			 * @param byFieldOrByMethodPropertyAccessor not used
			 * @param byMethodOrByFieldPropertyAccessor the accessor that reads and writes the values at the paths of
			 * the context
			 * @param iterableObjectHelper the helper that iterates over the object and counts its items
			 * @param iterableObjectContextKey the path of the object, in the form read from the context (see
			 * {@link Config#getIterableObject()})
			 * @param loopResultContextKey the path where the group stores the results, or {@code null}
			 * @param executor the executor, or {@code null} for the common pool
			 * @return the new group
			 */
			public static <T> ForCollection.Async<T> create(
					FieldAccessor byFieldOrByMethodPropertyAccessor,
					FieldAccessor byMethodOrByFieldPropertyAccessor,
					IterableObjectHelper iterableObjectHelper,
					String iterableObjectContextKey,
					String loopResultContextKey,
					ExecutorService executor) {
				return create(
					AlgorithmsSupplier.create(
						byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, iterableObjectContextKey, loopResultContextKey
					)
					,executor
				);
			}

			/**
			 * Creates a group that iterates over the object at a path of the context with the common pool of
			 * {@link java.util.concurrent.ForkJoinPool}.
			 *
			 * @param <T> the type of the items
			 * @param byFieldOrByMethodPropertyAccessor not used
			 * @param byMethodOrByFieldPropertyAccessor the accessor that reads and writes the values at the paths of
			 * the context
			 * @param iterableObjectHelper the helper that iterates over the object and counts its items
			 * @param collectionContextKey the path of the object, in the form read from the context (see
			 * {@link Config#getIterableObject()})
			 * @param loopResultContextKey the path where the group stores the results, or {@code null}
			 * @return the new group
			 */
			public static <T> ForCollection.Async<T> create(
					FieldAccessor byFieldOrByMethodPropertyAccessor,
					FieldAccessor byMethodOrByFieldPropertyAccessor,
					IterableObjectHelper iterableObjectHelper,
					String collectionContextKey,
					String loopResultContextKey) {
				return create(byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, collectionContextKey, loopResultContextKey, (ExecutorService)null);
			}

			/**
			 * Creates a group that iterates over the object at a path of the context with a new pool of a fixed number
			 * of threads, which is shut down when the group is closed.
			 *
			 * @param <T> the type of the items
			 * @param byFieldOrByMethodPropertyAccessor not used
			 * @param byMethodOrByFieldPropertyAccessor the accessor that reads and writes the values at the paths of
			 * the context
			 * @param iterableObjectHelper the helper that iterates over the object and counts its items
			 * @param collectionContextKey the path of the object, in the form read from the context (see
			 * {@link Config#getIterableObject()})
			 * @param loopResultContextKey the path where the group stores the results, or {@code null}
			 * @param threadsNumber the number of threads
			 * @return the new group
			 */
			public static <T> ForCollection.Async<T> create(
					FieldAccessor byFieldOrByMethodPropertyAccessor,
					FieldAccessor byMethodOrByFieldPropertyAccessor,
					IterableObjectHelper iterableObjectHelper,
					String collectionContextKey,
					String loopResultContextKey,
					Integer threadsNumber) {
				return create(byFieldOrByMethodPropertyAccessor, byMethodOrByFieldPropertyAccessor, iterableObjectHelper, collectionContextKey, loopResultContextKey, Executors.newFixedThreadPool(threadsNumber));
			}


			@Override
			@SuppressWarnings("unchecked")
			public void executeOn(Object object) {
				Context context = (Context)object;
				logDebug("Start executing functions group {}", getName());
				List<CompletableFuture<?>> completableFutureList = new CopyOnWriteArrayList<>();
				algorithmsSupplier.preLoopOperationsRetriever.accept(context);
				AtomicInteger counter = new AtomicInteger(0);
				algorithmsSupplier.iterableObjectStreamRetriever.apply(context).filter(item -> {
					final int idx = counter.getAndIncrement();
					Runnable executeOnItemFunction = () -> executeOnItem(context, (T) item, idx);
					CompletableFuture<?> completableFuture = (executor != null ?
						CompletableFuture.runAsync(executeOnItemFunction, executor):
						CompletableFuture.runAsync(executeOnItemFunction)
					).exceptionally(getExceptionHandlingFunction(context));
					completableFutureList.add(completableFuture);
					completableFuture.thenAcceptAsync(function -> completableFutureList.remove(completableFuture));
					return context.containsOneOf(getName(), Directive.Functions.ForCollection.STOP_ITERATION);
				}).findFirst().ifPresent(functionWrapper -> {
					context.removeDirective(getName(), Directive.Functions.ForCollection.STOP_ITERATION);
					logDebug("Stopping iteration of functions group {}", Optional.ofNullable(getName()).orElse(""));
				});
				algorithmsSupplier.postLoopOperationsRetriever.accept(context);
				CompletableFuture.allOf(
					completableFutureList.stream().toArray(CompletableFuture<?>[]::new)
				).join();
				completableFutureList.clear();
				logDebug("End executing functions group {}", getName());
			}

			@Override
			public void close() {
				if (executor != null && !executor.isShutdown()) {
					executor.shutdownNow().clear();
					executor = null;
				}
				super.close();
			}
		}
	}


	@Override
	public void close() {
		if (elements != null) {
			for (CommandWrapper<?, ?, Context, Context> functionWrapper : elements) {
				if (functionWrapper.getTarget() instanceof Functions) {
					((Functions)functionWrapper.getTarget()).close();
				}
				functionWrapper.close();
			}
		}
		if (onException != null) {
			onException.clear();
			onException = null;
		}
		super.close();
	}
}