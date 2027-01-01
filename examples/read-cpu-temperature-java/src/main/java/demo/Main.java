package demo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.profesorfalken.jsensors.JSensors;
import com.profesorfalken.jsensors.model.components.Component;
import com.profesorfalken.jsensors.model.components.Components;
import com.profesorfalken.jsensors.model.sensors.Fan;
import com.profesorfalken.jsensors.model.sensors.Load;
import com.profesorfalken.jsensors.model.sensors.Temperature;

public class Main {
    public static void main(String[] args) {
        Components components;
        if (args.length > 0 && "--stub".equals(args[0])) {
            Map<String, String> config = new HashMap<String, String>();
            config.put("testMode", "STUB");
            config.put("stubContent",
                    "[COMPONENT]\nCPU\nLabel: Demo CPU\nTemp temp1: 42.5\nFan fan1: 1200.0\n");
            components = JSensors.get.config(config).components();
        } else {
            components = JSensors.get.components();
        }

        print("CPUs", components.cpus);
        print("GPUs", components.gpus);
        print("Disks", components.disks);
        print("Motherboards", components.mobos);
        print("Other components", components.others);

        // On Windows this stops the PowerShell process that reads the sensors.
        JSensors.get.close();
    }

    private static void print(String label, List<? extends Component> list) {
        System.out.println(label + ":");
        if (list == null || list.isEmpty()) {
            System.out.println("  (none)");
            return;
        }
        for (Component component : list) {
            System.out.println("  " + component.name);
            if (component.sensors == null) {
                continue;
            }
            if (component.sensors.temperatures != null) {
                for (Temperature temperature : component.sensors.temperatures) {
                    System.out.println("    Temp " + temperature.name + ": "
                            + temperature.value + " C");
                }
            }
            if (component.sensors.fans != null) {
                for (Fan fan : component.sensors.fans) {
                    System.out.println("    Fan " + fan.name + ": " + fan.value + " RPM");
                }
            }
            if (component.sensors.loads != null) {
                for (Load load : component.sensors.loads) {
                    System.out.println("    Load " + load.name + ": " + load.value + " %");
                }
            }
        }
    }
}
