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
import org.dinky.data.model.Table;

import org.apache.flink.api.connector.sink2.Sink;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.table.data.RowData;
import org.apache.flink.table.types.DataType;
import org.apache.flink.table.types.logical.LogicalType;
import org.apache.flink.table.types.utils.TypeConversions;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

public class DorisSinkBuilder extends AbstractSinkBuilder implements Serializable {

    public static final String KEY_WORD = "datastream-doris";
    private static final long serialVersionUID = 8330362249137471854L;

    public DorisSinkBuilder() {}

    public DorisSinkBuilder(FlinkCDCConfig config) {
        super(config);
    }

    @Override
    public String getHandle() {
        return KEY_WORD;
    }

    @Override
    public SinkBuilder create(FlinkCDCConfig config) {
        return new DorisSinkBuilder(config);
    }

    @Override
    public void addSink(
            DataStream<RowData> rowDataDataStream,
            Table table,
            List<String> columnNameList,
            List<LogicalType> columnTypeList) {

        Map<String, String> sink = config.getSink();

        // Create FieldNames and FieldType for RowDataSerializer.
        final String[] columnNames = columnNameList.toArray(new String[0]);
        final List<DataType> dataTypeList = new ArrayList<>();
        for (LogicalType logicalType : columnTypeList) {
            dataTypeList.add(TypeConversions.fromLogicalToDataType(logicalType));
        }
        final DataType[] columnTypes = dataTypeList.toArray(new DataType[0]);

        // Create DorisReadOptions for DorisSink.
        Object readOptionBuilder = DorisConnectorHelper.builder("cfg.DorisReadOptions");
        if (sink.containsKey(DorisSinkOptions.DORIS_DESERIALIZE_ARROW_ASYNC.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setDeserializeArrowAsync",
                    Boolean.valueOf(sink.get(DorisSinkOptions.DORIS_DESERIALIZE_ARROW_ASYNC.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_DESERIALIZE_QUEUE_SIZE.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setDeserializeQueueSize",
                    Integer.valueOf(sink.get(DorisSinkOptions.DORIS_DESERIALIZE_QUEUE_SIZE.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_EXEC_MEM_LIMIT.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setExecMemLimit",
                    Long.valueOf(sink.get(DorisSinkOptions.DORIS_EXEC_MEM_LIMIT.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_FILTER_QUERY.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setFilterQuery",
                    String.valueOf(sink.get(DorisSinkOptions.DORIS_FILTER_QUERY.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_READ_FIELD.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder, "setReadFields", sink.get(DorisSinkOptions.DORIS_READ_FIELD.key()));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_BATCH_SIZE.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setRequestBatchSize",
                    Integer.valueOf(sink.get(DorisSinkOptions.DORIS_BATCH_SIZE.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_REQUEST_CONNECT_TIMEOUT_MS.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setRequestConnectTimeoutMs",
                    Integer.valueOf(sink.get(DorisSinkOptions.DORIS_REQUEST_CONNECT_TIMEOUT_MS.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_REQUEST_QUERY_TIMEOUT_S.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setRequestQueryTimeoutS",
                    Integer.valueOf(sink.get(DorisSinkOptions.DORIS_REQUEST_QUERY_TIMEOUT_S.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_REQUEST_READ_TIMEOUT_MS.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setRequestReadTimeoutMs",
                    Integer.valueOf(sink.get(DorisSinkOptions.DORIS_REQUEST_READ_TIMEOUT_MS.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_REQUEST_RETRIES.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setRequestRetries",
                    Integer.valueOf(sink.get(DorisSinkOptions.DORIS_REQUEST_RETRIES.key())));
        }

        if (sink.containsKey(DorisSinkOptions.DORIS_REQUEST_TABLET_SIZE.key())) {
            readOptionBuilder = DorisConnectorHelper.invoke(
                    readOptionBuilder,
                    "setRequestTabletSize",
                    Integer.valueOf(sink.get(DorisSinkOptions.DORIS_REQUEST_TABLET_SIZE.key())));
        }
        Object readOptions = DorisConnectorHelper.invoke(readOptionBuilder, "build");

        // Create DorisOptions for DorisSink.
        Object dorisBuilder = DorisConnectorHelper.builder("cfg.DorisOptions");
        dorisBuilder = DorisConnectorHelper.invoke(
                dorisBuilder, "setFenodes", config.getSink().get(DorisSinkOptions.FENODES.key()));
        dorisBuilder = DorisConnectorHelper.invoke(
                dorisBuilder,
                "setTableIdentifier",
                getSinkSchemaName(table) + "." + getSinkTableName(table));
        dorisBuilder = DorisConnectorHelper.invoke(
                dorisBuilder, "setUsername", config.getSink().get(DorisSinkOptions.USERNAME.key()));
        dorisBuilder = DorisConnectorHelper.invoke(
                dorisBuilder, "setPassword", config.getSink().get(DorisSinkOptions.PASSWORD.key()));
        Object dorisOptions = DorisConnectorHelper.invoke(dorisBuilder, "build");

        // Create DorisExecutionOptions for DorisSink.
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
            executionBuilder = DorisConnectorHelper.invoke(
                    executionBuilder,
                    "setLabelPrefix",
                    String.format(
                            "dinky-%s_%s%s",
                            getSinkSchemaName(table), getSinkTableName(table), UUID.randomUUID()));
        }

        if (sink.containsKey(DorisSinkOptions.SINK_MAX_RETRIES.key())) {
            executionBuilder = DorisConnectorHelper.invoke(
                    executionBuilder,
                    "setMaxRetries",
                    Integer.valueOf(sink.get(DorisSinkOptions.SINK_MAX_RETRIES.key())));
        }

        Properties properties = getProperties();
        // Doris 1.1 need to this para to support delete
        properties.setProperty("columns", String.join(",", columnNameList) + ",__DORIS_DELETE_SIGN__");

        executionBuilder = DorisConnectorHelper.invoke(executionBuilder, "setStreamLoadProp", properties);
        Object executionOptions = DorisConnectorHelper.invoke(executionBuilder, "build");

        // Create DorisSink.
        Object serializer = DorisConnectorHelper.buildRowDataSerializer(columnNames, columnTypes);
        Object dorisSink =
                DorisConnectorHelper.buildDorisSink(dorisOptions, readOptions, executionOptions, serializer);

        rowDataDataStream
                .sinkTo((Sink<RowData>) dorisSink)
                .name(String.format("Doris Sink(table=[%s.%s])", getSinkSchemaName(table), getSinkTableName(table)));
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
