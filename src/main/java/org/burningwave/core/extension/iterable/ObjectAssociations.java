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
package org.burningwave.core.extension.iterable;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

import org.burningwave.core.Component;


/**
 * Associations between objects: for each left object, a map from a second object to the associated object.
 *
 * @param <A> the type of the left objects
 * @param <B> the type of the second objects
 * @param <C> the type of the associated objects
 */
public class ObjectAssociations<A, B, C> implements Component, Serializable {

	private static final long serialVersionUID = -8746196679726732982L;

	/**
	 * The associations, for each left object.
	 */
	private java.util.Map<A, Map<B, C>> associations;

	/**
	 * Creates an empty set of associations.
	 */
	public ObjectAssociations() {
		associations = new LinkedHashMap<>();
	}

	@Override
	public void clear() {
		associations.clear();
	}

	/**
	 * Returns the object associated with a left object and a second object.
	 *
	 * @param a the left object
	 * @param b the second object
	 * @return the associated object, or {@code null}
	 */
	public C getRightAssociationFor(A a, B b) {
		java.util.Map<B, C> rightAssociations = getRightAssociationsFor(a);
		return rightAssociations.get(b);
	}

	/**
	 * Returns the associations of a left object, creating an empty map for it if there is none.
	 *
	 * @param a the left object
	 * @return the map from the second objects to the associated objects
	 */
	public java.util.Map<B, C> getRightAssociationsFor(A a) {
		java.util.Map<B, C> rightAssociations = associations.get(a);
		if (rightAssociations == null) {
			synchronized (this) {
				rightAssociations = associations.get(a);
				if (rightAssociations == null) {
					rightAssociations = new LinkedHashMap<>();
					associations.put(a, rightAssociations);
				}
			}
		}
		return rightAssociations;
	}

	/**
	 * Associates an object with a left object and a second object, unless an object is already associated with them.
	 *
	 * @param a the left object
	 * @param b the second object
	 * @param c the object to associate
	 */
	public void addRightAssociation(A a, B b, C c) {
		java.util.Map<B, C> rightAssociations = getRightAssociationsFor(a);
		C associatedObj = rightAssociations.get(b);
		if (associatedObj == null) {
			synchronized (this) {
				associatedObj = rightAssociations.get(b);
				if (associatedObj == null) {
					rightAssociations.put(b, c);
				}
			}
		}
	}

}