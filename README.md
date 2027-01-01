![](https://img.shields.io/maven-central/v/com.profesorfalken/jSensors.svg)
[![CI](https://github.com/profesorfalken/jSensors/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/profesorfalken/jSensors/actions/workflows/ci.yml)
[![Javadoc](https://javadoc.io/badge2/com.profesorfalken/jSensors/javadoc.svg)](https://javadoc.io/doc/com.profesorfalken/jSensors)
![](https://img.shields.io/badge/Java-8%2B-orange)
![](https://img.shields.io/github/license/profesorfalken/jSensors.svg)

# jSensors
Monitor hardware sensors from Java on Windows and Linux.

## Status ##

Actively maintained. Latest release: 4.0.1 (December 2026). Java 8+; Windows
and Linux. See [Releases](https://github.com/profesorfalken/jSensors/releases).

## Guides ##

- [Read CPU, GPU and disk temperatures in Java](https://profesorfalken.github.io/guides/read-cpu-temperature-java/)
  — runnable example in [`examples/read-cpu-temperature-java`](examples/read-cpu-temperature-java).

#### Windows Example Output ####

    Scanning sensors data...
    Found CPU component Intel Core i7-3770
    Sensors: 
    Temp CPU Core #1: 46.0 C
    Temp CPU Core #2: 43.0 C
    Temp CPU Core #3: 45.0 C
    Temp CPU Core #4: 45.0 C
    Temp CPU Package: 46.0 C
    Found GPU component AMD Radeon HD 7470
    Sensors: 
    Temp GPU Core: 53.0 C
    Found disk component ST250DM000-1BD141
    Sensors: 
    Temp Temperature: 34.0 C

#### Linux Example Output ####

    Scanning sensors data...
    Found CPU component: coretemp
    Sensors: 
    Temp Package id 0: 76.0 C
    Temp Core 0: 74.0 C
    Temp Core 1: 62.0 C
    Temp Core 2: 72.0 C
    Temp Core 3: 63.0 C
    Found disk component: nvme
    Sensors: 
    Temp Composite: 31.85 C
    Temp Sensor 1: 31.85 C

Components are named after the sensor chip they come from (`coretemp`, `nvme`, `acpitz`,
`it8728`...), which is what identifies them. Chips that do not map to a supported
component type (batteries, WiFi cards, USB-C power supplies) are reported under
`components.others`, so no sensor is lost.

**IMPORTANT NOTE:** if you are getting 0.0 as temperature value, try to launch as Administrator

## Installation ##

To install jSensors you can add the dependency to your software project management tool: http://mvnrepository.com/artifact/com.profesorfalken/jSensors/4.0.1

For example, for Maven you have just to add to your pom.xml: 

     <dependency>
          <groupId>com.profesorfalken</groupId>
          <artifactId>jSensors</artifactId>
          <version>4.0.1</version>
     </dependency>


## Basic Usage ##

**Requirements:** Java 8 or later.

### Use as a library ###

In order to retrieve sensors data, it is only necessary to call the method _components()_.

It will retrieve a list of hardware components: CPUs, GPUs, Disks and motherboards. Any other chip that exposes sensors (batteries, network cards, USB-C power supplies...) is returned in `components.others`, so no information is lost.

#### Get CPU sensors (temperature and fans) ####
```java
    Components components = JSensors.get.components();

    List<Cpu> cpus = components.cpus;
    if (cpus != null) {
        for (final Cpu cpu : cpus) {
            System.out.println("Found CPU component: " + cpu.name);
            if (cpu.sensors != null) {
              System.out.println("Sensors: ");
  
              //Print temperatures
              List<Temperature> temps = cpu.sensors.temperatures;
              for (final Temperature temp : temps) {
                  System.out.println(temp.name + ": " + temp.value + " C");
              }
  
              //Print fan speed
              List<Fan> fans = cpu.sensors.fans;
              for (final Fan fan : fans) {
                  System.out.println(fan.name + ": " + fan.value + " RPM");
              }
            }
        }
    }
```

Same for other hardware components as GPU or Disks.

On Windows the library keeps a PowerShell process open to read the sensors. Call `JSensors.get.close()` when your application shuts down, otherwise the process will keep the JVM alive.

### Use as a standalone application ###

First of all, download the JAR file containing all dependencies: https://repo1.maven.org/maven2/com/profesorfalken/jSensors/4.0.1/jSensors-4.0.1-jar-with-dependencies.jar

Execute jSensors and get all sensors data: 

```
    java -jar jSensors-4.0.1-jar-with-dependencies.jar
```

This will generate a console output. 


It is also possible to show a simple gui with all the sensors data:

```
    java -jar jSensors-4.0.1-jar-with-dependencies.jar --gui
```

Result:

![jSensorsGUI](https://raw.githubusercontent.com/profesorfalken/profesorfalken.github.io/master/files/jsensors-gui.png)

## Configuring jSensors ##

In order to change jSensors configuration you can either:

#### Override config file for your project ####

You only have to create in your classpath a file with the name _jsensors.properties_.

For the moment the only modifiable parameters (and its default values) are: 
    
    # Test mode
    # REAL: test on real hardware
    # STUB: use simulated/hardcoded results to test
    testMode=REAL
    # Stub Content
    # string value of the simulated results
    stubContent=""
    # Debug mode
    # If activated it logs in console all retrieved details
    debugMode=false
     
#### Override config element for one request ####
  
When performing a request we can easily override config elements: 
  
  ```java
      Map<String, String> overriddenConfig = new HashMap<String, String>();
      overriddenConfig.put("debugMode", "true");
  
      [...]
      Components components = JSensors.get.config(overriddenConfig).components();
  ```

## Troubleshooting ##

If no components are returned, the platform backend is the place to look:

* **Windows**: run the application as administrator, otherwise CPU temperature sensors are
  not available. The bundled LibreHardwareMonitor 4.0.0 needs .NET Framework 4.7.2 or later, included in
  Windows 10 1803 and newer, and it ships nine assemblies that add about 3 MB to the jar.
* **Linux**: jSensors uses `libsensors`; if it is not installed it falls back to the copy
  bundled in the jar. Compare with the `sensors` command to see what the system reports.
* Activate `debugMode` (or run the standalone jar with `--debug`) to log the raw data
  returned by the backend before it is parsed.
* Components whose type is not CPU, GPU, disk or motherboard are in
  `components.others`, so a sensor that "disappears" may simply be there.

## Used by ##

- [jHardware](https://github.com/profesorfalken/jHardware) — uses jSensors for
  temperature and fan data.

## Alternatives ##

- [LibreHardwareMonitor](https://github.com/LibreHardwareMonitor/LibreHardwareMonitor)
  — the Windows backend that jSensors bundles.
- [lm-sensors](https://github.com/lm-sensors/lm-sensors) — the Linux library and
  `sensors` command that jSensors reads through JNA.
- [OSHI](https://github.com/oshi/oshi) — broader OS and hardware inventory;
  jSensors focuses on sensors only.
