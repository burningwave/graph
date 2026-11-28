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
package org.burningwave.core.extension.concurrent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

import org.burningwave.core.Component;

/**
 * An object on which the threads wait for a change of the value of a key, together with the predicate that the new
 * value must satisfy: it is created by {@link Mutex.Manager.ForMap}.
 *
 * @param <K> the type of the key
 * @param <V> the type of the value
 */
public class Mutex<K, V> implements Component {
	private K key;
	private Predicate<V> predicate;


	private Mutex(K key, Predicate<V> predicate) {
		this.key = key;
		this.predicate = predicate;
	}

	static <K, V> Mutex<K, V> create(K key, Predicate<V> predicate) {
		return new Mutex<>(key, predicate);
	}


	/**
	 * Returns the key whose change is awaited.
	 *
	 * @return the key
	 */
	public K getKey() {
		return key;
	}

	/**
	 * Returns the predicate that the new value must satisfy.
	 *
	 * @return the predicate
	 */
	public Predicate<V> getPredicate() {
		return predicate;
	}

	@Override
	public void close() {
		key = null;
		predicate = null;
	}


	/**
	 * The base class of the managers of the threads that wait for the changes of values.
	 */
	public static abstract class Manager implements Component {

		/**
		 * The manager of the threads that wait for the changes of the values of a map, used by the contexts of the
		 * graphs: each change is an operation, such as the storing of a value or the removal of a key, and the threads
		 * wait on a {@link Mutex} for the key and the predicate.
		 *
		 * @param <O> the type of the operations
		 * @param <K> the type of the keys
		 * @param <V> the type of the values
		 */
		public static class ForMap<O, K, V> extends Manager  {

			private Map<O, Set<Mutex<K, V>>> mutexes;
			private Function<K, V> valueRetriever;

			private ForMap(Function<K, V> valueRetriever) {
				mutexes = new LinkedHashMap<>();
				this.valueRetriever = valueRetriever;
			}

			/**
			 * Creates a manager.
			 *
			 * @param <O> the type of the operations
			 * @param <K> the type of the keys
			 * @param <V> the type of the values
			 * @param valueRetriever the function that returns the current value of a key
			 * @return the new manager
			 */
			public static <O, K, V> ForMap<O, K, V> create(Function<K, V> valueRetriever) {
				return new ForMap<>(valueRetriever);
			}

			/**
			 * Waits for an operation on a key: if the current value of the key satisfies the predicate, this method
			 * returns at once, otherwise it waits until {@link #unlockMutexes(Object, Object, Object)} is called for
			 * the operation and the key with a value that satisfies the predicate, or until the timeout expires.
			 *
			 * @param operation the operation
			 * @param key the key
			 * @param predicate the predicate
			 * @param timeout the maximum time to wait, in milliseconds, as the only element, or none to wait without a
			 * limit
			 * @return the current value of the key when the wait ends
			 * @throws InterruptedException if the thread is interrupted while it waits
			 */
			public V waitFor(O operation, K key, Predicate<V> predicate, int... timeout) throws InterruptedException {
				return waitFor(operation, key, predicate, predicate, timeout);
			}

			/**
			 * Waits for an operation on a key: if the current value of the key satisfies a condition, this method
			 * returns at once, otherwise it waits until {@link #unlockMutexes(Object, Object, Object)} is called for
			 * the operation and the key with a value that satisfies the predicate, or until the timeout expires. For
			 * example, a wait for the removal of a key can return at once if the key has no value.
			 *
			 * @param operation the operation
			 * @param key the key
			 * @param condition the condition, tested on the current value of the key
			 * @param predicate the predicate, tested on the value involved in each operation
			 * @param timeout the maximum time to wait, in milliseconds, as the only element, or none to wait without a
			 * limit
			 * @return the current value of the key when the wait ends
			 * @throws InterruptedException if the thread is interrupted while it waits
			 */
			public V waitFor(O operation, K key, Predicate<V> condition, Predicate<V> predicate, int... timeout) throws InterruptedException {
				V toRet = valueRetriever.apply(key);
				if (condition.test(toRet)) {
					return toRet;
				}

				Mutex<K, V> mutex = addMutexFor(operation, key, predicate);
				synchronized (mutex) {
					toRet = valueRetriever.apply(key);
					if (condition.test(toRet)) {
						return toRet;
					}
					if (timeout != null && timeout.length > 0) {
						mutex.wait(timeout[0]);
					} else {
						mutex.wait();
					}
					return valueRetriever.apply(key);
				}
			}


			/**
			 * Returns the mutex of an operation for a key and a predicate, creating it if there is none: two waits
			 * share the mutex only if they use the same instance of the predicate.
			 *
			 * @param operation the operation
			 * @param key the key
			 * @param predicate the predicate
			 * @return the mutex
			 */
			public Mutex<K, V> addMutexFor(O operation, K key, Predicate<V> predicate) {
				Set<Mutex<K, V>> mutexes = getMutexes(operation);
				return mutexes.stream().filter(mutex ->
					mutex.getKey().equals(key) && mutex.getPredicate() == predicate
				).findFirst().orElseGet(() -> {
					Mutex<K, V> mutex = Mutex.create(key, predicate);
					mutexes.add(mutex);
					return mutex;
				});
			}

			/**
			 * Returns the mutexes of an operation, creating their set if there is none.
			 *
			 * @param operation the operation
			 * @return the mutexes
			 */
			public Set<Mutex<K, V>> getMutexes(O operation) {
				return Optional.ofNullable(mutexes.get(operation)).orElseGet(() -> {
					Set<Mutex<K, V>> mutexes = ConcurrentHashMap.newKeySet();
					this.mutexes.put(operation, mutexes);
					return mutexes;
				});
			}


			/**
			 * Notifies an operation on a key: it wakes the threads that wait on the mutexes of the operation for the
			 * key whose predicate the value satisfies.
			 *
			 * @param operation the operation
			 * @param key the key
			 * @param value the value involved in the operation, such as the stored value or the removed value
			 */
			public void unlockMutexes(O operation, K key, V value) {
				Set<Mutex<K, V>> mutexesForPut = getMutexes(operation);
				if (!mutexesForPut.isEmpty()) {
					for (Mutex<K, V> mutex : mutexesForPut) {
						if (mutex.getKey().equals(key) && mutex.getPredicate().test(value)) {
							synchronized (mutex) {
								mutex.notifyAll();
							}
						}
					}
				}
			}

			void removeMutexFor(O operation, Mutex<K, V> mutex) throws Exception {
				removeMutex(getMutexes(operation), mutex);
			}

			void removeMutex(Set<Mutex<K, V>> mutexSet, Mutex<K, V> mutex) {
				synchronized (mutex) {
					mutex.notifyAll();
					mutexSet.remove(mutex);
					mutex.close();
				}
			}

			/**
			 * Removes all the mutexes, waking the threads that wait on them.
			 */
			public void clearMutexes() {
				for (O key : mutexes.keySet()) {
					Set<Mutex<K, V>> mutexSet = mutexes.get(key);
					for(Mutex<K, V> mutex : mutexSet) {
						removeMutex(mutexSet, mutex);
					}
				}
			}

			@Override
			public void close() {
				if (mutexes != null) {
					clearMutexes();
					mutexes = null;
				}
				valueRetriever = null;
			}
		}
	}
}
