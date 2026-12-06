package dev.sdktui.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.sdktui.store.ConfigStore;
import dev.sdktui.store.JdkStore;
import dev.sdktui.store.JsonFiles;
import dev.sdktui.store.Paths;
import dev.sdktui.store.ToolStore;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(SdktuiProperties.class)
public class AppConfig {

    @Bean
    public JsonMapper jsonMapper() {
        return JsonMapper.builder().build();
    }

    @Bean
    public JsonFiles jsonFiles(JsonMapper mapper) {
        return new JsonFiles(mapper);
    }

    @Bean
    public Paths paths(SdktuiProperties properties) {
        return new Paths(properties.home());
    }

    @Bean
    public ConfigStore configStore(Paths paths, JsonFiles json) {
        return new ConfigStore(paths, json);
    }

    @Bean
    public JdkStore jdkStore(Paths paths, JsonFiles json) {
        return new JdkStore(paths, json);
    }

    @Bean
    public ToolStore toolStore(Paths paths, JsonFiles json) {
        return new ToolStore(paths, json);
    }
}
