/*
 *
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */

package org.dinky.cdc.doris;

import org.dinky.assertion.Asserts;
import org.dinky.cdc.AbstractSinkBuilder;
import org.dinky.cdc.SinkBuilder;
import org.dinky.data.model.FlinkCDCConfig;
import org.dinky.data.model.Schema;
import org.dinky.data.model.Table;
import org.dinky.executor.CustomTableEnvironment;

import org.apache.flink.api.connector.sink2.Sink;
import org.apache.flink.streaming.api.datastream.DataStreamSource;
import org.apache.flink.streaming.api.datastream.SingleOutputStreamOperator;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.Collector;
import org.apache.flink.util.OutputTag;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class DorisSchemaEvolutionSinkBuilder extends AbstractSinkBuilder implements Serializable {

    public static final String KEY_WORD = "datastream-doris-schema-evolution";

    public DorisSchemaEvolutionSinkBuilder() {}

    public DorisSchemaEvolutionSinkBuilder(FlinkCDCConfig config) {
        super(config);
    }

    @Override
    public String getHandle() {
        return KEY_WORD;
    }

    @Override
    public SinkBuilder create(FlinkCDCConfig config) {
        return new DorisSchemaEvolutionSinkBuilder(config);
    }

    @SuppressWarnings("rawtypes")
    @Override
    public void build(
            StreamExecutionEnvironment env,
            CustomTableEnvironment customTableEnvironment,
            DataStreamSource<String> dataStreamSource) {

        init(env, customTableEnvironment);

        Map<String, String> sink = config.getSink();

        Properties properties = getProperties();
        // schema evolution need json format
        properties.setProperty("format", "json");
        properties.setProperty("read_json_by_line", "true");

        SingleOutputStreamOperator<Map> mapOperator = deserialize(dataStreamSource);
        logger.info("Build deserialize successful...");

        List<Schema> sortedSchemaList = getSortedSchemaList();
        final Map<String, Table> tableMap = new LinkedHashMap<>();
        for (Schema schema : sortedSchemaList) {
            for (Table table : schema.getTables()) {
                tableMap.put(table.getSchemaTableName(), table);
            }
        }
        partitionByTableAndPrimarykey(mapOperator, tableMap);
        logger.info("Build partitionBy successful...");
        Map<Table, OutputTag<String>> tagMap = new LinkedHashMap<>();
        for (Schema schema : getSortedSchemaList()) {
            for (Table table : schema.getTables()) {
                OutputTag<String> outputTag = new OutputTag<String>(getSinkTableName(table)) {};
                tagMap.put(table, outputTag);
            }
        }
        final String schemaFieldName = config.getSchemaFieldName();
        SingleOutputStreamOperator<String> process = mapOperator
                .process(new ProcessFunction<Map, String>() {

                    @Override
                    public void processElement(Map map, Context ctx, Collector<String> out) throws Exception {
                        LinkedHashMap source = (LinkedHashMap) map.get("source");
                        String result = objectMapper.writeValueAsString(map);
                        try {
                            Table table =
                                    tableMap.get(source.get(schemaFieldName).toString()
                                            + "."
                                            + source.get("table").toString());
                            ctx.output(tagMap.get(table), result);
                        } catch (Exception e) {
                            out.collect(result);
                        }
                    }
                })
                .name("Shunt");
        logger.info("Build shunt successful...");

        tagMap.forEach((table, v) -> {
            Object dorisOptionsBuilder = DorisConnectorHelper.builder("cfg.DorisOptions");
            dorisOptionsBuilder = DorisConnectorHelper.invoke(
                    dorisOptionsBuilder, "setFenodes", config.getSink().get(DorisSinkOptions.FENODES.key()));
            dorisOptionsBuilder = DorisConnectorHelper.invoke(
                    dorisOptionsBuilder,
                    "setTableIdentifier",
                    getSinkSchemaName(table) + "." + getSinkTableName(table));
            dorisOptionsBuilder = DorisConnectorHelper.invoke(
                    dorisOptionsBuilder, "setUsername", config.getSink().get(DorisSinkOptions.USERNAME.key()));
            dorisOptionsBuilder = DorisConnectorHelper.invoke(
                    dorisOptionsBuilder, "setPassword", config.getSink().get(DorisSinkOptions.PASSWORD.key()));
            Object dorisOptions = DorisConnectorHelper.invoke(dorisOptionsBuilder, "build");

            Object executionBuilder = DorisConnectorHelper.builder("cfg.DorisExecutionOptions");

            if (sink.containsKey(DorisSinkOptions.SINK_BUFFER_COUNT.key())) {
                executionBuilder = DorisConnectorHelper.invoke(
                        executionBuilder,
                        "setBufferCount",
                        Integer.parseInt(sink.get(DorisSinkOptions.SINK_BUFFER_COUNT.key())));
            }

            if (sink.containsKey(DorisSinkOptions.SINK_BUFFER_SIZE.key())) {
                executionBuilder = DorisConnectorHelper.invoke(
                        executionBuilder,
                        "setBufferSize",
                        Integer.parseInt(sink.get(DorisSinkOptions.SINK_BUFFER_SIZE.key())));
            }

            if (sink.containsKey(DorisSinkOptions.SINK_ENABLE_DELETE.key())) {
                executionBuilder = DorisConnectorHelper.invoke(
                        executionBuilder,
                        "setDeletable",
                        Boolean.valueOf(sink.get(DorisSinkOptions.SINK_ENABLE_DELETE.key())));
            } else {
                executionBuilder = DorisConnectorHelper.invoke(executionBuilder, "setDeletable", true);
            }

            if (sink.containsKey(DorisSinkOptions.SINK_LABEL_PREFIX.key())) {
                executionBuilder = DorisConnectorHelper.invoke(
                        executionBuilder,
                        "setLabelPrefix",
                        String.format(
                                "%s-%s_%s",
                                sink.get(DorisSinkOptions.SINK_LABEL_PREFIX.key()),
                                getSinkSchemaName(table),
                                getSinkTableName(table)));
            } else {
                // flink-cdc-pipeline-connector-doris 3.0.0 以上版本内部已经拼接了 SchemaName + SinkTableName，并且约定 TableLabel
                // 正则表达式如下 --> regex: ^[-_A-Za-z0-9]{1,128}$
                executionBuilder = DorisConnectorHelper.invoke(executionBuilder, "setLabelPrefix", "dinky");
            }

            if (sink.containsKey(DorisSinkOptions.SINK_MAX_RETRIES.key())) {
                executionBuilder = DorisConnectorHelper.invoke(
                        executionBuilder,
                        "setMaxRetries",
                        Integer.valueOf(sink.get(DorisSinkOptions.SINK_MAX_RETRIES.key())));
            }

            executionBuilder = DorisConnectorHelper.invoke(executionBuilder, "setStreamLoadProp", properties);
            executionBuilder = DorisConnectorHelper.invoke(executionBuilder, "setDeletable", true);
            Object executionOptions = DorisConnectorHelper.invoke(executionBuilder, "build");

            Object jsonDebeziumSchemaSerializerBuilder =
                    DorisConnectorHelper.builder("sink.writer.serializer.JsonDebeziumSchemaSerializer");

            // use new schema change
            if (sink.containsKey(DorisSinkOptions.SINK_USE_NEW_SCHEMA_CHANGE.key())) {
                jsonDebeziumSchemaSerializerBuilder = DorisConnectorHelper.invoke(
                        jsonDebeziumSchemaSerializerBuilder,
                        "setNewSchemaChange",
                        Boolean.valueOf(sink.get(DorisSinkOptions.SINK_USE_NEW_SCHEMA_CHANGE.key())));
            }
            jsonDebeziumSchemaSerializerBuilder = DorisConnectorHelper.invoke(
                    jsonDebeziumSchemaSerializerBuilder, "setDorisOptions", dorisOptions);
            Object serializer =
                    DorisConnectorHelper.invoke(jsonDebeziumSchemaSerializerBuilder, "build");

            Object dorisReadOptions =
                    DorisConnectorHelper.invoke(DorisConnectorHelper.builder("cfg.DorisReadOptions"), "build");
            Object dorisSink = DorisConnectorHelper.buildDorisSink(
                    dorisOptions, dorisReadOptions, executionOptions, serializer);

            process.getSideOutput(v)
                    .rebalance()
                    .sinkTo((Sink<String>) dorisSink)
                    .name(String.format(
                            "Doris Schema Evolution Sink(table=[%s.%s])",
                            getSinkSchemaName(table), getSinkTableName(table)));
        });
    }

    @Override
    protected Properties getProperties() {
        Properties properties = new Properties();
        Map<String, String> sink = config.getSink();
        for (Map.Entry<String, String> entry : sink.entrySet()) {
            if (Asserts.isNotNullString(entry.getKey())
                    && entry.getKey().startsWith("sink.properties")
                    && Asserts.isNotNullString(entry.getValue())) {
                properties.setProperty(entry.getKey().replace("sink.properties.", ""), entry.getValue());
            }
        }
        return properties;
    }
}
