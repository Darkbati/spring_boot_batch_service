package com.gilbert.spring_boot_batch_service.batch.partition;

import com.gilbert.spring_boot_batch_service.core.annotation.ServiceBatchJob;
import com.gilbert.spring_boot_batch_service.dto.BatchData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.dao.DataAccessException;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.batch.infrastructure.item.database.BeanPropertyItemSqlParameterSourceProvider;
import org.springframework.batch.infrastructure.item.database.JdbcBatchItemWriter;
import javax.sql.DataSource;

@Slf4j
@RequiredArgsConstructor
@Configuration
public class PartitionConfig {
    private final String JOB_NAME = "PartitionJob";
    private final String JOB_DESCRIPTION = "Partition Job";
    private final String JOB_FIRST_STEP = "PartitionMasterStep";
    private final String JOB_SUB_STEP = "PartitionWorker";
    private final String JOB_NEXT_STEP = "PartitionTaskletStep";

    private final org.springframework.batch.core.partition.Partitioner partitionMasterStep;
    private final PartitionWorker partitionWorker;
    private final TaskletStep taskletStep;

    private final TaskExecutor taskExecutor;
    private final PlatformTransactionManager transactionManager;
    private final DataSource dataSource;

    @ServiceBatchJob(name = JOB_NAME, description = JOB_DESCRIPTION)
    @Bean
    public Job partitionJob(JobRepository jobRepository, Step partitiopnMasterStep, Step partitiopnTaskletStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(partitiopnMasterStep)
                .next(partitiopnTaskletStep)
                .build();
    }

    @Bean
    public Step partitiopnMasterStep(JobRepository jobRepository, Step partitiopnWorkerStep) {
        return new StepBuilder(JOB_FIRST_STEP, jobRepository)
                .partitioner("partitionMaster", partitionMasterStep)
                .step(partitiopnWorkerStep)
                .gridSize(3)
                .taskExecutor(taskExecutor)
                .build();
    }

    @Bean
    public Step partitiopnWorkerStep(JobRepository jobRepository) {
        JdbcBatchItemWriter<BatchData> writer = new JdbcBatchItemWriter<>();
        writer.setDataSource(dataSource);
        writer.setSql("INSERT INTO " + PartitionWorker.PARTITION_TARGET_TABLE + " (id, name, processed) VALUES (:id, :name, :processed)");
        writer.setItemSqlParameterSourceProvider(new BeanPropertyItemSqlParameterSourceProvider<>());
        writer.afterPropertiesSet();
        return new StepBuilder(JOB_SUB_STEP, jobRepository)
                .<BatchData, BatchData>chunk(5, transactionManager)
                .faultTolerant().retryLimit(3).retry(DataAccessException.class)
                .skipLimit(10).skip(DataAccessException.class)
                .reader(partitionWorker)
                .writer(writer)
                .build();
    }

    @Bean
    public Step partitiopnTaskletStep(JobRepository jobRepository) {
        return new StepBuilder(JOB_NEXT_STEP, jobRepository)
                .tasklet(taskletStep)
                .build();
    }
}
