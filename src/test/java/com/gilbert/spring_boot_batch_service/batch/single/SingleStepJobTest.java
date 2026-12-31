package com.gilbert.spring_boot_batch_service.batch.single;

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
class SingleStepJobTest {

    @Autowired
    private Job singleJob;

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private JobExplorer jobExplorer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + SingleStepConfig.SINGLE_TEST_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + SingleStepConfig.SINGLE_TEST_TABLE);
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + SingleStepConfig.SOURCE_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + SingleStepConfig.SOURCE_TABLE);
        for (int i = 1; i <= 30; i++) {
            jdbcTemplate.update("INSERT INTO " + SingleStepConfig.SOURCE_TABLE + " (name, processed) VALUES (?, 0)", "single-row-" + i);
        }
    }

    @Test
    void singleJobShouldCompleteWithAllRowsInserted() throws Exception {
        JobParameters params = new JobParametersBuilder()
                .addString("runId", String.valueOf(System.nanoTime()))
                .toJobParameters();

        JobExecution execution = jobLauncher.run(singleJob, params);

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
                "Single job did not complete. Exit message: " + execution.getExitStatus());
        assertEquals(1, execution.getStepExecutions().size());

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + SingleStepConfig.SINGLE_TEST_TABLE, Integer.class);
        assertEquals(30, count, "All 30 rows should be inserted into the target table");
    }
}