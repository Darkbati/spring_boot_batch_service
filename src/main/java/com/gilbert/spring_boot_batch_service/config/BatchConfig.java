package com.gilbert.spring_boot_batch_service.config;

import com.gilbert.spring_boot_batch_service.core.multipleExecutor.MultipleExecutionFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.batch.core.configuration.JobRegistry;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@EnableAsync
@RequiredArgsConstructor
@Configuration
public class BatchConfig {
    private final ThreadPoolTaskExecutor threadPoolTaskExecutor;

    @Bean
    public JobRegistry jobRegistry() {
        return new MapJobRegistry();
    }

    @Bean
    public JobLauncher jobLauncher(JobRepository jobRepository) {
        // Synchronous launcher: /execution/sync must return only after the job
        // finishes. Asynchrony is provided by @Async on asyncLaunch instead.
        // (The previous TaskExecutorJobLauncher made "sync" return STARTED
        // immediately and raced with the isRunning guard.)
        TaskExecutorJobLauncher jobLauncher = new TaskExecutorJobLauncher();
        jobLauncher.setJobRepository(jobRepository);
        jobLauncher.setTaskExecutor(new SyncTaskExecutor());
        return jobLauncher;
    }

    @Bean
    public MultipleExecutionFactory multipleExecutionFactory() {
        MultipleExecutionFactory multipleExecutionFactory = new MultipleExecutionFactory();
        multipleExecutionFactory.setTaskExecutor(threadPoolTaskExecutor);

        return multipleExecutionFactory;
    }
}
