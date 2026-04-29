package com.showcase.platform.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Bean public NewTopic financeTopic()   { return TopicBuilder.name("finance.events").partitions(3).replicas(1).build(); }
    @Bean public NewTopic commerceTopic()  { return TopicBuilder.name("commerce.events").partitions(3).replicas(1).build(); }
    @Bean public NewTopic healthTopic()    { return TopicBuilder.name("health.events").partitions(3).replicas(1).build(); }
    @Bean public NewTopic logisticsTopic() { return TopicBuilder.name("logistics.events").partitions(3).replicas(1).build(); }
    @Bean public NewTopic dlqTopic()       { return TopicBuilder.name("platform.dlq").partitions(1).replicas(1).build(); }
}
