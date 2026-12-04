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
package com.profesorfalken.jsensors.manager.windows.powershell;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Date;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Builds the PowerShell script that reads the sensors through LibreHardwareMonitor.
 * <p>
 * LibreHardwareMonitor is not a single DLL like OpenHardwareMonitor was: it depends on
 * eight assemblies that are not part of the framework. They are extracted to one folder
 * and loaded with {@code LoadFrom}, which probes the directory of the loaded assembly,
 * so the dependencies are found. {@code LoadFile} does not.
 *
 * @author Javier Garcia Alonso
 */
class PowerShellScriptHelper {

	private static final Logger LOGGER = LoggerFactory.getLogger(PowerShellScriptHelper.class);

	private static final String LINE_BREAK = "\r\n";

	private static final String LIBRARY = "LibreHardwareMonitorLib";

	// The transitive closure of the library, computer from its assembly references. Order
	// matters: every assembly is preloaded before the ones that depend on it.
	private static final String[] LIBRARIES = {
			"System.Runtime.CompilerServices.Unsafe", "System.Buffers", "System.Numerics.Vectors",
			"System.Memory", "BlackSharp.Core", "HidSharp", "DiskInfoToolkit", "RAMSPDToolkit-NDD",
			LIBRARY
	};

	private static File tmpFile = null;

	private static File libraryDirectory = null;

	// Hides constructor
	private PowerShellScriptHelper() {
	}

	/**
	 * Generates the PowerShell script, writing it to a temporary file.
	 *
	 * @return the path of the generated script
	 */
	static String generateScript() {
		if (tmpFile != null && tmpFile.exists()) {
			return tmpFile.getAbsolutePath();
		}

		try {
			File scriptFile = createWriteTempFile(getPowerShellScript());
			if (scriptFile != null) {
				tmpFile = scriptFile;
			}
			return scriptFile != null ? scriptFile.getAbsolutePath() : null;
		} catch (IOException ioex) {
			LOGGER.error("Unexpected error creating the PowerShell script", ioex);
			return null;
		}
	}

	private static File createWriteTempFile(String script) throws IOException {
		File scriptFile = File.createTempFile("jsensors_" + new Date().getTime(), ".ps1");
		scriptFile.deleteOnExit();
		try (FileWriter writer = new FileWriter(scriptFile)) {
			writer.write(script);
		}
		return scriptFile;
	}

