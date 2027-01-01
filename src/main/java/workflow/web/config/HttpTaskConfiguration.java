package workflow.web.config;

import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import workflow.engine.task.tasks.httprequest.HttpTaskDnsResolver;
import workflow.engine.task.tasks.httprequest.HttpTaskPolicy;
import workflow.engine.task.tasks.httprequest.HttpTaskPolicyEnforcer;
import workflow.web.mappers.HttpTaskPolicyMapper;

@Configuration
public class HttpTaskConfiguration {
    @Bean
    @Profile("desktop")
    public HttpTaskPolicy desktopHttpTaskPolicy() {
        return HttpTaskPolicy.unrestricted();
    }

    @Bean
    @Profile("server")
    public HttpTaskPolicy serverHttpTaskPolicy(HttpTaskPolicyConfigurationProperties httpTaskPolicyConfigurationProperties, HttpTaskPolicyMapper httpTaskPolicyMapper) {
        return httpTaskPolicyMapper.convertToHttpTaskPolicy(httpTaskPolicyConfigurationProperties);
    }

    @Bean
    public HttpTaskPolicyEnforcer httpTaskPolicyEnforcer(HttpTaskPolicy httpTaskPolicy) {
        return new HttpTaskPolicyEnforcer(httpTaskPolicy);
    }

    @Bean(destroyMethod = "close")
    public CloseableHttpClient httpTaskClient(HttpTaskPolicyEnforcer httpTaskPolicyEnforcer) {
        return HttpClients.custom()
                .setConnectionManager(
                        PoolingHttpClientConnectionManagerBuilder.create()
                                .setDnsResolver(new HttpTaskDnsResolver(httpTaskPolicyEnforcer))
                                .build()
                )
                .disableRedirectHandling()
                .disableAutomaticRetries()
                .disableCookieManagement()
                .build();
    }
}