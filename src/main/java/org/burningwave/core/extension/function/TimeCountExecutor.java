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
package org.burningwave.core.extension.function;

import static org.burningwave.core.assembler.StaticComponentContainer.Driver;
import static org.burningwave.core.assembler.StaticComponentContainer.ManagedLoggerRepository;

import org.burningwave.core.function.Executor;
import org.burningwave.core.function.ThrowingConsumer;
import org.burningwave.core.function.ThrowingRunnable;
import org.burningwave.core.function.ThrowingSupplier;

/**
 * Executes code as {@link Executor} of Burningwave Core does and logs, at the info level, the time of the execution, in
 * seconds with three decimals.
 */
public interface TimeCountExecutor {


	/**
	 * Executes code, logs the exceptions that it throws instead of throwing them, and logs the time of the execution.
	 *
	 * @param <E> the type of the exception, not used
	 * @param runnable the code to execute
	 */
	static <E extends Throwable> void runAndLogExceptions(ThrowingRunnable<? extends Throwable> runnable) {
		long initialTime = System.currentTimeMillis();
		Executor.runAndLogExceptions(runnable);
    	ManagedLoggerRepository.logInfo(
			TimeCountExecutor.class::getName,
    		"{} - Elapsed time: {}",
    		runnable, 
    		getFormattedDifferenceOfMillis(
    			System.currentTimeMillis(), initialTime
    		)
    	);
	}


	/**
	 * Executes code, ignores the exceptions that it throws, and logs the time of the execution.
	 *
	 * @param <E> the type of the exception, not used
	 * @param runnable the code to execute
	 */
	static <E extends Throwable> void runAndIgnoreExceptions(ThrowingRunnable<? extends Throwable> runnable) {
		long initialTime = System.currentTimeMillis();
		Executor.runAndIgnoreExceptions(runnable);
    	ManagedLoggerRepository.logInfo(
    		TimeCountExecutor.class::getName,
    		"{} - Elapsed time: {}",
    		runnable, 
    		getFormattedDifferenceOfMillis(
    			System.currentTimeMillis(), initialTime
    		)
    	);
	}

    /**
     * Executes code and logs the time of the execution, also when the code fails: the exceptions that it throws are
     * thrown even though they are not declared.
     *
     * @param <E> the type of the exception that the code can throw
     * @param runnable the code to execute
     */
    static <E extends Throwable> void run(ThrowingRunnable<E> runnable) {
		long initialTime = System.currentTimeMillis();
		try {
	    	Executor.run(runnable);
		} finally {
	    	ManagedLoggerRepository.logInfo(
    			TimeCountExecutor.class::getName,
        		"{} - Elapsed time: {}",
        		runnable, 
        		getFormattedDifferenceOfMillis(
        			System.currentTimeMillis(), initialTime
        		)
	    	);
		}
	}
    
    /**
     * Executes code up to a number of times, until it ends without exceptions, and logs the time of all the attempts:
     * the exception of the last attempt is thrown even though it is not declared.
     *
     * @param <E> the type of the exception that the code can throw
     * @param runnable the code to execute
     * @param attemptsNumber the maximum number of attempts
     */
    static <E extends Throwable> void run(ThrowingRunnable<E> runnable, int attemptsNumber) {
    	long initialTime = System.currentTimeMillis();
		try {
			Executor.run(runnable, attemptsNumber);
		} finally {
	    	ManagedLoggerRepository.logInfo(
    			TimeCountExecutor.class::getName,
        		"{} - Elapsed time: {}",
        		runnable, 
        		getFormattedDifferenceOfMillis(
        			System.currentTimeMillis(), initialTime
        		)
	    	);
		}
	}
    
    /**
     * Passes an input to a consumer and logs the time of the execution, also when the consumer fails: the exceptions
     * that it throws are thrown even though they are not declared.
     *
     * @param <I> the type of the input
     * @param <E> the type of the exception that the consumer can throw
     * @param consumer the consumer
     * @param input the input
     */
    static <I, E extends Throwable> void accept(ThrowingConsumer<I, E> consumer, I input) {
		long initialTime = System.currentTimeMillis();
		try {
			Executor.accept(consumer, input);
		} finally {
	    	ManagedLoggerRepository.logInfo(
    			TimeCountExecutor.class::getName,
        		"{} - Elapsed time: {}",
        		consumer, 
        		getFormattedDifferenceOfMillis(
        			System.currentTimeMillis(), initialTime
        		)
	    	);
		}
	}

	/**
	 * Executes code that returns a value and logs the time of the execution, also when the code fails: the exceptions
	 * that it throws are thrown even though they are not declared.
	 *
	 * @param <T> the type of the value
	 * @param <E> the type of the exception that the code can throw
	 * @param supplier the code to execute
	 * @return the value returned by the code
	 */
	static <T, E extends Throwable> T get(ThrowingSupplier<T, ? extends E> supplier) {
    	long initialTime = System.currentTimeMillis();
		try {
			return Executor.get(supplier);
		} finally {
	    	ManagedLoggerRepository.logInfo(
    			TimeCountExecutor.class::getName,
        		"{} - Elapsed time: {}",
        		supplier, 
        		getFormattedDifferenceOfMillis(
        			System.currentTimeMillis(), initialTime
        		)
	    	);
		}
	}

	/**
	 * Executes code that returns a value, executing it again when it throws an exception, and does not log the time.
	 * With a number of attempts greater than one, the first exception is thrown even though it is not declared; with
	 * one attempt or less, the code is executed again until it returns a value.
	 *
	 * @param <T> the type of the value
	 * @param <E> the type of the exception that the code can throw
	 * @param supplier the code to execute
	 * @param attemptsNumber the number of attempts
	 * @return the value returned by the code
	 */
	static <T, E extends Throwable> T get(ThrowingSupplier<T, ? extends E> supplier, int attemptsNumber) {
		while (true) {
			try {
				return supplier.get();
			} catch (Throwable exc) {
				if (attemptsNumber > 1) {
					Driver.throwException(exc);
				}
			}
			--attemptsNumber;
		}
	}
	
	/**
	 * Formats the difference between two times as seconds with three decimals separated by a comma, for example
	 * {@code 1,234} for 1234 milliseconds.
	 *
	 * @param value1 the later time, in milliseconds
	 * @param value2 the earlier time, in milliseconds
	 * @return the formatted difference
	 */
	static String getFormattedDifferenceOfMillis(long value1, long value2) {
		String valueFormatted = String.format("%04d", (value1 - value2));
		return valueFormatted.substring(0, valueFormatted.length() - 3) + "," + valueFormatted.substring(valueFormatted.length() -3);
	}
}