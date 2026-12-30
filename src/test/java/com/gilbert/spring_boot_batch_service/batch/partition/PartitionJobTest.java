package com.gilbert.spring_boot_batch_service.batch.partition;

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
class PartitionJobTest {

    @Autowired
    private Job partitionJob;

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private JobExplorer jobExplorer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + PartitionMasterStep.PARTITION_SOURCE_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS " + PartitionWorker.PARTITION_TARGET_TABLE
                + " (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(50), processed INT)");
        jdbcTemplate.execute("DELETE FROM " + PartitionMasterStep.PARTITION_SOURCE_TABLE);
        jdbcTemplate.execute("DELETE FROM " + PartitionWorker.PARTITION_TARGET_TABLE);
        for (int i = 1; i <= 30; i++) {
            jdbcTemplate.update("INSERT INTO " + PartitionMasterStep.PARTITION_SOURCE_TABLE
                    + " (name, processed) VALUES (?, 0)", "partition-row-" + i);
        }
    }

    @Test
    void partitionJobShouldDistributeWorkAndCopyAllRows() throws Exception {
        JobParameters params = new JobParametersBuilder()
                .addString("runId", String.valueOf(System.nanoTime()))
                .toJobParameters();

        JobExecution execution = jobLauncher.run(partitionJob, params);

        long deadline = System.currentTimeMillis() + 30_000;
        while (execution.getStatus() == BatchStatus.STARTING
                || execution.getStatus() == BatchStatus.STARTED) {
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("Partition job did not complete within 30s. Status: " + execution.getStatus());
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
                "Partition job did not complete. Exit message: " + execution.getExitStatus());
        // 마스터 스텝(파티셔너 포함) + 워커 스텝(그리드 3개) + 후속 Tasklet 스텝 = 총 5개
        assertEquals(5, execution.getStepExecutions().size());

        Integer sourceCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + PartitionMasterStep.PARTITION_SOURCE_TABLE, Integer.class);
        Integer targetCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + PartitionWorker.PARTITION_TARGET_TABLE, Integer.class);
        assertEquals(sourceCount, targetCount, "All source rows should be copied to the target table by partitions");
    }
}