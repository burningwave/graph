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

import static org.burningwave.core.assembler.StaticComponentContainer.ManagedLoggerRepository;

import java.util.Collection;
import java.util.Iterator;
import java.util.concurrent.CompletableFuture;

import org.burningwave.core.Component;

/**
 * Helper methods for the futures of {@link CompletableFuture} and for the waiting of the threads.
 */
public class ConcurrentHelper implements Component {

	private ConcurrentHelper() {}

	/**
	 * Creates a helper.
	 *
	 * @return the new helper
	 */
	public static ConcurrentHelper create() {
		return new ConcurrentHelper();
	}

	/**
	 * Waits for the end of the given futures, skipping the {@code null} elements.
	 *
	 * @param completableFutures the futures
	 */
	protected void joinAll(CompletableFuture<?>... completableFutures) {
		for (CompletableFuture<?> completableFuture : completableFutures) {
			if (completableFuture != null) {
				completableFuture.join();
			}
		}
	}

	/**
	 * Removes from a collection the futures that have ended, normally, exceptionally or because they were cancelled.
	 *
	 * @param completableFutureList the collection, which must allow the removal while it is iterated, such as a
	 * {@link java.util.concurrent.CopyOnWriteArrayList}
	 * @return {@code true} if at least one future was removed
	 */
	public boolean removeAllTerminated(Collection<CompletableFuture<?>> completableFutureList) {
		Iterator<CompletableFuture<?>> itr = completableFutureList.iterator();
		boolean removed = false;
		while (itr.hasNext()) {
			CompletableFuture<?> cF = itr.next();
			if (cF.isDone() || cF.isCancelled() || cF.isCompletedExceptionally()) {
				completableFutureList.remove(cF);
				removed = true;
			}
		}
		return removed;
	}


	/**
	 * Makes the current thread sleep for a time: if the thread is interrupted, the exception is logged and the method
	 * returns.
	 *
	 * @param interval the time, in milliseconds
	 */
	public void waitFor(long interval) {
		try {
			Thread.sleep(interval);
		} catch (InterruptedException exc) {
			ManagedLoggerRepository.logError(getClass()::getName, "Exception occurred", exc);
		}
	}

}
