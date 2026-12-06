/*
 * Copyright 2017-2024 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.data.web;

import static org.assertj.core.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.core.SpringProperties;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.data.web.ProjectingJackson2HttpMessageConverterUnitTests.SampleInterface;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

/**
 * Unit tests for {@link ProxyingHandlerMethodArgumentResolver}.
 *
 * @author Oliver Gierke
 * @soundtrack Karlijn Langendijk & Sönke Meinen - Englishman In New York (Sting,
 *             https://www.youtube.com/watch?v=O7LZsqrnaaA)
 */
public class ProxyingHandlerMethodArgumentResolverUnitTests {

	ProxyingHandlerMethodArgumentResolver resolver = new ProxyingHandlerMethodArgumentResolver(
			() -> new DefaultConversionService(), true);

	@Test // DATACMNS-776
	void supportAnnotatedInterface() throws Exception {

		var method = Controller.class.getMethod("with", AnnotatedInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // DATACMNS-776
	void supportsUnannotatedInterfaceFromUserPackage() throws Exception {

		var method = Controller.class.getMethod("with", SampleInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isTrue();
	}

	@Test // DATACMNS-776
	void doesNotSupportUnannotatedInterfaceFromSpringNamespace() throws Exception {

		var method = Controller.class.getMethod("with", UnannotatedInterface.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // DATACMNS-776
	void doesNotSupportCoreJavaType() throws Exception {

		var method = Controller.class.getMethod("with", List.class);
		var parameter = new MethodParameter(method, 0);

		assertThat(resolver.supportsParameter(parameter)).isFalse();
	}

	@Test // GH-3495
	void limitsCollectionSizeWhenBindingRequestParameters() throws Exception {

		var request = new MockHttpServletRequest();
		request.addParameter("name", "Dave");
		request.addParameter("items[" + MapDataBinder.DEFAULT_COLLECTION_LIMIT + "]", "value");

		var payload = createPayload(resolver, request);

		assertThat(payload.getName()).isEqualTo("Dave");
		assertThat(payload.getItems()).isNullOrEmpty();
	}

	@Test // GH-3495
	void bindsCollectionWithinDefaultSizeLimit() throws Exception {

		var request = new MockHttpServletRequest();
		request.addParameter("items[" + (MapDataBinder.DEFAULT_COLLECTION_LIMIT - 1) + "]", "value");

		var payload = createPayload(resolver, request);

		assertThat(payload.getItems()).hasSize(MapDataBinder.DEFAULT_COLLECTION_LIMIT);
	}

	@Test // GH-3495
	void considersCollectionSizeLimitConfiguredViaSpringProperties() throws Exception {

		try {

			SpringProperties.setProperty(ProxyingHandlerMethodArgumentResolver.COLLECTION_SIZE_LIMIT_PARAM, "10");

			var limitedResolver = new ProxyingHandlerMethodArgumentResolver(() -> new DefaultConversionService(), true);

			var withinLimit = new MockHttpServletRequest();
			withinLimit.addParameter("items[9]", "value");

			assertThat(createPayload(limitedResolver, withinLimit).getItems()).hasSize(10);

			var beyondLimit = new MockHttpServletRequest();
			beyondLimit.addParameter("items[10]", "value");

			assertThat(createPayload(limitedResolver, beyondLimit).getItems()).isNullOrEmpty();

		} finally {
			SpringProperties.setProperty(ProxyingHandlerMethodArgumentResolver.COLLECTION_SIZE_LIMIT_PARAM, null);
		}
	}

	private static CollectionPayload createPayload(ProxyingHandlerMethodArgumentResolver resolver,
			MockHttpServletRequest request) throws Exception {

		var method = Controller.class.getMethod("with", CollectionPayload.class);
		var parameter = new MethodParameter(method, 0);

		return (CollectionPayload) resolver.createAttribute("payload", parameter, null, new ServletWebRequest(request));
	}

	@ProjectedPayload
	interface AnnotatedInterface {}

	interface UnannotatedInterface {}

	@ProjectedPayload
	public interface CollectionPayload {

		String getName();

		List<Object> getItems();
	}

	interface Controller {

		void with(AnnotatedInterface param);

		void with(UnannotatedInterface param);

		void with(SampleInterface param);

		void with(List<Object> param);

		void with(CollectionPayload param);
	}
}
