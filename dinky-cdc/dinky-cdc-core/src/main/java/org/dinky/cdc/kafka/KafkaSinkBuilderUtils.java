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

package org.dinky.cdc.kafka;

import org.apache.flink.connector.base.DeliveryGuarantee;
import org.apache.flink.connector.kafka.sink.KafkaSinkBuilder;

final class KafkaSinkBuilderUtils {

    private KafkaSinkBuilderUtils() {}

    static <T> KafkaSinkBuilder<T> setDeliveryGuarantee(
            KafkaSinkBuilder<T> builder, DeliveryGuarantee deliveryGuarantee) {
        try {
            builder.getClass()
                    .getMethod("setDeliveryGuarantee", DeliveryGuarantee.class)
                    .invoke(builder, deliveryGuarantee);
        } catch (NoSuchMethodException e) {
            try {
                builder.getClass()
                        .getMethod("setDeliverGuarantee", DeliveryGuarantee.class)
                        .invoke(builder, deliveryGuarantee);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Failed to configure Kafka delivery guarantee", ex);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to configure Kafka delivery guarantee", e);
        }
        return builder;
    }
}
