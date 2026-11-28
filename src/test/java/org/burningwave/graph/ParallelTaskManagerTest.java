package org.burningwave.graph;


import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Collection;

import org.burningwave.core.extension.concurrent.ParallelTasksManager;
import org.junit.jupiter.api.Test;

public class ParallelTaskManagerTest extends BaseTest {

	@Test
	public void addAndWaitTest() {
		testDoesNotThrow(() -> {
			try (ParallelTasksManager taskManager = ParallelTasksManager.create()) {
				final Integer taskCount = 1000;
				for (int i = 0; i < taskCount; i++) {
					taskManager.execute(() -> {
						Thread.sleep(25);
					});
				}
				logInfo("Wait for {} tasks ending", taskCount);
				taskManager.waitForTasksEnding();
				logInfo("Tasks have ended execution", taskCount);
			}
		});
	}

	@Test
	public void waitForTasksEndingRemovesTheEndedTasks() throws Exception {
		try (ParallelTasksManager taskManager = ParallelTasksManager.create(2)) {
			for (int i = 0; i < 10; i++) {
				taskManager.execute(() -> {
					Thread.sleep(5);
				});
			}
			taskManager.waitForTasksEnding();
			Field tasksField = ParallelTasksManager.class.getDeclaredField("tasks");
			tasksField.setAccessible(true);
			assertTrue(((Collection<?>)tasksField.get(taskManager)).isEmpty());
		}
	}

}
