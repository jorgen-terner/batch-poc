package se.example.batch.mq;

import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.Message;
import jakarta.jms.MessageConsumer;
import jakarta.jms.MessageProducer;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MqTransferTaskletTest {

    private ConnectionFactory connectionFactory;
    private Connection connection;
    private Session session;
    private MessageConsumer consumer;
    private MessageProducer producer;
    private MqTransferProperties properties;

    @BeforeEach
    void setUp() throws Exception {
        connectionFactory = mock(ConnectionFactory.class);
        connection = mock(Connection.class);
        session = mock(Session.class);
        consumer = mock(MessageConsumer.class);
        producer = mock(MessageProducer.class);
        Queue sourceQueue = mock(Queue.class);
        Queue targetQueue = mock(Queue.class);

        when(connectionFactory.createConnection()).thenReturn(connection);
        when(connection.createSession(Session.SESSION_TRANSACTED)).thenReturn(session);
        when(session.createQueue("INPUT.QUEUE")).thenReturn(sourceQueue);
        when(session.createQueue("OUTPUT.QUEUE")).thenReturn(targetQueue);
        when(session.createConsumer(sourceQueue)).thenReturn(consumer);
        when(session.createProducer(targetQueue)).thenReturn(producer);

        properties = new MqTransferProperties();
        properties.setSourceQueue("INPUT.QUEUE");
        properties.setTargetQueue("OUTPUT.QUEUE");
        properties.setReceiveTimeoutMs(50);
        properties.setMaxMessages(2);
    }

    @Test
    void transfersMessagesInOneTransactedSession() throws Exception {
        Message first = mock(Message.class);
        Message second = mock(Message.class);
        when(consumer.receive(50)).thenReturn(first, second);

        RepeatStatus status = tasklet().execute(mock(StepContribution.class), null);

        assertThat(status).isEqualTo(RepeatStatus.FINISHED);
        verify(producer).send(first);
        verify(producer).send(second);
        verify(session, org.mockito.Mockito.times(2)).commit();
        verify(session, never()).rollback();
        verify(connection).close();
    }

    @Test
    void rollsBackSourceMessageWhenTargetSendFails() throws Exception {
        Message message = mock(Message.class);
        when(consumer.receive(50)).thenReturn(message);
        doThrow(new jakarta.jms.JMSException("send failed")).when(producer).send(message);

        assertThatThrownBy(() -> tasklet().execute(mock(StepContribution.class), null))
            .isInstanceOf(jakarta.jms.JMSException.class)
            .hasMessageContaining("send failed");

        verify(session).rollback();
        verify(session, never()).commit();
    }

    private Tasklet tasklet() {
        return new MqTransferTasklet(connectionFactory, properties);
    }
}
