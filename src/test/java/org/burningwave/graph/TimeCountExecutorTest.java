package org.burningwave.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.atomic.AtomicInteger;

import org.burningwave.core.extension.function.TimeCountExecutor;
import org.junit.jupiter.api.Test;


public class TimeCountExecutorTest extends BaseTest {

	@Test
	public void getRetriesUntilTheCodeReturnsAValue() {
		AtomicInteger attempts = new AtomicInteger();
		String value = TimeCountExecutor.get(() -> {
			if (attempts.incrementAndGet() < 3) {
				throw new IllegalStateException("Attempt " + attempts.get());
			}
			return "value";
		}, 3);
		assertEquals("value", value);
		assertEquals(3, attempts.get());
	}

	@Test
	public void getThrowsTheExceptionOfTheLastAttempt() {
		AtomicInteger attempts = new AtomicInteger();
		IllegalStateException exception = assertThrows(IllegalStateException.class, () ->
			TimeCountExecutor.get(() -> failUpToTenTimes(attempts), 2)
		);
		assertEquals("Attempt 2", exception.getMessage());
		assertEquals(2, attempts.get());
	}

	@Test
	public void getWithOneAttemptDoesNotRetry() {
		AtomicInteger attempts = new AtomicInteger();
		IllegalStateException exception = assertThrows(IllegalStateException.class, () ->
			TimeCountExecutor.get(() -> failUpToTenTimes(attempts), 1)
		);
		assertEquals("Attempt 1", exception.getMessage());
		assertEquals(1, attempts.get());
	}

	private String failUpToTenTimes(AtomicInteger attempts) {
		int attempt = attempts.incrementAndGet();
		if (attempt <= 10) {
			throw new IllegalStateException("Attempt " + attempt);
		}
		return "value";
	}

}
