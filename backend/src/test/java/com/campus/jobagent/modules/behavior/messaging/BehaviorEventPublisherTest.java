package com.campus.jobagent.modules.behavior.messaging;

import com.campus.jobagent.modules.behavior.service.BehaviorFeatureProcessor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BehaviorEventPublisherTest {

    private static final String TOPIC = "jobagent.behavior-event";

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private BehaviorFeatureProcessor processor;
    @Mock
    private PlatformTransactionManager transactionManager;
    @Mock
    private TransactionStatus transactionStatus;

    private BehaviorEventPublisher publisher;
    private BehaviorEventMessage message;

    @BeforeEach
    void setUp() {
        publisher = new BehaviorEventPublisher(
                kafkaTemplate, objectMapper, processor, transactionManager, TOPIC, 1000L);
        message = new BehaviorEventMessage(
                "event-1", 9L, "SEARCH_JOB", "SEARCH", null,
                "Java", "成都", "后端开发", "TEST");
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldSendToKafkaWithoutStartingFallbackTransaction() throws Exception {
        when(objectMapper.writeValueAsString(message)).thenReturn("payload");
        SendResult<String, String> sendResult = mock(SendResult.class);
        when(kafkaTemplate.send(TOPIC, "9", "payload"))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        publisher.publish(message);

        verify(kafkaTemplate).send(TOPIC, "9", "payload");
        verifyNoInteractions(processor, transactionManager);
    }

    @Test
    void shouldRunAsyncSendFallbackInNewTransaction() throws Exception {
        when(objectMapper.writeValueAsString(message)).thenReturn("payload");
        when(kafkaTemplate.send(TOPIC, "9", "payload"))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));
        stubNewTransaction();
        when(processor.process(message, "local-send-fallback")).thenReturn(true);

        publisher.publish(message);

        verify(processor, timeout(1000)).process(message, "local-send-fallback");
        verify(transactionManager, timeout(1000)).commit(transactionStatus);
        verifyRequiresNewTransaction();
        verify(transactionManager, never()).rollback(any(TransactionStatus.class));
    }

    @Test
    void shouldRunSubmitFailureFallbackInNewTransaction() throws Exception {
        when(objectMapper.writeValueAsString(message)).thenReturn("payload");
        when(kafkaTemplate.send(TOPIC, "9", "payload"))
                .thenThrow(new RuntimeException("submit failed"));
        stubNewTransaction();
        when(processor.process(message, "local-submit-fallback")).thenReturn(true);

        publisher.publish(message);

        verify(processor).process(message, "local-submit-fallback");
        verify(transactionManager).commit(transactionStatus);
        verifyRequiresNewTransaction();
    }

    @Test
    void shouldRollbackFallbackTransactionWhenLocalProcessingFails() throws Exception {
        when(objectMapper.writeValueAsString(message))
                .thenThrow(new JsonProcessingException("serialize failed") {
                });
        stubNewTransaction();
        when(processor.process(message, "local-serialize-fallback"))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class, () -> publisher.publish(message));

        verify(transactionManager).rollback(transactionStatus);
        verify(transactionManager, never()).commit(any(TransactionStatus.class));
        verifyNoInteractions(kafkaTemplate);
    }

    private void stubNewTransaction() {
        when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(transactionStatus);
    }

    private void verifyRequiresNewTransaction() {
        ArgumentCaptor<TransactionDefinition> captor =
                ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transactionManager).getTransaction(captor.capture());
        assertEquals(TransactionDefinition.PROPAGATION_REQUIRES_NEW,
                captor.getValue().getPropagationBehavior());
    }
}
