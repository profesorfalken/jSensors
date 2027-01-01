# Read CPU temperatures from Java

Runnable example for the guide
<https://profesorfalken.github.io/guides/read-cpu-temperature-java/>.

```bash
mvn -q compile exec:java
mvn -q compile exec:java -Dexec.args="--stub"
```

It uses the published `com.profesorfalken:jSensors:4.0.1` artifact. The first
command reads real hardware; the second uses `testMode=STUB` and works without
sensors. On Windows, run as administrator to see CPU temperatures and call
`JSensors.get.close()` before the application exits.
