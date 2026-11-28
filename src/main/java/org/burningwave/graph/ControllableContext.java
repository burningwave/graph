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
 * The directives of a context, which control the execution of the groups of functions. A directive is stored for the
 * name of the group that it targets, replacing the one stored before, and the group reads it after each function. A
 * function can store a directive, for example to stop its group, and a group stores the directives of its configuration
 * when one of its functions throws an exception ({@link Config#getOnException()}).
 */
public interface ControllableContext {

	/**
	 * Returns whether the directive stored for a group is one of the given ones.
	 *
	 * @param name the name of the group
	 * @param directives the directives
	 * @return {@code true} if the directive stored for the group is one of them
	 */
	public boolean containsOneOf(String name, Directive... directives);

	/**
	 * Stores a directive for a group, replacing the one stored before.
	 *
	 * @param groupName the name of the group
	 * @param directive the directive
	 * @return this context
	 */
	public Context putDirective(String groupName, Directive directive);

	/**
	 * Removes the directive stored for a group, if it is the given one.
	 *
	 * @param groupName the name of the group
	 * @param directive the directive
	 * @return this context
	 */
	public Context removeDirective(String groupName, Directive directive);

	/**
	 * A directive for a group of functions.
	 */
	public interface Directive {
		/**
		 * Returns the name of the directive, which the configurations use ({@link Config.OnException#getDirective()}).
		 *
		 * @return the name
		 */
		public String getName();

		/**
		 * The directives for any group of functions.
		 */
		public enum Functions implements Directive {
			/**
			 * Lets the group go on: no group checks it, but storing it replaces the directive stored before for the
			 * group.
			 */
			CONTINUE_PROCESSING,
			/**
			 * Stops the group, which does not start its next functions, and is removed when the group stops. A group
			 * that iterates over an object stops only the functions of the current iteration.
			 */
			STOP_PROCESSING;

			@Override
			public String getName() {
				return this.name();
			}

			/**
			 * The directives for a group that iterates over an object.
			 */
			public enum ForCollection implements Directive {
				/**
				 * Stops the iteration of the group, which does not start the iterations over the next items, and is
				 * removed when the group stops.
				 */
				STOP_ITERATION();

				@Override
				public String getName() {
					return this.name();
				}
			}
		}
	}
}