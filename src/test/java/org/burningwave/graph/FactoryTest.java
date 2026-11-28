package org.burningwave.graph;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;

import org.burningwave.graph.service.ServiceThree;
import org.junit.jupiter.api.Test;


public class FactoryTest extends BaseTest {

	@Test
	public void buildReportsAMissingMethodOfABean() {
		assertMissingMethodIsReported("#service::notExistingMethod");
	}

	@Test
	public void buildReportsAMissingStaticMethod() {
		assertMissingMethodIsReported(ServiceThree.class.getName() + "::notExistingMethod");
	}

	private void assertMissingMethodIsReported(String method) {
		Config function = new Config();
		function.setName("function");
		function.setMethod(method);
		Config config = new Config();
		config.setName("main");
		config.setFunctions(new Config[] {function});
		Map<String, Object> services = new LinkedHashMap<>();
		services.put("service", new ServiceThree());
		NullPointerException exception = assertThrows(NullPointerException.class, () ->
			Factory.getInstance().build(config, services)
		);
		assertTrue(
			exception.getMessage() != null &&
			exception.getMessage().contains(ServiceThree.class.getName() + "::notExistingMethod"),
			String.valueOf(exception)
		);
	}

}
