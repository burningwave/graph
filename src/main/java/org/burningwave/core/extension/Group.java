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
package org.burningwave.core.extension;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.function.Predicate;

/**
 * An item that contains other elements, in the order in which they are added and without duplicates.
 *
 * @param <T> the type of the elements
 */
public class Group<T> extends Item {
	/**
	 * The elements of the group.
	 */
	protected Collection<T> elements = new LinkedHashSet<>();


	/**
	 * Adds an element to the group and, if it is an {@link Item}, makes the group its parent.
	 *
	 * @param element the element
	 * @return this group
	 */
	public Group<T> add(T element) {
		elements.add(element);
		if (element instanceof Item) {
			((Item)element).setParent(this);
		}
		return this;
	}

	/**
	 * Returns the first element that is an item whose name matches a regular expression.
	 *
	 * @param <I> the type of the element
	 * @param name the regular expression
	 * @return the element, or {@code null} if no element matches
	 */
	public <I extends Item> I get(String name) {
		return get((item) -> (item instanceof Item && ((Item)item).getName().matches(name)));

	}

	/**
	 * Returns the first element that satisfies a predicate.
	 *
	 * @param <I> the type of the element
	 * @param predicate the predicate
	 * @return the element, or {@code null} if no element satisfies it
	 */
	@SuppressWarnings("unchecked")
	public <I> I get(Predicate<I> predicate) {
		return (I)elements.stream().filter(item ->
			(predicate.test((I)item))
		).findFirst().orElse(null);
	}


	@Override
	public void close() {
		if (elements != null) {
			elements.clear();
			elements = null;
		}
		super.close();
	}
}