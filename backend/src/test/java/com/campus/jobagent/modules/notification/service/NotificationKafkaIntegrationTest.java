/*
 * 【实时通信与消息队列模块】Kafka 链路集成测试
 * 功能：在真实 Kafka 环境下验证通知投递与多消费组广播。
 * 逻辑：覆盖多分区写入、多个消费组各自收到同一消息（模拟多实例广播），以及同一用户的消息按分区键保持顺序。
 */
package com.campus.jobagent.modules.notification.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.campus.jobagent.modules.notification.entity.NotificationOutbox;
import com.campus.jobagent.modules.notification.enums.OutboxStatus;
import com.campus.jobagent.modules.notification.mapper.NotificationOutboxMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 使用真实嵌入式 Kafka Broker 验证生产确认、分区顺序和独立消费组广播。 */
@SpringJUnitConfig(NotificationKafkaIntegrationTest.TestConfig.class)
@EmbeddedKafka(partitions = 3, topics = NotificationKafkaIntegrationTest.TOPIC, kraft = true)
class NotificationKafkaIntegrationTest {

    static final String TOPIC = "jobagent.notification.test";

    @BeforeAll
    static void initTable() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "notification-kafka-it");
        TableInfoHelper.initTableInfo(assistant, NotificationOutbox.class);
    }

    @Test
    void dispatcherWaitsForBrokerAckAndSeparateGroupsReceiveOrderedEvents(
            @Autowired EmbeddedKafkaBroker broker) throws Exception {
        NotificationOutboxMapper outboxMapper = mock(NotificationOutboxMapper.class);
        NotificationOutbox first = outbox(1L, "event-1", "7");
        NotificationOutbox second = outbox(2L, "event-2", "7");
        when(outboxMapper.selectDispatchable(any(), eq(50))).thenReturn(List.of(first, second));
        when(outboxMapper.claim(anyLong(), any(), any(), anyString())).thenReturn(1);

        Map<String, Object> producerProps = KafkaTestUtils.producerProps(broker);
        producerProps.put(ProducerConfig.ACKS_CONFIG, "all");
        producerProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        producerProps.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1);
        producerProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        producerProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        DefaultKafkaProducerFactory<String, String> producerFactory =
                new DefaultKafkaProducerFactory<>(producerProps);
        KafkaTemplate<String, String> kafkaTemplate = new KafkaTemplate<>(producerFactory);
        NotificationOutboxDispatcher dispatcher = new NotificationOutboxDispatcher(
                outboxMapper, kafkaTemplate, "instance-a", 50, 5, 10, 60, 2, 300);

        try {
            assertEquals(2, dispatcher.dispatchPending());
            verify(outboxMapper, times(2)).update(eq(null), any());

            List<ConsumerRecord<String, String>> firstInstance = consumeTwo(broker, "instance-a");
            List<ConsumerRecord<String, String>> secondInstance = consumeTwo(broker, "instance-b");
            assertOrdered(firstInstance);
            assertOrdered(secondInstance);
        } finally {
            producerFactory.destroy();
        }
    }

    private List<ConsumerRecord<String, String>> consumeTwo(EmbeddedKafkaBroker broker, String groupId) {
        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(groupId, "true", broker);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        DefaultKafkaConsumerFactory<String, String> consumerFactory =
                new DefaultKafkaConsumerFactory<>(consumerProps);
        try (Consumer<String, String> consumer = consumerFactory.createConsumer()) {
            consumer.subscribe(List.of(TOPIC));
            ConsumerRecords<String, String> records = KafkaTestUtils.getRecords(
                    consumer, Duration.ofSeconds(20), 2);
            List<ConsumerRecord<String, String>> result = new ArrayList<>();
            records.forEach(result::add);
            assertEquals(2, result.size());
            return result;
        }
    }

    private void assertOrdered(List<ConsumerRecord<String, String>> records) {
        assertEquals("7", records.get(0).key());
        assertEquals("7", records.get(1).key());
        assertEquals(records.get(0).partition(), records.get(1).partition());
        assertTrue(records.get(0).offset() < records.get(1).offset());
        assertEquals("payload-event-1", records.get(0).value());
        assertEquals("payload-event-2", records.get(1).value());
    }

    private NotificationOutbox outbox(long id, String eventId, String recipientId) {
        NotificationOutbox outbox = new NotificationOutbox();
        outbox.setId(id);
        outbox.setEventId(eventId);
        outbox.setTopic(TOPIC);
        outbox.setPartitionKey(recipientId);
        outbox.setPayload("payload-" + eventId);
        outbox.setStatus(OutboxStatus.PENDING);
        outbox.setRetryCount(0);
        outbox.setNextRetryAt(LocalDateTime.now());
        return outbox;
    }

    @Configuration(proxyBeanMethods = false)
    static class TestConfig {
    }
}