	/**
	 * Extracts the library and its dependencies to a folder, keeping their real names.
	 */
	private static synchronized File extractLibraries() {
		File directory = libraryFolder();

		for (String name : LIBRARIES) {
			File target = new File(directory, name + ".dll");

			try (InputStream resource = PowerShellScriptHelper.class.getResourceAsStream("/lib/win/" + name + ".dll")) {
				if (resource == null) {
					LOGGER.error("Cannot find the embedded library {}", name);
					continue;
				}
				Files.copy(resource, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
				// deleteOnExit() on the folder does not remove the files inside it, so
				// every JVM left 2.9 MB of DLLs in the temp folder
				target.deleteOnExit();
			} catch (IOException ioex) {
				LOGGER.error("Unexpected error extracting the library " + name, ioex);
			}
		}

		return directory;
	}

	/**
	 * Folder that holds the libraries of this run.
	 * <p>
	 * A fixed folder was used before, and the files that already existed were skipped: a
	 * DLL planted there by another process of the same user would be loaded — dangerous
	 * when running elevated — and an old one survived an update of the library.
	 *
	 * @return folder created for this JVM
	 */
	static File extractLibrariesForTest() {
		return extractLibraries();
	}

	private static synchronized File libraryFolder() {
		if (libraryDirectory == null) {
			try {
				libraryDirectory = Files.createTempDirectory("jsensors-lhm").toFile();
				libraryDirectory.deleteOnExit();
			} catch (IOException ioex) {
				LOGGER.error("Cannot create the folder for the LibreHardwareMonitor libraries", ioex);
				libraryDirectory = new File(System.getProperty("java.io.tmpdir"), "jsensors-lhm");
				libraryDirectory.mkdirs();
			}
		}
		return libraryDirectory;
	}

	private static String getPowerShellScript() {
		File directory = extractLibraries();

		StringBuilder code = new StringBuilder();

		code.append("$lib = '").append(directory.getAbsolutePath().replace("'", "''")).append("'")
				.append(LINE_BREAK);

		for (String name : LIBRARIES) {
			if (LIBRARY.equals(name)) {
				continue;
			}
			code.append("$path = Join-Path $lib '").append(name).append(".dll'").append(LINE_BREAK);
			code.append("if (Test-Path $path) { try { [System.Reflection.Assembly]::LoadFrom($path) | Out-Null } catch { } }")
					.append(LINE_BREAK);
		}

		code.append("[System.Reflection.Assembly]::LoadFrom((Join-Path $lib '").append(LIBRARY)
				.append(".dll')) | Out-Null").append(LINE_BREAK);

		code.append("$PC = New-Object LibreHardwareMonitor.Hardware.Computer").append(LINE_BREAK);

		// Properties are enabled only when they exist, so a future version of the library
		// that renames one does not abort the whole script
		for (String property : new String[]{"IsCpuEnabled", "IsGpuEnabled", "IsMemoryEnabled",
				"IsMotherboardEnabled", "IsControllerEnabled", "IsStorageEnabled", "IsNetworkEnabled",
				"IsPsuEnabled", "IsBatteryEnabled"}) {
			code.append("if ($PC.PSObject.Properties['").append(property).append("']) { $PC.")
					.append(property).append(" = $true }").append(LINE_BREAK);
		}

		code.append("$PC.Open()").append(LINE_BREAK);

		code.append("function Get-JSensorsComponentType($type) {").append(LINE_BREAK);
		code.append("  switch ($type) {").append(LINE_BREAK);
		code.append("    'Cpu' { return 'CPU' }").append(LINE_BREAK);
		code.append("    'GpuNvidia' { return 'GPU' }").append(LINE_BREAK);
		code.append("    'GpuAmd' { return 'GPU' }").append(LINE_BREAK);
		code.append("    'GpuIntel' { return 'GPU' }").append(LINE_BREAK);
		code.append("    'Storage' { return 'DISK' }").append(LINE_BREAK);
		code.append("    'Motherboard' { return 'MOBO' }").append(LINE_BREAK);
		code.append("    'SuperIO' { return 'MOBO' }").append(LINE_BREAK);
		code.append("    default { return 'OTHER' }").append(LINE_BREAK);
		code.append("  }").append(LINE_BREAK);
		code.append("}").append(LINE_BREAK);

		code.append("function Write-JSensorsHardware($hw) {").append(LINE_BREAK);
		code.append("  $hw.Update()").append(LINE_BREAK);
		code.append("  Write-Output '[COMPONENT]'").append(LINE_BREAK);
		code.append("  Write-Output (Get-JSensorsComponentType $hw.HardwareType)").append(LINE_BREAK);
		// Some hardware (NVMe disks) reports an empty name: use the type instead of leaving
		// the component without a label
		code.append("  $name = $hw.Name").append(LINE_BREAK);
		code.append("  if ([string]::IsNullOrWhiteSpace($name)) { $name = $hw.HardwareType }").append(LINE_BREAK);
		code.append("  Write-Output ('Label: ' + $name)").append(LINE_BREAK);
		code.append("  foreach ($sensor in $hw.Sensors) {").append(LINE_BREAK);
		code.append("    if ($null -eq $sensor.Value) { continue }").append(LINE_BREAK);
		// A sensor without a name would be reported as a bare "Load :", several times
		code.append("    $sensorName = $sensor.Name").append(LINE_BREAK);
		code.append("    if ([string]::IsNullOrWhiteSpace($sensorName)) { $sensorName = [string]$sensor.SensorType }").append(LINE_BREAK);
		code.append("    switch ($sensor.SensorType) {").append(LINE_BREAK);
		code.append("      'Temperature' { Write-Output ('Temp ' + $sensorName + ': ' + $sensor.Value) }")
				.append(LINE_BREAK);
		code.append("      'Fan' { Write-Output ('Fan ' + $sensorName + ': ' + $sensor.Value) }").append(LINE_BREAK);
		code.append("      'Load' { Write-Output ('Load ' + $sensorName + ': ' + $sensor.Value) }").append(LINE_BREAK);
		code.append("    }").append(LINE_BREAK);
		code.append("  }").append(LINE_BREAK);
		code.append("  foreach ($sub in $hw.SubHardware) { Write-JSensorsHardware $sub }").append(LINE_BREAK);
		code.append("}").append(LINE_BREAK);

		code.append("foreach ($hw in $PC.Hardware) { Write-JSensorsHardware $hw }").append(LINE_BREAK);
		code.append("$PC.Close()").append(LINE_BREAK);

		return code.toString();
	}
}
