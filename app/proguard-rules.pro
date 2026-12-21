# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.tally.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.tally.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
