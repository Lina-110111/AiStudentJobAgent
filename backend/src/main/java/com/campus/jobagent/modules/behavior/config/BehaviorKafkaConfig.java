package com.campus.jobagent.modules.behavior.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.Map;

/**
 * 行为事件专用 KafkaTemplate。
 * <p>
 * 沿用 spring.kafka.* 的序列化与 bootstrap 配置，仅把“等待元数据/发送”
 * 的阻塞时间调短：Broker 不可用时让行为采集接口快速走本地特征计算降级，
 * 而不是被 Kafka 生产者默认的 max.block.ms=60s 拖慢。
 * 不修改全局 application.yml，也不影响通知模块自己的 Producer/Outbox。
 */
@Configuration
public class BehaviorKafkaConfig {

    @Bean(name = "behaviorKafkaTemplate")
    public KafkaTemplate<String, String> behaviorKafkaTemplate(KafkaProperties kafkaProperties) {
        Map<String, Object> properties = kafkaProperties.buildProducerProperties(null);
        // 事件已在业务表持久化，且特征处理按 event_id 幂等；
        // 本模板追求 broker 不可用时快速失败并走本地降级，因此关闭幂等生产与重试。
        properties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, false);
        properties.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 2000);
        properties.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 2500);
        properties.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 4000);
        properties.put(ProducerConfig.RETRIES_CONFIG, 0);
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(properties));
    }
}
