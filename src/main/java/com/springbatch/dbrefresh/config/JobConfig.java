package com.springbatch.dbrefresh.config;

import com.springbatch.dbrefresh.batch.TableRefreshJobListener;
import com.springbatch.dbrefresh.listener.PartitionTimingListener;
import com.springbatch.dbrefresh.partition.TablePartitioner;
import com.springbatch.dbrefresh.tasklet.FetchTablesTasklet;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.database.JdbcCursorItemReader;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.Map;

@Configuration
@RequiredArgsConstructor
public class JobConfig {

    private final JobRepository jobRepository;
    private final TableRefreshJobListener jobListener;

    @Value("${batch.partition.grid-size:5}")
    private int gridSize;

    @Value("${batch.partition.chunk-size:500}")
    private int chunkSize;


    @Bean
    public TaskExecutor partitionTaskExecutor() {
        ThreadPoolTaskExecutor exec = new ThreadPoolTaskExecutor();
        exec.setCorePoolSize(5); // configurable
        exec.setMaxPoolSize(10);
        exec.setQueueCapacity(100);
        exec.setThreadNamePrefix("partition-exec-");
        exec.afterPropertiesSet();
        return exec;
    }

    @Bean(name = "partitionedCopyStep")
    public Step copyPartitionStep(PlatformTransactionManager transactionManager,
                                  @Qualifier("tableCopyWorkerStep") Step tableCopyWorkerStep, TablePartitioner tablePartitioner, TaskExecutor partitionTaskExecutor) {

        return new StepBuilder("copyPartitionStep", jobRepository)
                .partitioner(tableCopyWorkerStep.getName(), tablePartitioner)
                .step(tableCopyWorkerStep)
                .gridSize(gridSize) // can be tuned
                .taskExecutor(partitionTaskExecutor)
                .listener(new PartitionTimingListener())
                .build();
    }

    // worker step (chunk oriented)
    @Bean(name = "tableCopyWorkerStep")
    public Step tableCopyWorkerStep(PlatformTransactionManager transactionManager,
                                    JdbcCursorItemReader<Map<String, Object>> reader,
                                    ItemWriter<Map<String, Object>> writer) {
        return new StepBuilder("tableCopyWorkerStep", jobRepository)
                .<Map<String, Object>, Map<String, Object>>chunk(chunkSize, transactionManager) // chunk size configurable
                .reader(reader)
                .writer(writer)
                .build();
    }

    @Bean(name = "fetchTablesStep")
    public Step taskletStep(FetchTablesTasklet myTasklet, PlatformTransactionManager transactionManager) {
        return new StepBuilder("fetchTablesTasklet", jobRepository)
                .tasklet(myTasklet, transactionManager)
                .build();
    }

    // Job wiring
    @Bean
    public Job dbReplicationJob(@Qualifier("fetchTablesStep") Step fetchTablesStep,
                                @Qualifier("partitionedCopyStep") Step partitionedCopyStep) {

        return new JobBuilder("dbReplicationJob", jobRepository)
                .listener(jobListener)
                .start(fetchTablesStep)
                .next(partitionedCopyStep)
//                .next(summaryStep)
                .build();
    }
}