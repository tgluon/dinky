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

import org.apache.flink.table.connector.sink.DynamicTableSink;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public final class SinkFunctionProviderUtils {

    private static final String LEGACY_PROVIDER_CLASS =
            "org.apache.flink.table.connector.sink.legacy.SinkFunctionProvider";
    private static final String PROVIDER_CLASS = "org.apache.flink.table.connector.sink.SinkFunctionProvider";

    private SinkFunctionProviderUtils() {}

    public static DynamicTableSink.SinkRuntimeProvider of(Object sinkFunction) {
        return createProvider(sinkFunction, null);
    }

    public static DynamicTableSink.SinkRuntimeProvider of(Object sinkFunction, int parallelism) {
        return createProvider(sinkFunction, parallelism);
    }

    private static DynamicTableSink.SinkRuntimeProvider createProvider(Object sinkFunction, Integer parallelism) {
        ReflectiveOperationException lastError = null;
        for (String providerClassName : new String[] {LEGACY_PROVIDER_CLASS, PROVIDER_CLASS}) {
            try {
                Class<?> providerClass = loadClass(providerClassName);
                Object provider = invokeOf(providerClass, sinkFunction, parallelism);
                if (provider instanceof DynamicTableSink.SinkRuntimeProvider) {
                    return (DynamicTableSink.SinkRuntimeProvider) provider;
                }
            } catch (ClassNotFoundException e) {
                lastError = e;
            } catch (ReflectiveOperationException e) {
                lastError = e;
            }
        }
        throw new IllegalStateException("Failed to create Flink SinkFunctionProvider", lastError);
    }

    private static Class<?> loadClass(String className) throws ClassNotFoundException {
        ClassLoader contextClassLoader = Thread.currentThread().getContextClassLoader();
        if (contextClassLoader != null) {
            try {
                return Class.forName(className, true, contextClassLoader);
            } catch (ClassNotFoundException ignored) {
                // Fall back to the class loader of the Flink table API.
            }
        }
        return Class.forName(className, true, DynamicTableSink.class.getClassLoader());
    }

    private static Object invokeOf(Class<?> providerClass, Object sinkFunction, Integer parallelism)
            throws ReflectiveOperationException {
        int parameterCount = parallelism == null ? 1 : 2;
        for (Method method : providerClass.getMethods()) {
            if (!"of".equals(method.getName()) || method.getParameterCount() != parameterCount) {
                continue;
            }
            Class<?>[] parameterTypes = method.getParameterTypes();
            if (!parameterTypes[0].isInstance(sinkFunction)) {
                continue;
            }
            try {
                if (parameterCount == 1) {
                    return method.invoke(null, sinkFunction);
                }
                return method.invoke(null, sinkFunction, parallelism);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof ReflectiveOperationException) {
                    throw (ReflectiveOperationException) cause;
                }
                throw new IllegalStateException("Failed to create Flink SinkFunctionProvider", cause);
            }
        }
        throw new NoSuchMethodException(providerClass.getName() + ".of with " + parameterCount + " parameters");
    }
}
