# UniFFI generated bindings are reached through JNA reflection.
-keep class com.trilink.core.** { *; }

# JNA
-dontwarn java.awt.**
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.* { public *; }
