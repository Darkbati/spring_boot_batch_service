package com.gilbert.spring_boot_batch_service.batch.single;

import com.gilbert.spring_boot_batch_service.core.annotation.ServiceBatchJob;
import com.gilbert.spring_boot_batch_service.dto.BatchData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.database.BeanPropertyItemSqlParameterSourceProvider;
import org.springframework.batch.infrastructure.item.database.JdbcBatchItemWriter;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import javax.sql.DataSource;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.RowMapper;
import java.sql.ResultSet;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.dao.DataAccessException;

import java.util.Map;

@Slf4j
@RequiredArgsConstructor
@Configuration
public class SingleStepConfig {
    public static final String JOB_NAME = "Single_Job";
    public static final String JOB_STEP_NAME = "Single_Step";
    public static final String JOB_DESCRIPTION = "Single Job";
    public static final String SOURCE_TABLE = "SINGLE_BATCH_SOURCE";
    public static final String SINGLE_TEST_TABLE = "SINGLE_BATCH_TEST_DATA";
    private static final int ROW_COUNT = 30;

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final DataSource dataSource;

    @ServiceBatchJob(name = JOB_NAME, description = JOB_DESCRIPTION)
    @Bean
    public Job singleJob() throws Exception {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(singleStep())
                .build();
    }

    @Bean
    public Step singleStep() throws Exception {
        ItemProcessor<BatchData, BatchData> processor = item -> { item.setProcessed(1); return item; };
        JdbcBatchItemWriter<BatchData> writer = new JdbcBatchItemWriter<>();
        writer.setDataSource(dataSource);
        writer.setSql("INSERT INTO " + SINGLE_TEST_TABLE + " (name, processed) VALUES (:name, :processed)");
        writer.setItemSqlParameterSourceProvider(new BeanPropertyItemSqlParameterSourceProvider<>());
        writer.afterPropertiesSet();
        return new StepBuilder(JOB_STEP_NAME, jobRepository)
                .<BatchData, BatchData>chunk(10, transactionManager)
                .faultTolerant().retryLimit(3).retry(DataAccessException.class)
                .skipLimit(10).skip(DataAccessException.class)
                .reader(pagingReader())
                .processor(processor)
                .writer(writer)
                .build();
    }

    private JdbcPagingItemReader<BatchData> pagingReader() throws Exception {
        RowMapper<BatchData> mapper = (ResultSet rs, int rowNum) -> {
            BatchData d = new BatchData();
            d.setId(rs.getLong("id")); d.setName(rs.getString("name")); d.setProcessed(rs.getInt("processed"));
            return d;
        };
        return new JdbcPagingItemReaderBuilder<BatchData>()
                .name(JOB_STEP_NAME + "Reader")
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