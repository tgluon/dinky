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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * The Flink Doris connector for Flink 2.x is compiled with Java 17, while Dinky still compiles
 * with an older JDK. Access the connector through reflection to keep the sources buildable with
 * both Java 8/11 and Java 17 bytecode dependencies.
 */
final class DorisConnectorHelper {

    private static final String PACKAGE_PREFIX = "org.apache.doris.flink.";

    private DorisConnectorHelper() {}

    static Object builder(String className) {
        return invokeStatic(load(className), "builder");
    }

    static Object buildDorisSink(
            Object dorisOptions, Object dorisReadOptions, Object dorisExecutionOptions, Object serializer) {
        Object builder = builder("sink.DorisSink");
        builder = invoke(builder, "setDorisReadOptions", dorisReadOptions);
        builder = invoke(builder, "setDorisExecutionOptions", dorisExecutionOptions);
        builder = invoke(builder, "setSerializer", serializer);
        builder = invoke(builder, "setDorisOptions", dorisOptions);
        return invoke(builder, "build");
    }

    static Object buildRowDataSerializer(String[] fieldNames, Object fieldTypes) {
        Object builder = builder("sink.writer.serializer.RowDataSerializer");
        builder = invoke(builder, "setFieldNames", (Object) fieldNames);
        builder = invoke(builder, "setFieldType", fieldTypes);
        builder = invoke(builder, "setType", "json");
        builder = invoke(builder, "enableDelete", true);
        return invoke(builder, "build");
    }

    static Object invoke(Object target, String methodName, Object... args) {
        Method method = findMethod(target.getClass(), methodName, args);
        if (method == null) {
            throw new IllegalStateException("Cannot find method " + methodName + " on " + target.getClass());
        }
        return invokeMethod(method, target, args);
    }

    private static Object invokeStatic(Class<?> clazz, String methodName, Object... args) {
        Method method = findMethod(clazz, methodName, args);
        if (method == null) {
            throw new IllegalStateException("Cannot find static method " + methodName + " on " + clazz);
        }
        return invokeMethod(method, null, args);
    }

    private static Class<?> load(String className) {
        try {
            return Class.forName(PACKAGE_PREFIX + className);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Cannot load Doris connector class: " + className, e);
        }
    }

    private static Method findMethod(Class<?> clazz, String methodName, Object... args) {
        for (Method method : clazz.getMethods()) {
            if (!method.getName().equals(methodName) || method.getParameterCount() != args.length) {
                continue;
            }
            Class<?>[] parameterTypes = method.getParameterTypes();
            boolean matched = true;
            for (int i = 0; i < parameterTypes.length; i++) {
                if (!isAssignable(parameterTypes[i], args[i])) {
                    matched = false;
                    break;
                }
            }
            if (matched) {
                return method;
            }
        }
        return null;
    }

    private static boolean isAssignable(Class<?> parameterType, Object argument) {
        if (argument == null) {
            return !parameterType.isPrimitive();
        }
        Class<?> argumentType = argument.getClass();
        if (parameterType.isAssignableFrom(argumentType)) {
            return true;
        }
        if (parameterType == boolean.class) {
            return argumentType == Boolean.class;
        }
        if (parameterType == int.class) {
            return argumentType == Integer.class;
        }
        if (parameterType == long.class) {
            return argumentType == Long.class;
        }
        if (parameterType == double.class) {
            return argumentType == Double.class;
        }
        if (parameterType == float.class) {
            return argumentType == Float.class;
        }
        if (parameterType == short.class) {
            return argumentType == Short.class;
        }
        if (parameterType == byte.class) {
            return argumentType == Byte.class;
        }
        if (parameterType == char.class) {
            return argumentType == Character.class;
        }
        return false;
    }

    private static Object invokeMethod(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new IllegalStateException("Failed to invoke Doris connector method " + method.getName(), cause);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Failed to invoke Doris connector method " + method.getName(), e);
        }
    }
}
