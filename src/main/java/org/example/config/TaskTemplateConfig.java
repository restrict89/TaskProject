package org.example.config;

import org.example.application.BackendTaskTemplateFactory;
import org.example.application.TaskTemplateFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class TaskTemplateConfig {
    @Bean
    public TaskTemplateFactory taskTemplateFactory() {
        return new BackendTaskTemplateFactory();
    }
}
