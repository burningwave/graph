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

import org.burningwave.core.Component;
import org.burningwave.core.ManagedLogger;

/**
 * A named element, which can belong to a {@link Group}.
 */
public abstract class Item implements Component, ManagedLogger {
	/**
	 * The name of the item.
	 */
	protected String name;
	/**
	 * The group that contains the item, or {@code null}.
	 */
	protected Item parent;


	/**
	 * Returns the name of the item.
	 *
	 * @return the name, or {@code null}
	 */
	public String getName() {
		return name;
	}

	/**
	 * Sets the name of the item.
	 *
	 * @param name the name
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * Returns the group that contains the item, set when the item is added to it ({@link Group#add(Object)}).
	 *
	 * @param <T> the type of the group
	 * @return the group, or {@code null}
	 */
	@SuppressWarnings("unchecked")
	public <T extends Item> T getParent() {
		return (T)this.parent;
	}

	void setParent(Item parent) {
		this.parent = parent;
	}

	@Override
	public void close() {
		parent = null;
		logDebug(name != null ? name : this + " finalized");
		name = null;
	}

}