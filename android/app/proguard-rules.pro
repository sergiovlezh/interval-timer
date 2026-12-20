# Preserve source file names and line numbers for readable stack traces with mapping.txt
-keepattributes SourceFile,LineNumberTable

# Keep enum names/values for SettingsDataStore (uses enumValueOf<T> and Enum.name)
-keepclassmembers enum com.sergiovlezh.intervaltimer.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Navigation 3 NavKey routes & kotlinx.serialization models/serializers across R8 full mode
-keep,includedescriptorclasses class com.sergiovlezh.intervaltimer.AppRoute { *; }
-keep,includedescriptorclasses class * implements com.sergiovlezh.intervaltimer.AppRoute { *; }
-keep,includedescriptorclasses @kotlinx.serialization.Serializable class com.sergiovlezh.intervaltimer.** { *; }
-keepclassmembers class com.sergiovlezh.intervaltimer.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.sergiovlezh.intervaltimer.**$$serializer {
    *;
}
