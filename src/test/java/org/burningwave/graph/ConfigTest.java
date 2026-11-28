package org.burningwave.graph;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Collectors;

import org.burningwave.core.assembler.ComponentSupplier;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;


public class ConfigTest extends BaseTest {

	@Test
	public void buildReportsAnAsyncFunctionWithAMethod() {
		Throwable exception = assertThrows(Throwable.class, () ->
			Config.Factory.getInstance().build("graphConfig/AsyncFunctionWithMethodTestConfig.graph")
		);
		assertTrue(
			exception.getMessage() != null && exception.getMessage().contains(
				"\"async\" property must be false or null when \"method\" property is valorized (asyncFunction)"
			),
			String.valueOf(exception)
		);
	}

	@Test
	public void buildAcceptsAnAsyncGroupWithoutFunctions() {
		Config config = assertDoesNotThrow(() ->
			Config.Factory.getInstance().build("graphConfig/AsyncGroupWithoutFunctionsTestConfig.graph")
		);
		assertNull(config.getFunctions()[0].getThreadsNumber());
	}

	@Test
	public void validatorReportsTheThreadsNumberOfASynchronousGroup() {
		Config config = createConfig("group");
		config.setThreadsNumber("2");
		assertEquals(
			"\"threadsNumber\" property must be null when \"async\" property is false (group)",
			validate(config)
		);
	}

	@Test
	public void validatorReportsTheLoopResultWithoutTheIterableObject() {
		Config config = createConfig("group");
		config.setLoopResult("context[results]");
		assertEquals(
			"\"iterableObject\" property must be valorized when \"loopResult\" property is valorized (group)",
			validate(config)
		);
	}

	@Test
	public void validatorReportsTheFunctionsOfAFunctionWithAMethod() {
		Config config = createConfig("function");
		config.setMethod("#service::copyCurrentIteratedObject");
		config.setFunctions(new Config[] {createConfig("child")});
		assertEquals(
			"\"functions\" array property must be null when \"method\" property is valorized (function)",
			validate(config)
		);
	}

	@Test
	public void validatorReportsAnAsyncFunctionWithAMethod() {
		Config config = createConfig("function");
		config.setMethod("#service::copyCurrentIteratedObject");
		config.setAsync(true);
		assertEquals(
			"\"async\" property must be false or null when \"method\" property is valorized (function)",
			validate(config)
		);
	}

	@Test
	public void factoryCreatedWithAPathHelperAndAnObjectMapperBuildsTheConfiguration() throws Throwable {
		Config config = createFactory().build("graphConfig/IterableFunctionsTestChainConfig.graph");
		assertEquals("main", config.getName());
		assertEquals("container[persons]", config.getFunctions()[1].getIterableObject());
	}

	@Test
	public void factoryCreatedWithAPathHelperAndAnObjectMapperValidatesTheConfiguration() {
		Config.Factory factory = createFactory();
		Throwable exception = assertThrows(Throwable.class, () ->
			factory.build("graphConfig/AsyncFunctionWithMethodTestConfig.graph")
		);
		assertTrue(
			exception.getMessage() != null && exception.getMessage().contains(
				"\"async\" property must be false or null when \"method\" property is valorized (asyncFunction)"
			),
			String.valueOf(exception)
		);
	}

	private Config.Factory createFactory() {
		return Config.Factory.create(ComponentSupplier.getInstance().getPathHelper(), new ObjectMapper());
	}

	private Config createConfig(String name) {
		Config config = new Config();
		config.setName(name);
		return config;
	}

	private String validate(Config config) {
		List<Config.Constraint.Violation> violations = Config.Validator.create().validate(config);
		return violations.stream().map(Config.Constraint.Violation::getMessage).collect(Collectors.joining("\n"));
	}

}
