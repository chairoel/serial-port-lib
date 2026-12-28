# JNI looks up this class and field by name.
-keep class com.mascill.serialport.access.SerialPort { *; }
-keepclassmembers class com.mascill.serialport.access.SerialPort {
    java.io.FileDescriptor mFd;
}
