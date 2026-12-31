package com.gilbert.spring_boot_batch_service.batch.partition;

import com.gilbert.spring_boot_batch_service.dto.BatchData;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.ItemReader;
import org.springframework.batch.infrastructure.item.ItemStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.util.Iterator;
import java.util.stream.Stream;

@RequiredArgsConstructor
@StepScope
@Component
public class PartitionWorker implements ItemStream, ItemReader<BatchData> {
    public static final String PARTITION_TARGET_TABLE = "PARTITION_TARGET_DATA";
    private final JdbcTemplate jdbcTemplate;
    private Iterator<BatchData> iterator;
    private Stream<BatchData> stream;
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
            iterator = java.util.Collections.emptyIterator();
            return;
        }
        // Stream lazily instead of materializing the whole partition in memory.
        stream = jdbcTemplate.queryForStream(
                "SELECT id, name, processed FROM " + PartitionMasterStep.PARTITION_SOURCE_TABLE
                        + " WHERE id BETWEEN ? AND ? ORDER BY id",
                rowMapper, startId, endId);
        iterator = stream.iterator();
    }

    @Override
    public BatchData read() {
        if (iterator == null || !iterator.hasNext()) {
            return null; // 청크 종료 신호
        }
        return iterator.next();
    }

    @Override
    public void close() {
        if (stream != null) {
            stream.close();
            stream = null;
        }
        iterator = null;
    }
}