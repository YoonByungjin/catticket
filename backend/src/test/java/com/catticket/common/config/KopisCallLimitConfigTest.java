package com.catticket.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySource;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.SimpleCommandLinePropertySource;
import org.springframework.core.io.ClassPathResource;

import com.catticket.common.config.CatticketProperties.Kopis;
import com.catticket.common.config.CatticketProperties.Kopis.CallLimit;

/**
 * KOPIS の上限の設定（06 の 8.1。05 の 3.5）。Spring を起動せずに YAML を読み、プロファイルなしの既定が開発の値であることを固定する。
 */
class KopisCallLimitConfigTest {

	private static List<PropertySource<?>> load(String file) throws IOException {
		return new YamlPropertySourceLoader().load(file, new ClassPathResource(file));
	}

	// 後に足したファイルほど優先する（Spring のプロファイルの重ね方と同じ）
	private static Kopis bind(String... files) throws IOException {
		return bind(new String[0], files);
	}

	// 起動のオプション（コマンドの引数）はファイルより優先されるので一番前に置く（06 の 8.1、D-13）
	private static Kopis bind(String[] args, String... files) throws IOException {
		MutablePropertySources sources = new MutablePropertySources();
		for (String file : files) {
			for (PropertySource<?> source : load(file)) {
				sources.addFirst(source);
			}
		}
		if (args.length > 0) {
			sources.addFirst(new SimpleCommandLinePropertySource(args));
		}
		Iterable<ConfigurationPropertySource> attached = ConfigurationPropertySources.from(sources);
		List<ConfigurationPropertySource> list = new ArrayList<>();
		attached.forEach(list::add);
		return new Binder(list).bind("catticket.kopis", Kopis.class).get();
	}

	@Test
	void defaultIsTheDevelopmentLimit() throws IOException {
		Kopis kopis = bind("application.yml");

		assertThat(kopis.intervalMin()).isEqualTo(Duration.ofSeconds(15));
		assertThat(kopis.intervalMax()).isEqualTo(Duration.ofSeconds(30));
		assertThat(kopis.callLimit()).isEqualTo(new CallLimit(20, 4, 2, 2, 1));
	}

	@Test
	void prodProfileIsTheProductionLimit() throws IOException {
		Kopis kopis = bind("application.yml", "application-prod.yml");

		// 間隔は本番も開発も同じ
		assertThat(kopis.intervalMin()).isEqualTo(Duration.ofSeconds(15));
		assertThat(kopis.intervalMax()).isEqualTo(Duration.ofSeconds(30));
		assertThat(kopis.callLimit()).isEqualTo(new CallLimit(60, 22, 4, 4, 3));
		// 本番の設定は上限だけを変える
		assertThat(kopis.baseUrl()).isEqualTo("http://www.kopis.or.kr/openApi/restful");
	}

	@Test
	void commandLineOverridesOnlyPerRunForTheFortyStep() throws IOException {
		Kopis kopis = bind(new String[] { "--catticket.kopis.call-limit.per-run=40" }, "application.yml",
				"application-prod.yml");

		// 40 の段は per-run だけを変え、後ろのステップの上限は本番のまま
		assertThat(kopis.callLimit()).isEqualTo(new CallLimit(40, 22, 4, 4, 3));
	}

	@Test
	void commandLineOverridesAllFiveForTheTwentyStep() throws IOException {
		Kopis kopis = bind(new String[] { "--catticket.kopis.call-limit.per-run=20", "--catticket.kopis.call-limit.s2=4",
				"--catticket.kopis.call-limit.s3=2", "--catticket.kopis.call-limit.s4=2",
				"--catticket.kopis.call-limit.s6=1" }, "application.yml", "application-prod.yml");

		assertThat(kopis.callLimit()).isEqualTo(new CallLimit(20, 4, 2, 2, 1));
	}

}
