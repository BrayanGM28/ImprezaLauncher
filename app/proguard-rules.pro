# Reglas ProGuard / R8 para ImprezaLauncher
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Dadb (ADB local)
-dontwarn dev.mobile.dadb.**
-keep class dev.mobile.dadb.** { *; }

# Coroutines
-dontwarn kotlinx.coroutines.**
