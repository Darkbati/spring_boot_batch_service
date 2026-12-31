package com.gilbert.spring_boot_batch_service.batch.simple;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.explore.JobExplorer;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.BatchStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class SimpleChunkJobTest {

    @Autowired
    private Job simpleChunkJob;

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private JobExplorer jobExplorer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + SimpleChunkJobConfig.TEST_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + SimpleChunkJobConfig.TEST_TABLE);
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + SimpleChunkJobConfig.SOURCE_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + SimpleChunkJobConfig.SOURCE_TABLE);
        for (int i = 1; i <= 50; i++) {
            jdbcTemplate.update("INSERT INTO " + SimpleChunkJobConfig.SOURCE_TABLE + " (name, processed) VALUES (?, 0)", "row-" + i);
        }
    }

    @Test
    void simpleChunkJobShouldCompleteAllSteps() throws Exception {
        JobParameters params = new JobParametersBuilder()
                .addString("runId", String.valueOf(System.nanoTime()))
                .toJobParameters();

        JobExecution execution = jobLauncher.run(simpleChunkJob, params);

        // Batch 6에서 작업이 비동기로 실행될 수 있으므로 완료를 기다림
        long deadline = System.currentTimeMillis() + 30_000;
        while (execution.getStatus() == BatchStatus.STARTING
                || execution.getStatus() == BatchStatus.STARTED) {
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("Job did not complete within 30s. Status: " + execution.getStatus());
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for job completion", e);
            }
            execution = jobExplorer.getJobExecution(execution.getId());
        }

        assertEquals(BatchStatus.COMPLETED, execution.getStatus(),
                "Job did not complete. Exit message: " + execution.getExitStatus());
        assertEquals(2, execution.getStepExecutions().size());
        for (StepExecution stepExecution : execution.getStepExecutions()) {
            assertEquals(BatchStatus.COMPLETED, stepExecution.getStatus(),
                    "Step '" + stepExecution.getStepName() + "' did not complete");
        }

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + SimpleChunkJobConfig.TEST_TABLE, Integer.class);
        assertEquals(50, count);
        assertTrue(count >= 50);
    }
}