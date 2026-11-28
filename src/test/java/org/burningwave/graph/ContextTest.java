package org.burningwave.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.ThrowingSupplier;


public class ContextTest extends BaseTest {

	@Test
	public void putOfNullRemovesTheValue() {
		Context context = Context.Simple.create();
		try {
			context.put("key", "value");
			context.put("key", null);
			assertNull(context.get("key"));
		} finally {
			context.close();
		}
	}

	@Test
	public void putOfNullWakesTheWaitsForTheRemoval() throws Throwable {
		Context context = Context.Simple.create();
		try {
			context.put("key", "value");
			BackgroundWait wait = new BackgroundWait(() -> context.waitForRemove("key", value -> true)).waitUntilWaiting();
			assertFalse(wait.isDone());
			context.put("key", null);
			assertNull(wait.get());
		} finally {
			context.close();
		}
	}

	@Test
	public void waitForPutEndsWhenTheTimeoutExpires() {
		Context context = Context.Simple.create();
		try {
			Object value = assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
				context.waitForPut("key", "value"::equals, 300)
			);
			assertNull(value);
		} finally {
			context.close();
		}
	}

	@Test
	public void waitForRemoveEndsWhenTheTimeoutExpires() {
		Context context = Context.Simple.create();
		try {
			context.put("key", "value");
			Object value = assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
				context.waitForRemove("key", "otherValue"::equals, 300)
			);
			assertEquals("value", value);
		} finally {
			context.close();
		}
	}

	@Test
	public void putWakesAllTheWaitsWhosePredicateTheValueSatisfies() throws Throwable {
		Context context = Context.Simple.create();
		try {
			BackgroundWait firstWait = new BackgroundWait(() -> context.waitForPut("key", value -> value != null)).waitUntilWaiting();
			BackgroundWait secondWait = new BackgroundWait(() -> context.waitForPut("key", "value"::equals)).waitUntilWaiting();
			assertFalse(firstWait.isDone());
			assertFalse(secondWait.isDone());
			context.put("key", "value");
			assertEquals("value", firstWait.get());
			assertEquals("value", secondWait.get());
		} finally {
			context.close();
		}
	}

	@Test
	public void waitForRemoveWaitsForTheRemovalOfAValueThatSatisfiesThePredicate() throws Throwable {
		Context context = Context.Simple.create();
		try {
			context.put("key", "value");
			BackgroundWait wait = new BackgroundWait(() -> context.waitForRemove("key", "value"::equals)).waitUntilWaiting();
			assertFalse(wait.isDone());
			context.removeAll("key");
			assertNull(wait.get());
		} finally {
			context.close();
		}
	}

	@Test
	public void waitForRemoveReturnsAtOnceIfTheKeyHasNoValue() {
		Context context = Context.Simple.create();
		try {
			Object value = assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
				context.waitForRemove("key", "value"::equals)
			);
			assertNull(value);
		} finally {
			context.close();
		}
	}

	@Test
	public void setCurrentIterationResultFailsWithAMessageIfTheGroupDoesNotStoreTheResults() {
		Context.Abst context = (Context.Abst)Context.Simple.create();
		try {
			context.setCurrentIterationObjects(Arrays.asList("item"), null, "item", 0, 0);
			NullPointerException exception = assertThrows(NullPointerException.class, () ->
				context.setCurrentIterationResult("result")
			);
			assertTrue(exception.getMessage().startsWith("setCurrentIterationResult calling failed"));
			assertTrue(exception.getMessage().endsWith("currentIterationContext.loopResult"));
		} finally {
			context.close();
		}
	}

	@Test
	public void getCurrentIterationResultReturnsNullIfTheGroupDoesNotStoreTheResults() {
		Context.Abst context = (Context.Abst)Context.Simple.create();
		try {
			context.setCurrentIterationObjects(Arrays.asList("item"), null, "item", 0, 0);
			assertNull(context.getCurrentIterationResult());
		} finally {
			context.close();
		}
	}

	private static class BackgroundWait {
		private final CompletableFuture<Object> result;
		private final Thread thread;

		BackgroundWait(ThrowingSupplier<Object> wait) {
			result = new CompletableFuture<>();
			thread = new Thread(() -> {
				try {
					result.complete(wait.get());
				} catch (Throwable exc) {
					result.completeExceptionally(exc);
				}
			});
			thread.setDaemon(true);
			thread.start();
		}

		BackgroundWait waitUntilWaiting() throws InterruptedException {
			long deadline = System.currentTimeMillis() + 5000;
			while (!result.isDone() && System.currentTimeMillis() < deadline &&
				thread.getState() != Thread.State.WAITING && thread.getState() != Thread.State.TIMED_WAITING
			) {
				Thread.sleep(10);
			}
			return this;
		}

		boolean isDone() {
			return result.isDone();
		}

		Object get() throws Throwable {
			try {
				return result.get(5, TimeUnit.SECONDS);
			} finally {
				thread.interrupt();
			}
		}
	}

}
