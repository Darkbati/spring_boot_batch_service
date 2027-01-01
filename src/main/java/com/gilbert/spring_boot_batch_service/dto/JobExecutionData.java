package com.gilbert.spring_boot_batch_service.dto;

import lombok.Builder;
import lombok.Data;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.parameters.JobParameters;

import java.time.LocalDateTime;
import java.util.List;

@Builder
@Data
public class JobExecutionData {
    private Long id;
    private Integer version;
    // Flattened: embedding JobInstance/StepExecution objects serialized
    // infinitely (JobInstance <-> JobExecution cycle) and blew the JSON
    // nesting limit on /execution/id/{jobId}.
    private Long jobInstanceId;
    private String jobName;
    private List<String> stepExecutions;
    private JobParameters jobParameters;
    private BatchStatus status;
    private ExitStatus exitStatus;
    private LocalDateTime createTime;
    private LocalDateTime lastUpdated;
}
