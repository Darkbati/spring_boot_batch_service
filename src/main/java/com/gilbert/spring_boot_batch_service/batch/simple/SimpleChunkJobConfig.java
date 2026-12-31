package com.gilbert.spring_boot_batch_service.batch.simple;

import com.gilbert.spring_boot_batch_service.core.annotation.ServiceBatchJob;
import com.gilbert.spring_boot_batch_service.dto.BatchData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.batch.infrastructure.item.database.BeanPropertyItemSqlParameterSourceProvider;
import org.springframework.batch.infrastructure.item.database.JdbcBatchItemWriter;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import java.sql.ResultSet;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.dao.DataAccessException;

import java.util.Map;

/**
 * Spring Batch 기본 실행 모델(Job -> Step -> Chunk)을 보여주는 심플 청크 잡.
 * - insertStep: 50개 항목을 청크(10개) 단위로 테스트 테이블에 저장
 * - verifyStep: 저장된 행 수를 검증하는 Tasklet
 */
@Slf4j
@RequiredArgsConstructor
@Configuration
public class SimpleChunkJobConfig {
    public static final String JOB_NAME = "SimpleChunk_Job";
    public static final String INSERT_STEP_NAME = "insertStep";
    public static final String VERIFY_STEP_NAME = "verifyStep";
    public static final String SOURCE_TABLE = "SIMPLE_BATCH_SOURCE";
    public static final String TEST_TABLE = "SIMPLE_BATCH_TEST_DATA";
    private static final int ROW_COUNT = 50;

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    @ServiceBatchJob(name = JOB_NAME, description = "Simple chunk job with insert and verify steps")
    @Bean
    public Job simpleChunkJob() throws Exception {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(insertStep())
                .next(verifyStep())
                .build();
    }

    @Bean
    public Step insertStep() throws Exception {
        return new StepBuilder(INSERT_STEP_NAME, jobRepository)
                .<BatchData, BatchData>chunk(10, transactionManager)
                .faultTolerant().retryLimit(3).retry(DataAccessException.class)
                .skipLimit(10).skip(DataAccessException.class)
                .reader(pagingReader())
                .processor(markProcessed())
                .writer(batchWriter())
                .build();
    }

    private ItemProcessor<BatchData, BatchData> markProcessed() {
        return item -> { item.setProcessed(1); return item; };
    }

    private ItemWriter<BatchData> batchWriter() {
        JdbcBatchItemWriter<BatchData> writer = new JdbcBatchItemWriter<>();
        writer.setDataSource(dataSource);
        writer.setSql("INSERT INTO " + TEST_TABLE + " (name, processed) VALUES (:name, :processed)");
        writer.setItemSqlParameterSourceProvider(new BeanPropertyItemSqlParameterSourceProvider<>());
        writer.afterPropertiesSet();
        return writer;
    }

    @Bean
    public Step verifyStep() {
        Tasklet verifyTasklet = (contribution, chunkContext) -> {
            Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + TEST_TABLE, Integer.class);
            log.info("[{}] inserted rows: {}", JOB_NAME, count);
            if (count == null || count < ROW_COUNT) {
                throw new IllegalStateException("Expected at least " + ROW_COUNT + " rows, found: " + count);
            }
            return RepeatStatus.FINISHED;
        };
        return new StepBuilder(VERIFY_STEP_NAME, jobRepository)
                .tasklet(verifyTasklet)
                .build();
    }

    private JdbcPagingItemReader<BatchData> pagingReader() throws Exception {
        RowMapper<BatchData> mapper = (ResultSet rs, int rowNum) -> {
            BatchData d = new BatchData();
            d.setId(rs.getLong("id")); d.setName(rs.getString("name")); d.setProcessed(rs.getInt("processed"));
            return d;
        };
        return new JdbcPagingItemReaderBuilder<BatchData>()
                .name(INSERT_STEP_NAME + "Reader")
                .dataSource(dataSource)
                .selectClause("SELECT id, name, processed")
                .fromClause("FROM " + SOURCE_TABLE)
                .whereClause("processed = :processed")
                .parameterValues(Map.of("processed", 0))
                .sortKeys(Map.of("id", org.springframework.batch.infrastructure.item.database.Order.ASCENDING))
                .pageSize(10).fetchSize(10)
                .rowMapper(mapper)
                .build();
    }
}