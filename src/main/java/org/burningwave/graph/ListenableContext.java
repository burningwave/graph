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

import java.util.function.Predicate;

/**
 * The waiting for the changes of the values of a context, which lets the functions that run in parallel synchronize:
 * for example, a function can wait until another one stores a value.
 */
public interface ListenableContext {

	/**
	 * Waits until the value stored with a key satisfies a predicate: if the current value satisfies it, this method
	 * returns at once, otherwise it waits until a value that satisfies it is stored with the key.
	 *
	 * @param <V> the type of the value
	 * @param key the key
	 * @param predicate the predicate
	 * @param timeout the maximum time to wait, in milliseconds, as the only element: {@link Context.Simple} does not
	 * apply it and waits without a limit
	 * @return the value stored with the key when the wait ends
	 * @throws InterruptedException if the thread is interrupted while it waits
	 */
	<V> V waitForPut(Object key, Predicate<V> predicate, int... timeout) throws InterruptedException;

	/**
	 * Waits for the removal of a key: if the current value stored with the key satisfies the predicate, this method
	 * returns at once, otherwise it waits until the key is removed with a value that satisfies the predicate.
	 *
	 * @param <V> the type of the value
	 * @param key the key
	 * @param predicate the predicate, tested first on the current value and then on each removed value
	 * @param timeout the maximum time to wait, in milliseconds, as the only element: {@link Context.Simple} does not
	 * apply it and waits without a limit
	 * @return the value stored with the key when the wait ends
	 * @throws InterruptedException if the thread is interrupted while it waits
	 */
	<V> V waitForRemove(Object key, Predicate<V> predicate, int... timeout) throws InterruptedException;

}