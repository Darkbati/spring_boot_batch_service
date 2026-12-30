package com.gilbert.spring_boot_batch_service.batch.stepByStep;

import com.gilbert.spring_boot_batch_service.core.annotation.ServiceBatchJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Slf4j
@RequiredArgsConstructor
@Configuration
public class StepByStepConfig {
    private final JobRepository jobRepository;
    private final JdbcTemplate jdbcTemplate;

    @ServiceBatchJob(name = "StepByStep_Job", description = "순차 단계 실행 Job")
    @Bean
    public Job stepByStepJob() {
        return new JobBuilder("StepByStep_Job", jobRepository)
                .start(extractStep())
                .next(transformStep())
                .next(loadStep())
                .build();
    }

    @Bean
    public Step extractStep() {
        return new StepBuilder("Extract_Step", jobRepository)
                .tasklet(extractTasklet())
                .build();
    }

    @Bean
    public Step transformStep() {
        return new StepBuilder("Transform_Step", jobRepository)
                .tasklet(transformTasklet())
                .build();
    }

    @Bean
    public Step loadStep() {
        return new StepBuilder("Load_Step", jobRepository)
                .tasklet(loadTasklet())
                .build();
    }

    private Tasklet extractTasklet() {
        return (contribution, chunkContext) -> {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM BATCH_STEP_BY_STEP_SOURCE", Integer.class);
            log.info("[Extract] 소스 레코드 수: {}", count);
            return RepeatStatus.FINISHED;
        };
    }

    private Tasklet transformTasklet() {
        return (contribution, chunkContext) -> {
            jdbcTemplate.update(
                    "UPDATE BATCH_STEP_BY_STEP_SOURCE SET processed = processed + 1 WHERE processed = 0");
            log.info("[Transform] 변환 처리 완료");
            return RepeatStatus.FINISHED;
        };
    }

    private Tasklet loadTasklet() {
        return (contribution, chunkContext) -> {
            Integer processedCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM BATCH_STEP_BY_STEP_SOURCE WHERE processed > 0", Integer.class);
            log.info("[Load] 최종 적재 대상 레코드 수: {}", processedCount);
            return RepeatStatus.FINISHED;
        };
    }
}