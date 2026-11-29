# Keep Kotlin serialization metadata for workspace sidecar models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# Room and data classes are reflected over at runtime.
-keep class com.aurelia.study.domain.model.** { *; }
-keep class com.aurelia.study.data.cache.** { *; }
