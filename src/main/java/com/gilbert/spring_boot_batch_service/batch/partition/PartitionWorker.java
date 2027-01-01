package com.gilbert.spring_boot_batch_service.batch.partition;

import com.gilbert.spring_boot_batch_service.dto.BatchData;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.ItemReader;
import org.springframework.batch.infrastructure.item.ItemStream;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.util.List;

@RequiredArgsConstructor
@StepScope
@Component
public class PartitionWorker implements ItemStream, ItemReader<BatchData>, ItemWriter<BatchData> {
    public static final String PARTITION_TARGET_TABLE = "PARTITION_TARGET_DATA";
    private final JdbcTemplate jdbcTemplate;
    private List<BatchData> partitionRows;
    private int rowIndex;
    private final RowMapper<BatchData> rowMapper = (ResultSet rs, int rowNum) -> {
        BatchData data = new BatchData();
        data.setId(rs.getLong("id"));
        data.setName(rs.getString("name"));
        data.setProcessed(rs.getInt("processed"));
        return data;
    };

    @Override
    public void open(ExecutionContext executionContext) {
        Long startId = (Long) executionContext.get("startId");
        Long endId = (Long) executionContext.get("endId");
        if (startId == null || endId == null) {
            partitionRows = List.of();
            return;
        }
        partitionRows = jdbcTemplate.query(
                "SELECT id, name, processed FROM " + PartitionMasterStep.PARTITION_SOURCE_TABLE
                        + " WHERE id BETWEEN ? AND ?",
                rowMapper, startId, endId);
        rowIndex = 0;
    }

    @Override
    public BatchData read() {
        if (partitionRows == null || rowIndex >= partitionRows.size()) {
            return null; // 청크 종료 신호
        }
        return partitionRows.get(rowIndex++);
    }

    @Override
    public void write(Chunk<? extends BatchData> chunk) {
        for (BatchData data : chunk) {
            // Idempotent re-runs: target PK is the source id, so replace any prior copy.
            jdbcTemplate.update("DELETE FROM " + PARTITION_TARGET_TABLE + " WHERE id = ?", data.getId());
            jdbcTemplate.update("INSERT INTO " + PARTITION_TARGET_TABLE
                    + " (id, name, processed) VALUES (?, ?, ?)",
                    data.getId(), data.getName(), data.getProcessed());
        }
    }
}