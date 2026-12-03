/*
 * Copyright 2016-2018 Javier Garcia Alonso.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.profesorfalken.jsensors.manager.windows;

import com.profesorfalken.jsensors.manager.SensorsManager;
import com.profesorfalken.jsensors.manager.windows.powershell.PowerShellOperations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MS Windows implementation of SensorManager that gets the sensors using a PowerShell
 * script and LibreHardwareMonitor.
 * <p>
 * The script already writes the normalized format, so there is nothing to parse here:
 * component types and sensor names are resolved while the hardware tree is walked.
 *
 * @author Javier Garcia Alonso
 */
public class WindowsSensorsManager extends SensorsManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(WindowsSensorsManager.class);

    @Override
    public String getSensorsData() {

        String sensorsData = PowerShellOperations.GET.getRawSensorsData();

        if (debugMode) {
            LOGGER.info("SensorData: " + sensorsData);
        }

        return sensorsData;
    }
}
