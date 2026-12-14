package se.example.batch.mq;

import jakarta.jms.Connection;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageConsumer;
import jakarta.jms.MessageProducer;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.StepContribution;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

@Component
public class MqTransferTasklet implements Tasklet {

    private static final Logger LOG = LoggerFactory.getLogger(MqTransferTasklet.class);

    private final ConnectionFactory connectionFactory;
    private final MqTransferProperties properties;

    public MqTransferTasklet(ConnectionFactory connectionFactory, MqTransferProperties properties) {
        this.connectionFactory = connectionFactory;
        this.properties = properties;
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) throws Exception {
        long transferred = 0;

        try (Connection connection = connectionFactory.createConnection();
             Session session = connection.createSession(Session.SESSION_TRANSACTED);
             MessageConsumer consumer = session.createConsumer(session.createQueue(properties.getSourceQueue()));
             MessageProducer producer = session.createProducer(session.createQueue(properties.getTargetQueue()))) {
            connection.start();

            while (transferred < properties.getMaxMessages()) {
                Message message = consumer.receive(properties.getReceiveTimeoutMs());
                if (message == null) {
                    break;
                }

                try {
                    producer.send(message);
                    session.commit();
                    transferred++;
                    contribution.incrementWriteCount(1);
                } catch (JMSException exception) {
                    rollback(session, exception);
                    throw exception;
                }
            }
        }

        LOG.info(
            "MQ transfer completed. Transferred {} message(s) from '{}' to '{}'.",
            transferred,
            properties.getSourceQueue(),
            properties.getTargetQueue()
        );
        return RepeatStatus.FINISHED;
    }

    private static void rollback(Session session, JMSException originalException) {
        try {
            session.rollback();
        } catch (JMSException rollbackException) {
            originalException.addSuppressed(rollbackException);
        }
    }
}
