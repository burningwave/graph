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

import java.util.concurrent.atomic.AtomicBoolean;

import org.burningwave.core.Component;

/**
 * The container of a thread that executes a function again and again until it is terminated.
 */
public class Cycler implements Component {

	/**
	 * A function executed again and again by a {@link Cycler.Thread}, which can terminate the thread through
	 * {@link #getThread()}.
	 */
	public abstract static class Runnable implements java.lang.Runnable, Component{
		Cycler.Thread thread;

		void setThread(Cycler.Thread thread) {
			this.thread = thread;
		}

		/**
		 * Returns the thread that executes this function.
		 *
		 * @return the thread, or {@code null} before it is created
		 */
		public Cycler.Thread getThread() {
			return this.thread;
		}
	}

	/**
	 * A thread that executes its function again and again, from {@link #start()} until {@link #terminate()} is called.
	 */
	public static class Thread extends java.lang.Thread {
		/**
		 * Whether the thread must execute its function again.
		 */
		protected final AtomicBoolean continueLoop = new AtomicBoolean();
		/**
		 * The function executed by the thread.
		 */
		protected Runnable function;

		/**
		 * Creates a thread and binds it to its function.
		 *
		 * @param function the function
		 * @param name the name of the thread
		 * @param priority the priority of the thread
		 */
		public Thread(Runnable function, String name, int priority) {
			this.function = function;
			function.setThread(this);
			setName(name);
			setPriority(priority);
		}

		/**
		 * Terminates the thread when the current execution of its function ends.
		 */
		public void terminate() {
			continueLoop.set(false);
		}

		@Override
		public synchronized void start() {
			continueLoop.set(true);
			super.start();
		}

		@Override
		public void run() {
			while (continueLoop.get()) {
				function.run();
			}
		}
	}
}
