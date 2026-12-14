package se.example.batch.mq;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class BatchJobConfiguration {

    @Bean
    public Job mqTransferJob(JobRepository jobRepository, Step mqTransferStep) {
        return new JobBuilder("mqTransferJob", jobRepository)
            .start(mqTransferStep)
            .build();
    }

    @Bean
    public Step mqTransferStep(
        JobRepository jobRepository,
        PlatformTransactionManager transactionManager,
        MqTransferTasklet mqTransferTasklet
    ) {
        return new StepBuilder("mqTransferStep", jobRepository)
            .tasklet(mqTransferTasklet, transactionManager)
            .build();
    }
}
