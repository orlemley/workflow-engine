package workflow.engine.task.tasks;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import workflow.engine.compilation.ValueCompiler;
import workflow.engine.execution.DefaultTaskFailureClassifier;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskRegistryBuilder;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import workflow.engine.task.tasks.httprequest.*;
import workflow.engine.task.tasks.jsoncreate.*;
import workflow.engine.task.tasks.jsonextract.*;
import workflow.engine.task.tasks.printmessage.*;
import workflow.engine.task.tasks.readfile.*;
import workflow.engine.task.tasks.writefile.*;

import java.net.http.HttpClient;

public class DefaultTaskRegistryCreator {
    public TaskRegistry createRegistry() {
        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder();

        taskRegistryBuilder = registerInto(taskRegistryBuilder);

        return taskRegistryBuilder.buildTaskRegistry();
    }

    public TaskRegistry createRegistry(CloseableHttpClient httpClient, HttpTaskPolicyEnforcer httpTaskPolicyEnforcer) {
        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder();

        registerNonManagedInto(taskRegistryBuilder);

        taskRegistryBuilder.register(
                new TaskTypeRegistration<HttpRequestTaskInput, HttpRequestTaskOutput>(
                        new TaskType("http.request", 1),
                        HttpRequestTaskSchema.getInputSchema(),
                        HttpRequestTaskSchema.getOutputSchema(),
                        new HttpRequestTaskInputCompiler(HttpRequestTaskSchema.getInputSchema(), new ValueCompiler()),
                        new HttpRequestTaskInputMapper(),
                        new HttpRequestTaskOutputMapper(),
                        new HttpRequestTaskAttemptExecutor(httpClient, httpTaskPolicyEnforcer),
                        new HttpRequestTaskFailureClassifier()
                )
        );

        return taskRegistryBuilder.buildTaskRegistry();
    }

    public TaskRegistry createRegistryWithoutManagedDependencies() {
        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder();

        taskRegistryBuilder = registerNonManagedInto(taskRegistryBuilder);

        return taskRegistryBuilder.buildTaskRegistry();
    }

    public TaskRegistryBuilder registerInto(TaskRegistryBuilder taskRegistryBuilder) {
        registerNonManagedInto(taskRegistryBuilder);

        // Task policy enforcer shared between two arguments passed to the HttpRequestTaskAttemptExecutor
        HttpTaskPolicyEnforcer httpTaskPolicyEnforcer = new HttpTaskPolicyEnforcer(HttpTaskPolicy.unrestricted());

        taskRegistryBuilder.register(
                new TaskTypeRegistration<HttpRequestTaskInput, HttpRequestTaskOutput>(
                        new TaskType("http.request", 1),
                        HttpRequestTaskSchema.getInputSchema(),
                        HttpRequestTaskSchema.getOutputSchema(),
                        new HttpRequestTaskInputCompiler(HttpRequestTaskSchema.getInputSchema(), new ValueCompiler()),
                        new HttpRequestTaskInputMapper(),
                        new HttpRequestTaskOutputMapper(),
                        new HttpRequestTaskAttemptExecutor(
                            HttpClients.custom()
                                    .setConnectionManager(
                                            PoolingHttpClientConnectionManagerBuilder.create()
                                            .setDnsResolver(new HttpTaskDnsResolver(httpTaskPolicyEnforcer))
                                            .build()
                                    )
                                    .disableRedirectHandling()
                                    .disableAutomaticRetries()
                                    .disableCookieManagement()
                                    .build(),
                                httpTaskPolicyEnforcer
                        ),
                        new HttpRequestTaskFailureClassifier()
                )
        );

        return taskRegistryBuilder;
    }

    public TaskRegistryBuilder registerNonManagedInto(TaskRegistryBuilder taskRegistryBuilder) {
        taskRegistryBuilder.register(
                new TaskTypeRegistration<PrintMessageTaskInput, PrintMessageTaskOutput>(
                        new TaskType("print.message", 1),
                        PrintMessageTaskSchema.getInputSchema(),
                        PrintMessageTaskSchema.getOutputSchema(),
                        new PrintMessageTaskInputCompiler(PrintMessageTaskSchema.getInputSchema(), new ValueCompiler()),
                        new PrintMessageTaskInputMapper(),
                        new PrintMessageTaskOutputMapper(),
                        new PrintMessageTaskAttemptExecutor(),
                        new DefaultTaskFailureClassifier<>()
                )
        );

        taskRegistryBuilder.register(
                new TaskTypeRegistration<ReadFileTaskInput, ReadFileTaskOutput>(
                        new TaskType("file.read", 1),
                        ReadFileTaskSchema.getInputSchema(),
                        ReadFileTaskSchema.getOutputSchema(),
                        new ReadFileTaskInputCompiler(ReadFileTaskSchema.getInputSchema(), new ValueCompiler()),
                        new ReadFileTaskInputMapper(),
                        new ReadFileTaskOutputMapper(),
                        new ReadFileTaskAttemptExecutor(),
                        new ReadFileTaskFailureClassifier()
                )
        );

        taskRegistryBuilder.register(
                new TaskTypeRegistration<WriteFileTaskInput, WriteFileTaskOutput>(
                        new TaskType("file.write", 1),
                        WriteFileTaskSchema.getInputSchema(),
                        WriteFileTaskSchema.getOutputSchema(),
                        new WriteFileTaskInputCompiler(WriteFileTaskSchema.getInputSchema(), new ValueCompiler()),
                        new WriteFileTaskInputMapper(),
                        new WriteFileTaskOutputMapper(),
                        new WriteFileTaskAttemptExecutor(),
                        new WriteFileTaskFailureClassifier()
                )
        );

        taskRegistryBuilder.register(
                new TaskTypeRegistration<JsonExtractTaskInput, JsonExtractTaskOutput>(
                        new TaskType("json.extract", 1),
                        JsonExtractTaskSchema.getInputSchema(),
                        JsonExtractTaskSchema.getOutputSchema(),
                        new JsonExtractTaskInputCompiler(JsonExtractTaskSchema.getInputSchema(), new ValueCompiler()),
                        new JsonExtractTaskInputMapper(),
                        new JsonExtractTaskOutputMapper(),
                        new JsonExtractTaskAttemptExecutor(new ObjectMapper()),
                        new JsonExtractTaskFailureClassifier()
                )
        );

        taskRegistryBuilder.register(
                new TaskTypeRegistration<JsonCreateTaskInput, JsonCreateTaskOutput>(
                        new TaskType("json.create", 1),
                        JsonCreateTaskSchema.getInputSchema(),
                        JsonCreateTaskSchema.getOutputSchema(),
                        new JsonCreateTaskInputCompiler(JsonCreateTaskSchema.getInputSchema(), new ValueCompiler()),
                        new JsonCreateTaskInputMapper(),
                        new JsonCreateTaskOutputMapper(),
                        new JsonCreateTaskAttemptExecutor(new ObjectMapper()),
                        new JsonCreateTaskFailureClassifier()
                )
        );

        return taskRegistryBuilder;
    }
}