package workflow.web.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.tasks.DefaultTaskRegistryCreator;

@Configuration
public class WorkflowEngineConfiguration {
    @Bean
    public TaskRegistry taskRegistry() {
        return (new DefaultTaskRegistryCreator()).createRegistry();
    }
}