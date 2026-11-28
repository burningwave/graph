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

/**
 * The state of the iteration of a group that iterates over an object, as seen by its functions: each iteration is
 * executed on a clone of the context of the group ({@link Context#createSymmetricClone()}), which returns the item of
 * the iteration, its index and its result.
 */
public interface IterableObjectSupport {

	/**
	 * Returns the index of the current iteration.
	 *
	 * @return the index, starting from 0, or {@code null} outside an iteration
	 */
	public Integer getCurrentIterationIndex();

	/**
	 * Returns the item of the current iteration: an element of the collection or of the array over which the group
	 * iterates. For a map, whose items are its entries, it returns the value that {@link java.util.Map#get(Object)}
	 * returns for the entry.
	 *
	 * @param <T> the type of the item
	 * @return the item, or {@code null} outside an iteration
	 */
	public <T> T getCurrentIteratedObject();

	/**
	 * Sets the result of the current iteration, that is its element of the array where the group stores the results
	 * ({@link Config#getLoopResult()}).
	 *
	 * @param obj the result
	 * @throws NullPointerException outside an iteration, or if the group does not store the results
	 */
	public void setCurrentIterationResult(Object obj);

	/**
	 * Returns the result of the current iteration, set by {@link #setCurrentIterationResult(Object)}.
	 *
	 * @param <T> the type of the result
	 * @return the result, or {@code null} outside an iteration or if it is not set
	 * @throws NullPointerException if the group does not store the results
	 */
	public <T> T getCurrentIterationResult();

}
