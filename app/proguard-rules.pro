# Loaded by Xposed/LSPosed through assets/xposed_init.
-keep class ltd.tgwgroup.ansit.TriggerHook { *; }
# Launched by name in app_process and used by the root diagnostics; keep its entry points stable.
-keep class ltd.tgwgroup.ansit.RootMain { *; }
# Xposed API is compileOnly and supplied by the framework at runtime.
-dontwarn de.robv.android.xposed.**

# ML Kit bundled OCR: RootMain initializes these registrars directly and the native
# pipeline looks up PipelineException and its native entry class by name.
-keep class com.google.mlkit.common.internal.CommonComponentRegistrar { *; }
-keep class com.google.mlkit.vision.common.internal.VisionCommonRegistrar { *; }
-keep class com.google.mlkit.vision.text.internal.TextRegistrar { *; }
-keep class com.google.android.libraries.vision.visionkit.pipeline.alt.PipelineException { *; }
-keep class com.google.android.libraries.vision.visionkit.pipeline.alt.NativePipelineImpl { *; }
