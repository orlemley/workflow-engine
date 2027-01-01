package workflow.web.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import workflow.engine.WorkflowEngine;
import workflow.engine.WorkflowEngineBuilder;
import workflow.engine.compilation.ValueCompiler;
import workflow.engine.hash.CompiledWorkflowHasher;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.database.CompiledValueJsonConverter;
import workflow.engine.state.database.DatabaseExecutionStateManager;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskRegistryBuilder;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import workflow.engine.task.tasks.DefaultTaskRegistryCreator;
import workflow.engine.task.tasks.httprequest.*;
import workflow.web.mappers.HttpTaskPolicyMapper;
import workflow.web.persistence.authorization.AuthorizationRepository;
import workflow.web.persistence.authorization.DatabaseAuthorizationRepository;
import workflow.web.persistence.space.DatabaseSpaceRepository;
import workflow.web.persistence.space.SpaceRepository;
import workflow.web.persistence.user.DatabaseUserRepository;
import workflow.web.persistence.user.UserRepository;
import workflow.web.persistence.workflow.DatabaseWorkflowDefinitionRepository;
import workflow.web.persistence.workflow.WorkflowDefinitionRepository;

import javax.sql.DataSource;
import java.time.Clock;

@Configuration
public class WorkflowEngineConfiguration {
    @Bean
    @Profile("desktop")
    public TaskRegistry desktopTaskRegistry(CloseableHttpClient httpClient, HttpTaskPolicyEnforcer httpTaskPolicyEnforcer) {
        return (new DefaultTaskRegistryCreator()).createRegistry(httpClient, httpTaskPolicyEnforcer);
    }

    @Bean
    @Profile("server")
    public TaskRegistry serverTaskRegistry(CloseableHttpClient httpClient, HttpTaskPolicyEnforcer httpTaskPolicyEnforcer) {
        TaskRegistry defaultTaskRegistry = new DefaultTaskRegistryCreator().createRegistry(httpClient, httpTaskPolicyEnforcer);

        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder();

        for (TaskTypeRegistration<?, ?> registration : defaultTaskRegistry.getRegistrations()) {
            String taskTypeName = registration.getType().getName();

            if (taskTypeName.equals("file.read") || taskTypeName.equals("file.write")) {
                continue;
            }

            taskRegistryBuilder.register(registration);
        }

        return taskRegistryBuilder.buildTaskRegistry();
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public CompiledWorkflowHasher compiledWorkflowHasher() {
        return new CompiledWorkflowHasher();
    }

    @Bean
    public CompiledValueJsonConverter compiledValueJsonConverter() {
        return new CompiledValueJsonConverter();
    }

    @Bean
    public ExecutionStateManager executionStateManager(DataSource dataSource, ObjectMapper objectMapper, Clock clock,CompiledWorkflowHasher compiledWorkflowHasher, CompiledValueJsonConverter compiledValueJsonConverter) {
        return new DatabaseExecutionStateManager(dataSource, objectMapper, clock, compiledWorkflowHasher, compiledValueJsonConverter);
    }

    @Bean(destroyMethod = "close")
    public WorkflowEngine workflowEngine (ExecutionStateManager executionStateManager, TaskRegistry taskRegistry) {
        WorkflowEngineBuilder workflowEngineBuilder =
                new WorkflowEngineBuilder()
                        .withExecutionStateManager(executionStateManager)
                        .withTaskRegistry(taskRegistry);

        return workflowEngineBuilder.buildWorkflowEngine();
    }

    @Bean
    public WorkflowDefinitionRepository workflowDefinitionRepository(DataSource dataSource, ObjectMapper objectMapper, Clock clock) {
        return new DatabaseWorkflowDefinitionRepository(dataSource, objectMapper, clock);
    }

    @Bean
    public UserRepository userRepository(DataSource dataSource) {
        return new DatabaseUserRepository(dataSource);
    }

    @Bean
    public AuthorizationRepository authorizationRepository(DataSource dataSource) {
        return new DatabaseAuthorizationRepository(dataSource);
    }

    @Bean
    public SpaceRepository spaceRepository(DataSource dataSource) {
        return new DatabaseSpaceRepository(dataSource);
    }
}