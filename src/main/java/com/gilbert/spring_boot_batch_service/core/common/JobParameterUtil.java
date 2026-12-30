package com.gilbert.spring_boot_batch_service.core.common;

import org.springframework.batch.core.job.parameters.JobParameter;
import org.springframework.batch.core.job.parameters.JobParameters;

import java.util.Date;
import java.util.Map;
import java.util.Optional;

import static java.util.Collections.emptyMap;
import static java.util.stream.Collectors.toMap;

public class JobParameterUtil {
    public static JobParameters convertRawToJobParams(Map<String, Object> properties) {
        return new JobParameters(new java.util.HashSet<>(convertRawToParamMap(properties).values()));
    }

    public static Map<String, JobParameter<?>> convertRawToParamMap(Map<String, Object> properties) {
        return Optional.ofNullable(properties).orElse(emptyMap()).entrySet().stream()
                .collect(toMap(Map.Entry::getKey, e -> createJobParameter(e.getKey(), e.getValue())));
    }

    public static JobParameter<?> createJobParameter(String name, Object value) {
        if (value instanceof Date)
            return new JobParameter<>(name, (Date) value, Date.class);
        else if (value instanceof Long)
            return new JobParameter<>(name, (Long) value, Long.class);
        else if (value instanceof Double)
            return new JobParameter<>(name, (Double) value, Double.class);
        else
            return new JobParameter<>(name, String.valueOf(value), String.class);
    }
}
