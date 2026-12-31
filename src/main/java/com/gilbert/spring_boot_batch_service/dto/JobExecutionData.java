package com.gilbert.spring_boot_batch_service.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Builder;
import lombok.Data;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.step.StepExecution;

import java.time.LocalDateTime;
import java.util.Collection;

@Builder
@Data
public class JobExecutionData {
    private Long id;
    private Integer version;
    @JsonIgnore
    private JobInstance jobInstance;
    private Collection<StepExecution> stepExecutions;
    private JobParameters jobParameters;
    private BatchStatus status;
    private ExitStatus exitStatus;
    private LocalDateTime createTime;
    private LocalDateTime lastUpdated;
}
