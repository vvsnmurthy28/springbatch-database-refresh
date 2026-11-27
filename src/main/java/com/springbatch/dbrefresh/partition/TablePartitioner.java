package com.springbatch.dbrefresh.partition;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.partition.support.Partitioner;
import org.springframework.batch.item.ExecutionContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Creates one partition per table. Each partition contains key "tableName".
 */
@Component
@StepScope
public class TablePartitioner implements Partitioner {

    @Value("#{jobExecutionContext['tables']}")
    private List<String> tableNames;


    @Override
    public Map<String, ExecutionContext> partition(int gridSize) {

        Map<String, ExecutionContext> partitions = new HashMap<>();
        int i = 0;
        for (String tableName : tableNames) {
            ExecutionContext ctx = new ExecutionContext();
            ctx.putString("tableName", tableName);
            // optional: precompute column list or row count
            partitions.put("partition" + i++, ctx);
        }

        partitions.remove("partition0");
        return partitions;
    }

}