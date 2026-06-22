# Default ProGuard rules are included via getDefaultProguardFile above.

# ── kotlinx.serialization ────────────────────────────────────────────────────
# Keep the serialization runtime
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep the @Serializable data classes so their fields are not renamed/removed
-keep,includedescriptorclasses class com.sammydev.todowidget.data.** { *; }

# Keep the generated serializer companion objects
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep the serialization plugin-generated classes
-keep class kotlinx.serialization.** { *; }

# ── Glance / AppWidget ───────────────────────────────────────────────────────
-keep class androidx.glance.** { *; }
-keep class com.sammydev.todowidget.widget.** { *; }

# ── General Kotlin ───────────────────────────────────────────────────────────
-keepclassmembers class **$WhenMappings {
    <fields>;
}
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}
