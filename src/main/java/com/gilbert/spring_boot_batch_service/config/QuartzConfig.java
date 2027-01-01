package com.gilbert.spring_boot_batch_service.config;

import com.gilbert.spring_boot_batch_service.core.scheduler.AutowiringSpringBeanJobFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.quartz.SchedulerFactoryBean;

import java.util.Properties;

import javax.sql.DataSource;

@RequiredArgsConstructor
@Configuration
public class QuartzConfig {
    private final ApplicationContext applicationContext;
    private final ThreadPoolTaskExecutor threadPoolTaskExecutor;

    // This manually-defined SchedulerFactoryBean replaces Boot's Quartz
    // auto-configuration, so spring.quartz.* properties are NOT bound
    // automatically. Apply them explicitly (local=H2/memory, others=jdbc).
    @Bean
    public SchedulerFactoryBean schedulerFactoryBean(
            @Qualifier("dataSource") DataSource dataSource,
            @Value("${spring.quartz.job-store-type:jdbc}") String jobStoreType,
            @Value("${spring.quartz.auto-startup:true}") boolean autoStartup,
            @Value("${spring.quartz.startup-delay:5}") int startupDelay,
            @Value("${spring.datasource.url:}") String dbUrl,
            @Value("${spring.datasource.username:}") String dbUsername,
            @Value("${spring.datasource.password:}") String dbPassword,
            @Value("${spring.datasource.driver-class-name:}") String dbDriver) {
        AutowiringSpringBeanJobFactory jobFactory = new AutowiringSpringBeanJobFactory();
        jobFactory.setApplicationContext(applicationContext);

        SchedulerFactoryBean schedulerFactoryBean = new SchedulerFactoryBean();
        schedulerFactoryBean.setJobFactory(jobFactory);
        Properties quartzProperties = new Properties();
        if ("memory".equalsIgnoreCase(jobStoreType)) {
            quartzProperties.setProperty("org.quartz.jobStore.class", "org.quartz.simpl.RAMJobStore");
        } else {
            // Quartz 2.5 JobStoreTX requires a named DataSource; setDataSource()
            // alone leaves "DataSource name not set" when quartz properties are used.
            quartzProperties.setProperty("org.quartz.jobStore.class", "org.quartz.impl.jdbcjobstore.JobStoreTX");
            quartzProperties.setProperty("org.quartz.jobStore.dataSource", "myDS");
            quartzProperties.setProperty("org.quartz.dataSource.myDS.driver", dbDriver);
            quartzProperties.setProperty("org.quartz.dataSource.myDS.URL", dbUrl);
            quartzProperties.setProperty("org.quartz.dataSource.myDS.user", dbUsername);
            quartzProperties.setProperty("org.quartz.dataSource.myDS.password", dbPassword);
        }
        schedulerFactoryBean.setQuartzProperties(quartzProperties);
        // Must be set AFTER setQuartzProperties, otherwise the DataSource
        // delegate registration is discarded ("DataSource name not set").
        schedulerFactoryBean.setDataSource(dataSource);
        schedulerFactoryBean.setAutoStartup(autoStartup);
        schedulerFactoryBean.setStartupDelay(startupDelay);
        schedulerFactoryBean.setOverwriteExistingJobs(true);
        schedulerFactoryBean.setWaitForJobsToCompleteOnShutdown(true);
        schedulerFactoryBean.setTaskExecutor(threadPoolTaskExecutor);
        return schedulerFactoryBean;
    }
}
