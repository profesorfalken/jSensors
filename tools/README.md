# Tools

## librehardwaremonitor-probe.ps1

Run it in an elevated Windows PowerShell 5.1 to check that LibreHardwareMonitor 0.9.6
can be loaded from PowerShell and to dump every hardware and sensor it sees. It is the
probe used to validate the dependency set before shipping it inside the library.

The library is distributed as a .NET Framework 4.7.2 assembly which depends on eight
DLLs that are not part of the framework. The transitive closure, computed from the
assembly metadata, is:

| Assembly | Size |
| --- | --- |
| LibreHardwareMonitorLib | 1,175 KB |
| DiskInfoToolkit | 904 KB |
| HidSharp | 263 KB |
| RAMSPDToolkit-NDD | 233 KB |
| System.Memory | 145 KB |
| System.Numerics.Vectors | 110 KB |
| BlackSharp.Core | 33 KB |
| System.Buffers | 24 KB |
| System.Runtime.CompilerServices.Unsafe | 19 KB |

2.8 MB in total, against 3.5 MB for the whole release zip.

`Assembly.LoadFile` does not probe the directory of the loaded assembly, so the
dependencies are not found even when they sit next to it. The probe preloads them and
uses `LoadFrom`, which does probe that directory.
