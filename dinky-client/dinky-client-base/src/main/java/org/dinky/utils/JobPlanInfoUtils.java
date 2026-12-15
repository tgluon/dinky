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

package org.dinky.utils;

import org.apache.flink.runtime.rest.messages.JobPlanInfo;
import org.apache.flink.shaded.jackson2.com.fasterxml.jackson.core.JsonProcessingException;
import org.apache.flink.shaded.jackson2.com.fasterxml.jackson.databind.ObjectMapper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public final class JobPlanInfoUtils {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private JobPlanInfoUtils() {}

    public static String getJsonPlan(JobPlanInfo jobPlanInfo) {
        try {
            Method getJsonPlan = jobPlanInfo.getClass().getMethod("getJsonPlan");
            return (String) getJsonPlan.invoke(jobPlanInfo);
        } catch (NoSuchMethodException e) {
            try {
                Method getPlan = jobPlanInfo.getClass().getMethod("getPlan");
                return toJson(getPlan.invoke(jobPlanInfo));
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Failed to get Flink job plan json", ex);
            }
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Failed to get Flink job plan json", e);
        }
    }

    public static String toJson(Object plan) {
        if (plan == null) {
            return null;
        }
        if (plan instanceof String) {
            return (String) plan;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(plan);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize Flink job plan", e);
        }
    }
}
