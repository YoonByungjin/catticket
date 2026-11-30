package com.catticket.performance;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import com.catticket.auth.AuthSessionService;
import com.catticket.common.config.CatticketProperties;
import com.catticket.common.config.JacksonConfig;
import com.catticket.common.security.SecurityConfig;

/**
 * API-07 GET /api/map-config（03 の API-07、06 の 4.1）。キーはテスト用の偽の値だけを使う。
 */
class MapConfigWebMvcTest {

	private static final String NULL_KEY = "{\"apiKey\":null}";

	/** googleMaps だけを持つ設定（ほかの項目は API-07 で使わない） */
	static CatticketProperties props(CatticketProperties.GoogleMaps googleMaps) {
		return new CatticketProperties(null, null, null, null, null, googleMaps, null, null, null, null);
	}

	@Nested
	@WebMvcTest(controllers = PerformanceController.class)
	@Import({ SecurityConfig.class, JacksonConfig.class, WithKey.Config.class })
	class WithKey {

		@TestConfiguration
		static class Config {

			@Bean
			CatticketProperties testProperties() {
				return props(new CatticketProperties.GoogleMaps("  test-maps-key "));
			}

		}

		@Autowired
		MockMvc mvc;

		@MockitoBean
		AuthSessionService authSessionService;

		// PerformanceController の依存。API-07 では呼ばない
		@MockitoBean
		PerformanceService performanceService;

		@Test
		void returnsStrippedKeyWithoutLoginOrCsrf() throws Exception {
			// 未ログイン・CSRF のトークンなしでも 200（GET は permitAll。06 の 3.4）。lang は受け取らず無視する
			mvc.perform(get("/api/map-config").param("lang", "xx"))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json("{\"apiKey\":\"test-maps-key\"}", JsonCompareMode.STRICT))
				// キャッシュの指定はしない（Spring Security の既定のまま）
				.andExpect(header().string("Cache-Control", "no-cache, no-store, max-age=0, must-revalidate"));
		}

		@Test
		void returnsJsonEvenWhenXmlIsAccepted() throws Exception {
			mvc.perform(get("/api/map-config").accept(MediaType.APPLICATION_XML))
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.apiKey").value("test-maps-key"));
		}

		@Test
		void otherMethodsAreNotAllowed() throws Exception {
			mvc.perform(post("/api/map-config").with(csrf()))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
		}

	}

	@Nested
	@WebMvcTest(controllers = PerformanceController.class)
	@Import({ SecurityConfig.class, JacksonConfig.class, BlankKey.Config.class })
	class BlankKey {

		@TestConfiguration
		static class Config {

			@Bean
			CatticketProperties testProperties() {
				return props(new CatticketProperties.GoogleMaps(" \t "));
			}

		}

		@Autowired
		MockMvc mvc;

		@MockitoBean
		AuthSessionService authSessionService;

		// PerformanceController の依存。API-07 では呼ばない
		@MockitoBean
		PerformanceService performanceService;

		@Test
		void blankKeyIsNull() throws Exception {
			mvc.perform(get("/api/map-config"))
				.andExpect(status().isOk())
				.andExpect(content().json(NULL_KEY, JsonCompareMode.STRICT));
		}

	}

	@Nested
	@WebMvcTest(controllers = PerformanceController.class)
	@Import({ SecurityConfig.class, JacksonConfig.class, NoGoogleMaps.Config.class })
	class NoGoogleMaps {

		@TestConfiguration
		static class Config {

			@Bean
			CatticketProperties testProperties() {
				return props(null);
			}

		}

		@Autowired
		MockMvc mvc;

		@MockitoBean
		AuthSessionService authSessionService;

		// PerformanceController の依存。API-07 では呼ばない
		@MockitoBean
		PerformanceService performanceService;

		@Test
		void missingSectionIsNull() throws Exception {
			mvc.perform(get("/api/map-config"))
				.andExpect(status().isOk())
				.andExpect(content().json(NULL_KEY, JsonCompareMode.STRICT));
		}

	}

	/** テストの設定（src/test/resources/config/application.yml）ではキーが空 ""（06 の 7.2） */
	@Nested
	@WebMvcTest(controllers = PerformanceController.class)
	@Import({ SecurityConfig.class, JacksonConfig.class, EmptyKeyFromTestConfig.Config.class })
	class EmptyKeyFromTestConfig {

		// @WebMvcTest では @ConfigurationPropertiesScan の Bean が作られないので、設定から作らせる
		@TestConfiguration
		@EnableConfigurationProperties(CatticketProperties.class)
		static class Config {

		}

		@Autowired
		MockMvc mvc;

		@MockitoBean
		AuthSessionService authSessionService;

		// PerformanceController の依存。API-07 では呼ばない
		@MockitoBean
		PerformanceService performanceService;

		@Test
		void emptyKeyIsNull() throws Exception {
			mvc.perform(get("/api/map-config"))
				.andExpect(status().isOk())
				.andExpect(content().json(NULL_KEY, JsonCompareMode.STRICT));
		}

	}

}
