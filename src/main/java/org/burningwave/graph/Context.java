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

import java.io.Serializable;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.burningwave.core.Cleanable;
import org.burningwave.core.Component;
import org.burningwave.core.extension.concurrent.Mutex;


/**
 * The context of the execution of a graph of functions: a container of values, safe for concurrent use, that the
 * functions share through keys. It also holds the directives that control the execution of the groups
 * ({@link ControllableContext}) and the state of the current iteration of a group that iterates over an object
 * ({@link IterableObjectSupport}), and it lets a function wait for the changes of the values
 * ({@link ListenableContext}). A context is created by {@link Factory#createContext()} or, with getters and setters for
 * its values, by {@link Factory#createContext(Class...)}.
 */
@SuppressWarnings("unchecked")
public interface Context extends
	Component,
	IterableObjectSupport,
	ControllableContext,
	ListenableContext,
	Cleanable,
	Serializable {

	/**
	 * The changes of the values of a context that a thread can wait for: {@link #PUT}, the storing of a value, and
	 * {@code REMOVE}, the removal of a key.
	 */
	static enum Operation {
		/**
		 * The storing of a value with a key.
		 */
		PUT,
		/**
		 * The removal of a key.
		 */
		REMOVE
	}

	/**
	 * Returns the value stored with a key.
	 *
	 * @param <T> the type of the value
	 * @param key the key
	 * @return the value, or {@code null} if there is none or if the context is closed
	 */
	public <T> T get(Object key);

	/**
	 * Removes the values stored with the given keys or, if no key is given, all the values, and notifies the threads
	 * that wait for the removal
	 * ({@link ListenableContext#waitForRemove(Object, java.util.function.Predicate, int...)}).
	 *
	 * @param keys the keys, or none to remove all the values
	 * @return this context
	 */
	public Context removeAll(Object... keys);

	/**
	 * Stores a value with a key and notifies the threads that wait for it
	 * ({@link ListenableContext#waitForPut(Object, java.util.function.Predicate, int...)}). A {@code null} value
	 * removes the key, and also notifies the threads that wait for the removal
	 * ({@link ListenableContext#waitForRemove(Object, java.util.function.Predicate, int...)}).
	 *
	 * @param <K> the type of the key
	 * @param <V> the type of the value
	 * @param key the key
	 * @param value the value
	 * @return this context
	 */
	public <K, V> Context put(K key, V value);

	/**
	 * Stores all the entries of a map, as {@link #put(Object, Object)} does.
	 *
	 * @param inputContainer the map
	 * @return this context
	 */
	public Context putAll(Map<?, ?> inputContainer);

	/**
	 * Stores all the values and all the directives of another context.
	 *
	 * @param input the other context, which must extend {@link Context.Abst}
	 * @return this context
	 */
	public Context putAll(Context input);

	@Override
	public void close();

	/**
	 * Creates a context that shares the values, the directives and the waiting threads of this one, but has its own
	 * state of the iteration: a group that iterates over an object executes each iteration on a clone of its context.
	 * Closing the clone has no effect.
	 *
	 * @return the clone
	 */
	public Context createSymmetricClone();

	/**
	 * The state of an iteration of a group that iterates over an object, which the context of the iteration holds and
	 * exposes through {@link IterableObjectSupport}.
	 *
	 * @param <T> the type of the object over which the group iterates
	 */
	static class IterationContext<T> implements Serializable {

		private static final long serialVersionUID = 9013466754089134552L;

		/**
		 * The object over which the group iterates.
		 */
		private T iterableObject;
		/**
		 * The results of the iterations, or {@code null}.
		 */
		private Object[] loopResult;
		/**
		 * The item of the current iteration.
		 */
		private Object currentIteratedObject;
		/**
		 * The index of the current iteration.
		 */
		private Integer index;
		/**
		 * The key of the current item: its index or, for a map, the key of the entry.
		 */
		private Object currentIteratedObjectKey;

		private IterationContext(T iterableObject, Object[] loopResult, Object input, Integer index, Object key){
			this.iterableObject = iterableObject;
			this.currentIteratedObject = input;
			this.index = index;
			this.loopResult = loopResult;
			this.currentIteratedObjectKey = key;
		}

		static <T> IterationContext<T> create(T iterableObject, Object[] loopResult, Object input, Integer index, Object key) {
			return new IterationContext<>(iterableObject, loopResult, input, index, key);
		}

		Object getCurrentIteratedObject() {
			return currentIteratedObject;
		}
		void setCurrentIteratedObject(Object input) {
			this.currentIteratedObject = input;
		}

		Object getCurrentIterationResult() {
			return loopResult[index];
		}
		void setCurrentIterationResult(Object output) {
			this.loopResult[index] = output;
		}
		T getIterableObject() {
			return iterableObject;
		}
		void setIterableObject(T iterableObject) {
			this.iterableObject = iterableObject;
		}
		Object[] getLoopResult() {
			return loopResult;
		}
		void setLoopResult(Object[] loopResult) {
			this.loopResult = loopResult;
		}

		void setIndex(Integer index) {
			this.index = index;
		}
		Integer getIndex() {
			return this.index;
		}


		<K> K getKey() {
			return (K)currentIteratedObjectKey;
		}

		void setKey(Object key) {
			this.currentIteratedObjectKey = key;
		}
	}


	/**
	 * The base implementation of a context, which stores the values in a {@link ConcurrentHashMap}.
	 */
	static abstract class Abst implements Context {
		private static final long serialVersionUID = 8260204603417876527L;

		/**
		 * The values of the context.
		 */
		protected Map<Object, Object> container;
		/**
		 * The directives of the context, for the name of the group that they target.
		 */
		protected Map<String, Directive> executionDirectiveForGroupName;
		/**
		 * The state of the current iteration, or {@code null}.
		 */
		protected IterationContext<Object> iterationContext;
		/**
		 * The manager of the threads that wait for the changes of the values.
		 */
		protected Mutex.Manager.ForMap<Operation, Object, Object> mutexManager;

		Abst() {
			container = new ConcurrentHashMap<Object, Object>() {
				private static final long serialVersionUID = -4473137080512706444L;

				@Override
				public Object put(Object key, Object value) {
					Object val = null;
					if (value != null) {
						val = super.put(key, value);
					} else {
						val = remove(key);
					}
					mutexManager.unlockMutexes(Operation.PUT, key, value);
					return val;
				}

				@Override
				public Object remove(Object key) {
					Object value = super.remove(key);
					mutexManager.unlockMutexes(Operation.REMOVE, key, value);
					return value;
				}

			};
			executionDirectiveForGroupName = new ConcurrentHashMap<>();
			mutexManager = Mutex.Manager.ForMap.create(this::get);

		}


		/**
		 * Creates a context that uses the given values, directives and manager of the waiting threads, which other
		 * contexts can share.
		 *
		 * @param container the values
		 * @param executionDirectiveForGroupName the directives, for the name of the group that they target
		 * @param mutexManager the manager of the waiting threads
		 */
		public Abst(Map<Object, Object> container, Map<String, Directive> executionDirectiveForGroupName,
				Mutex.Manager.ForMap<Operation, Object, Object> mutexManager) {
			super();
			this.container = container;
			this.executionDirectiveForGroupName = executionDirectiveForGroupName;
			this.mutexManager = mutexManager;
		}


		abstract Context putAllDirectives(Map<String, Directive> directives);

		@Override

		public <T> T get(Object key) {
			try {
				return (T)container.get(key);
			} catch (NullPointerException exc) {}
			return null;
		}


		<T> IterationContext<T> removeIterationContext() {
			IterationContext<T> itrCnt = (IterationContext<T>)iterationContext;
			setCurrentIterationContext(null);
			return itrCnt;
		}


		void setCurrentIterationContext(IterationContext<?> itrCnt) {
			iterationContext = (IterationContext<Object>)itrCnt;
		}


		<T> IterationContext<T> getCurrentIteratedContainer() {
			return (IterationContext<T>)iterationContext;
		}

		@Override
		public boolean containsOneOf(String name, Directive... directives) {
			return
				Stream.of(directives).filter((directive) ->
					executionDirectiveForGroupName.get(name) == directive
				).findFirst().isPresent();
		}

		void setCurrentIterationObjects(
				Object iterableObject,
				Object[] loopResult,
				Object currentIterationObject,
				Integer index,
				Object key) {
			Optional.of(
				Optional.ofNullable(iterationContext).orElseGet(() ->
					this.iterationContext = IterationContext.create(iterableObject, loopResult, currentIterationObject, index, key)
				)
			).ifPresent(itrCnt -> {
				itrCnt.setIterableObject(iterableObject);
				itrCnt.setLoopResult(loopResult);
				itrCnt.setCurrentIteratedObject(currentIterationObject);
				itrCnt.setIndex(index);
				itrCnt.setKey(key);
			});
		}

		@Override
		public Integer getCurrentIterationIndex() {
			return Optional.ofNullable(iterationContext)
					.map((iterationContext) -> iterationContext.getIndex()).orElse(null);
		}

		@Override

		public <T> T getCurrentIteratedObject() {
			return (T)Optional.ofNullable(iterationContext)
					.map((iterationContext) -> iterationContext.getCurrentIteratedObject()).orElse(null);
		}

		@Override
		public void setCurrentIterationResult(Object obj) {
			Objects.requireNonNull(
				Objects.requireNonNull(
					iterationContext,
					"setCurrentIterationResult calling failed cause " + getClass() + " not contains currentIterationContext"
				).getLoopResult(),
				"setCurrentIterationResult calling failed cause " + getClass() + " not contains currentIterationContext.loopResult"
			);
			iterationContext.setCurrentIterationResult(obj);
		}


		@Override

		public <T> T getCurrentIterationResult() {
			return (T)Optional.ofNullable(iterationContext)
				.filter((iterationContext) -> iterationContext.getLoopResult() != null)
				.map((iterationContext) -> iterationContext.getCurrentIterationResult()).orElse(null);
		}

		Context.Abst cast(Context context) {
			return ((Context.Abst)context);
		}

		@Override
		public void clear() {
			clearContainer();
			mutexManager.clearMutexes();
			executionDirectiveForGroupName.clear();
			iterationContext = null;
		}


		<K, V> void clearContainer() {
			container.forEach((key, value) ->
				mutexManager.unlockMutexes(Operation.REMOVE, key, container.remove(key))
			);
		}

		@Override
		public void close() {
			clear();
			container = null;
			executionDirectiveForGroupName = null;
			mutexManager.close();
			mutexManager = null;
		}
	}

	/**
	 * The context created by {@link Factory#createContext()}, and the superclass of the contexts created by
	 * {@link Factory#createContext(Class...)}.
	 */
	static class Simple extends Abst  {

		private static final long serialVersionUID = -7459443347382714306L;
		/**
		 * The context of which this one is a clone ({@link #createSymmetricClone()}), or {@code null}.
		 */
		protected Context parent;


		/**
		 * Creates a context that uses the given values, directives and manager of the waiting threads.
		 *
		 * @param container the values
		 * @param executionDirectiveForGroupName the directives, for the name of the group that they target
		 * @param mutexManager the manager of the waiting threads
		 */
		protected Simple(Map<Object, Object> container, Map<String, Directive> executionDirectiveForGroupName,
				Mutex.Manager.ForMap<Operation, Object, Object> mutexManager) {
			super(container, executionDirectiveForGroupName, mutexManager);
		}

		/**
		 * Creates an empty context.
		 */
		protected Simple() {
			super();
		}

		/**
		 * Creates an empty context.
		 *
		 * @return the new context
		 */
		public static Context create() {
			return new Simple();
		}

		@Override
		public <K, V> Context put(K key, V value) {
			container.put(key, value);
			return this;
		}

		@Override
		public Context removeAll(Object... keys) {
			if (keys != null && keys.length > 0) {
				for (Object key : keys) {
					container.remove(key);
				}
			} else {
				clearContainer();
			}
			return this;
		}

		@Override
		public Context putAll(Map<?, ?> inputContainer) {
			if (container != inputContainer) {
				inputContainer.forEach((key, value) -> put(key, value));
			}
			return this;
		}

		@Override
		public Context putDirective(String groupName, Directive directive) {
			executionDirectiveForGroupName.put(groupName, directive);
			return this;
		}

		@Override
		public Context removeDirective(String groupName, Directive directive) {
			executionDirectiveForGroupName.remove(groupName, directive);
			return this;
		}

		@Override
		public Context putAll(Context input) {
			putAll(cast(input).container);
			putAllDirectives((cast(input)).executionDirectiveForGroupName);
			return this;
		}

		@Override
		public Context createSymmetricClone() {
			Simple context = new Simple(container, executionDirectiveForGroupName, mutexManager);
			context.parent = this;
			return context;
		}

		@Override
		Context putAllDirectives(Map<String, Directive> directives) {
			if (executionDirectiveForGroupName != directives) {
				executionDirectiveForGroupName.putAll(directives);
			}
			return this;
		}

		@Override
		public void close() {
			if (parent == null) {
				super.close();
			}
		}


		@Override
		public <V> V waitForPut(Object key, Predicate<V> predicate, int... timeout) throws InterruptedException {
			return (V)mutexManager.waitFor(Operation.PUT, key, (Predicate<Object>)predicate, timeout);
		}


		@Override

		public <V> V waitForRemove(Object key, Predicate<V> predicate, int... timeout) throws InterruptedException {
			return (V)mutexManager.waitFor(Operation.REMOVE, key, Objects::isNull, (Predicate<Object>)predicate, timeout);
		}
	}
}