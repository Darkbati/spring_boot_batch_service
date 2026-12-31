package com.gilbert.spring_boot_batch_service.batch.parallel;

import com.gilbert.spring_boot_batch_service.core.annotation.ServiceBatchJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.FlowBuilder;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.flow.Flow;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;

@Slf4j
@RequiredArgsConstructor
@Configuration
public class ParallelStepConfig {
    private final String JOB_NAME = "Parallel_Job";
    public static final String SOURCE_TABLE = "PARALLEL_SOURCE_DATA";
    private final JobRepository jobRepository;
    private final JdbcTemplate jdbcTemplate;

    @ServiceBatchJob(name = JOB_NAME, description = "")
    @Bean
    public Job parallelJob() {
        Flow flow1 = new FlowBuilder<Flow>("flow1")
                .start(parallelStep1())
                .next(parallelStep4())
                .build();

        Flow flow2 = new FlowBuilder<Flow>("flow2")
                .start(parallelStep2())
                .build();

        Flow flow3 = new FlowBuilder<Flow>("flow3")
                .start(parallelStep3())
                .build();

        Flow parallelStepFlow = new FlowBuilder<Flow>("parallelStepFlow")
                .split(new SimpleAsyncTaskExecutor())
                .add(flow1, flow2, flow3)
                .build();

        return new JobBuilder(JOB_NAME, jobRepository)
                .start(parallelStepFlow)
                .end()
                .build();
    }

    @Bean
    public Step parallelStep1() {
        return new StepBuilder("step1", jobRepository).tasklet(markRange("step1", 1, 10)).build();
    }

    @Bean
    public Step parallelStep2() {
        return new StepBuilder("step2", jobRepository).tasklet(markRange("step2", 11, 20)).build();
    }

    @Bean
    public Step parallelStep3() {
        return new StepBuilder("step3", jobRepository).tasklet(markRange("step3", 21, 30)).build();
    }

    @Bean
    public Step parallelStep4() {
        return new StepBuilder("step4", jobRepository).tasklet(markRange("step4", 31, 40)).build();
    }

    private org.springframework.batch.core.step.tasklet.Tasklet markRange(String step, long from, long to) {
        return (contribution, chunkContext) -> {
            int updated = jdbcTemplate.update(
                    "UPDATE " + SOURCE_TABLE + " SET processed = 1 WHERE id BETWEEN ? AND ? AND processed = 0", from, to);
            log.info("[{}] processed rows {}..{}: {}", step, from, to, updated);
            if (updated != to - from + 1) {
                throw new IllegalStateException(step + " expected " + (to - from + 1) + " rows, updated " + updated);
            }
            return RepeatStatus.FINISHED;
        };
    }
}