package org.burningwave.graph.service;

import org.burningwave.core.ManagedLogger;
import org.burningwave.graph.Context;

public class ServiceThree implements ManagedLogger {

	public void copyCurrentIteratedObject(Context data) {
		data.setCurrentIterationResult(data.getCurrentIteratedObject());
	}

	public void failOnSecondItem(Context data) {
		if (data.getCurrentIterationIndex() == 1) {
			throw new IllegalStateException("Failure on the item " + data.getCurrentIteratedObject());
		}
	}

}
