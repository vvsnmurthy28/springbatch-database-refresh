package com.springbatch.dbrefresh.config;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.database.JdbcCursorItemReader;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Configuration
public class ReaderWriterConfig {

    @Bean
    @StepScope
    public JdbcCursorItemReader<Map<String, Object>> tableItemReader(
            @Value("#{stepExecutionContext['tableName']}") String tableName,
            @Qualifier("sourceDataSource") DataSource sourceDataSource) {

        JdbcCursorItemReader<java.util.Map<String, Object>> reader =
                new JdbcCursorItemReader<>();
        reader.setDataSource(sourceDataSource);
        reader.setSql("SELECT * FROM " + tableName);
        reader.setRowMapper(new ColumnMapRowMapper());
        reader.setVerifyCursorPosition(false);
        return reader;
    }

    @Bean
    @StepScope
    public ItemWriter<Map<String, Object>> tableItemWriter(
            @Value("#{stepExecutionContext['tableName']}") String tableName,
            @Qualifier("targetJdbcTemplate") JdbcTemplate targetJdbcTemplate) {

        return items -> {
            items.getItems();
            if (items.getItems().isEmpty()) return;

            // determine columns from first item
            Map<String, Object> first = items.getItems().get(0);
            List<String> cols = new ArrayList<>(first.keySet());

            String colList = String.join(",", cols);
            String placeholders = cols.stream().map(c -> "?").collect(Collectors.joining(","));
            String sql = "INSERT INTO " + tableName + " (" + colList + ") VALUES (" + placeholders + ")";

            List<Object[]> batchArgs = new ArrayList<>(items.getItems().size());
            for (Map<String, Object> row : items.getItems()) {
                Object[] args = cols.stream().map(row::get).toArray();
                batchArgs.add(args);
            }

            // You might want to disable FK checks or ensure order externally
            targetJdbcTemplate.batchUpdate(sql, batchArgs);
        };
    }

}
