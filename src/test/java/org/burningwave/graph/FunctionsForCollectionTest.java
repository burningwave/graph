package org.burningwave.graph;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.burningwave.graph.ControllableContext.Directive;
import org.burningwave.graph.service.ServiceThree;
import org.junit.jupiter.api.Test;


public class FunctionsForCollectionTest extends BaseTest {

	@Test
	public void iterationOverAMapPassesTheValuesOfTheEntries() throws Throwable {
		Map<String, Integer> map = new LinkedHashMap<>();
		map.put("one", 1);
		map.put("two", 2);
		map.put("three", 3);
		Object[] results = execute("graphConfig/MapIterationTestConfig.graph", "map", map);
		assertArrayEquals(new Object[] {1, 2, 3}, results);
	}

	@Test
	public void synchronousIterationGoesOnAfterAnException() throws Throwable {
		Object[] results = execute("graphConfig/IterationExceptionTestConfig.graph", "items", Arrays.asList("a", "b", "c"));
		assertArrayEquals(new Object[] {"a", null, "c"}, results);
	}

	@Test
	public void synchronousIterationStoresTheDirectivesForExceptions() throws Throwable {
		Object[] results = execute("graphConfig/IterationStopOnExceptionTestConfig.graph", "items", Arrays.asList("a", "b", "c"));
		assertArrayEquals(new Object[] {"a", null, null}, results);
	}

	private Object[] execute(String configFileName, String iterableObjectKey, Object iterableObject) throws Throwable {
		Map<String, Object> services = new LinkedHashMap<>();
		services.put("service", new ServiceThree());
		Config config = Config.Factory.getInstance().build(configFileName);
		Factory factory = Factory.getInstance();
		Functions functions = factory.build(config, services);
		Context context = factory.createContext();
		try {
			context.put(iterableObjectKey, iterableObject);
			assertDoesNotThrow(() -> functions.executeOn(context));
			assertFalse(context.containsOneOf(config.getName(), Directive.Functions.ForCollection.STOP_ITERATION));
			return context.get("results");
		} finally {
			factory.close(functions);
			factory.close(context);
		}
	}

}
