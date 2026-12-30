package com.gilbert.spring_boot_batch_service.batch.stepByStep;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.explore.JobExplorer;
import org.springframework.batch.core.BatchStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class StepByStepJobTest {

    @Autowired
    private Job stepByStepJob;

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private JobExplorer jobExplorer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS BATCH_STEP_BY_STEP_SOURCE "
                + "(id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM BATCH_STEP_BY_STEP_SOURCE");
        for (int i = 1; i <= 10; i++) {
            jdbcTemplate.update("INSERT INTO BATCH_STEP_BY_STEP_SOURCE (name, processed) VALUES (?, 0)", "step-row-" + i);
        }
    }

    @Test
    void stepByStepJobShouldExecuteAllStepsInOrderAndTransformRows() throws Exception {
        JobParameters params = new JobParametersBuilder()
                .addString("runId", String.valueOf(System.nanoTime()))
                .toJobParameters();

        JobExecution execution = jobLauncher.run(stepByStepJob, params);

        long deadline = System.currentTimeMillis() + 30_000;
        while (execution.getStatus() == BatchStatus.STARTING
                || execution.getStatus() == BatchStatus.STARTED) {
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("StepByStep job did not complete within 30s. Status: " + execution.getStatus());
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
                "StepByStep job did not complete. Exit message: " + execution.getExitStatus());
        assertEquals(3, execution.getStepExecutions().size(),
                "All 3 sequential steps should have been executed");

        Integer processedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM BATCH_STEP_BY_STEP_SOURCE WHERE processed > 0", Integer.class);
        assertEquals(10, processedCount, "Transform step should have updated all 10 rows");
    }
}