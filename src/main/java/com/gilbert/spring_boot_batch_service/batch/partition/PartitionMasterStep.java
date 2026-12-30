package com.gilbert.spring_boot_batch_service.batch.partition;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.partition.Partitioner;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RequiredArgsConstructor
@StepScope
@Component
public class PartitionMasterStep implements Partitioner {
    public static final String PARTITION_SOURCE_TABLE = "PARTITION_SOURCE_DATA";
    private final JdbcTemplate jdbcTemplate;

    @Override
    public Map<String, ExecutionContext> partition(int gridSize) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM " + PARTITION_SOURCE_TABLE + " ORDER BY id", Long.class);
        if (ids.isEmpty()) {
            return Map.of();
        }

        Map<String, ExecutionContext> partitions = new HashMap<>();
        int partitionSize = (int) Math.ceil((double) ids.size() / gridSize);
        for (int i = 0; i < gridSize; i++) {
            int from = i * partitionSize;
            int to = Math.min(from + partitionSize, ids.size());
            if (from >= to) {
                continue;
            }
            ExecutionContext context = new ExecutionContext();
            context.put("partitionIndex", i);
            context.put("startId", ids.get(from));
            context.put("endId", ids.get(to - 1));
            partitions.put("partition-" + i, context);
            log.info("[Partition] partition {} range: {} ~ {}", i, ids.get(from), ids.get(to - 1));
        }
        return partitions;
    }
}