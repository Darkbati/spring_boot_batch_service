package com.gilbert.spring_boot_batch_service.batch.parallel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.explore.JobExplorer;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class ParallelStepJobTest {

    @Autowired
    private Job parallelJob;

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private JobExplorer jobExplorer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + ParallelStepConfig.SOURCE_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + ParallelStepConfig.SOURCE_TABLE);
        for (int i = 1; i <= 40; i++) {
            jdbcTemplate.update("INSERT INTO " + ParallelStepConfig.SOURCE_TABLE + " (id, name, processed) VALUES (?, ?, 0)", i, "parallel-row-" + i);
        }
    }

    @Test
    void parallelJobShouldCompleteAllFlows() throws Exception {
        JobParameters params = new JobParametersBuilder()
                .addString("runId", String.valueOf(System.nanoTime()))
                .toJobParameters();

        JobExecution execution = jobLauncher.run(parallelJob, params);

        long deadline = System.currentTimeMillis() + 30_000;
        while (execution.getStatus() == BatchStatus.STARTING
                || execution.getStatus() == BatchStatus.STARTED) {
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("Parallel job did not complete within 30s. Status: " + execution.getStatus());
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
                "Parallel job did not complete. Exit message: " + execution.getExitStatus());
        assertEquals(4, execution.getStepExecutions().size(),
                "All 4 parallel steps (step1-4) should have been executed");
        Integer processed = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + ParallelStepConfig.SOURCE_TABLE + " WHERE processed = 1", Integer.class);
        assertEquals(40, processed, "All 40 rows should be processed by the parallel steps");
    }
}