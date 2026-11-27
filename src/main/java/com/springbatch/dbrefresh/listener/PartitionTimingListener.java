package com.springbatch.dbrefresh.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.batch.item.ExecutionContext;

public class PartitionTimingListener implements StepExecutionListener {

    private static final Logger log = LoggerFactory.getLogger(PartitionTimingListener.class);
    private static final String START_KEY = "partitionStartTimeMs";

    @Override
    public void beforeStep(StepExecution stepExecution) {
        stepExecution.getExecutionContext().putLong(START_KEY, System.currentTimeMillis());
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        ExecutionContext ctx = stepExecution.getExecutionContext();
        Object startObj = ctx.get(START_KEY);
        long duration = 0L;
        if (startObj instanceof Long) {
            duration = System.currentTimeMillis() - (Long) startObj;
        }
        log.info("Partition step [{}] completed in {} ms", stepExecution.getStepName(), duration);
        ctx.putLong("partitionDurationMs", duration);
        return stepExecution.getExitStatus();
    }
}