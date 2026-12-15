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

import org.apache.flink.configuration.ConfigOption;
import org.apache.flink.configuration.ConfigOptions;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.configuration.ReadableConfig;

import java.util.Map;

public final class SavepointOptionUtils {

    public static final String SAVEPOINT_PATH_KEY = "execution.savepoint.path";
    public static final String SAVEPOINT_IGNORE_UNCLAIMED_STATE_KEY = "execution.savepoint.ignore-unclaimed-state";

    private static final String STATE_RECOVERY_SAVEPOINT_PATH_KEY = "execution.state-recovery.path";
    private static final String STATE_RECOVERY_SAVEPOINT_IGNORE_UNCLAIMED_STATE_KEY =
            "execution.state-recovery.ignore-unclaimed-state";

    private static final ConfigOption<String> SAVEPOINT_PATH = ConfigOptions.key(STATE_RECOVERY_SAVEPOINT_PATH_KEY)
            .stringType()
            .noDefaultValue()
            .withDeprecatedKeys(SAVEPOINT_PATH_KEY);

    private static final ConfigOption<Boolean> SAVEPOINT_IGNORE_UNCLAIMED_STATE = ConfigOptions.key(
                    STATE_RECOVERY_SAVEPOINT_IGNORE_UNCLAIMED_STATE_KEY)
            .booleanType()
            .defaultValue(false)
            .withDeprecatedKeys(SAVEPOINT_IGNORE_UNCLAIMED_STATE_KEY);

    private SavepointOptionUtils() {}

    public static String getSavepointPath(ReadableConfig configuration) {
        return configuration.get(SAVEPOINT_PATH);
    }

    public static String getSavepointPath(Map<String, String> configuration) {
        if (configuration == null) {
            return null;
        }
        String savepointPath = configuration.get(STATE_RECOVERY_SAVEPOINT_PATH_KEY);
        return savepointPath != null ? savepointPath : configuration.get(SAVEPOINT_PATH_KEY);
    }

    public static boolean getSavepointIgnoreUnclaimedState(ReadableConfig configuration) {
        return configuration.get(SAVEPOINT_IGNORE_UNCLAIMED_STATE);
    }

    public static void setSavepointPath(Configuration configuration, String savepointPath) {
        configuration.setString(SAVEPOINT_PATH_KEY, savepointPath);
    }

    public static void setSavepointIgnoreUnclaimedState(Configuration configuration, boolean ignoreUnclaimedState) {
        configuration.setString(SAVEPOINT_IGNORE_UNCLAIMED_STATE_KEY, String.valueOf(ignoreUnclaimedState));
    }
}
