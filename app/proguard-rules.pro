# R8 for the release build. Google Play asks for 25% shrinking, optimization and obfuscation of the DEX code.
#
# What must NOT be touched: everything a project's code is compiled against or looks up by name while it plays inside the
# editor (its dex is loaded by this app's class loader), and the tools that find their own parts by reflection.
# Everything else (Google, AndroidX, Kotlin, Guava, Firebase, D8, unused parts of the bundled jars) is shrunk and renamed.
# tools/check_release_dex.py compares the finished APK with the classes the projects need.

# ---- the engine: own names in crash logs, behaviors and panels found by class name, Gson models
-keep class com.star4droid.** { *; }
-keep interface com.star4droid.** { *; }

# ---- the runtime a project's code uses (assets/cp.zip + template)
-keep class com.badlogic.** { *; }
-keep class box2dLight.** { *; }
-keep class shaders.** { *; }
-keep class net.mgsx.gltf.** { *; }
-keep class com.kotcrab.vis.** { *; }
-keep class com.esotericsoftware.** { *; }
-keep class org.objenesis.** { *; }
-keep class com.google.gson.** { *; }

# ---- compilers and tools that use reflection, message bundles or services
-keep class org.eclipse.jdt.** { *; }
-keep class org.eclipse.jgit.** { *; }
-keep class com.sun.tools.** { *; }
-keep class com.sun.source.** { *; }
-keep class javac.** { *; }
-keep class jdkx.** { *; }
-keep class javax.lang.model.** { *; }
-keep class javax.tools.** { *; }
-keep class javax.annotation.processing.** { *; }
# D8 (the Play button) finds its thread provider by name
-keep class com.android.tools.r8.threading.** { *; }
-keep class com.android.apksig.** { *; }
-keep class axml.** { *; }
-keep class xml.ml.** { *; }

# ---- copies of classes that Android has too (org.xmlpull, old Apache HTTP...): the phone uses its own, so the names must match
-keep,allowshrinking class org.xmlpull.** { *; }
-keep,allowshrinking class org.apache.http.** { *; }
-keep,allowshrinking class org.apache.commons.** { *; }
-keep,allowshrinking class com.android.internal.** { *; }
-keep,allowshrinking class android.** { *; }
-keep,allowshrinking class javax.** { *; }
-keep,allowshrinking class sun.** { *; }

# ---- code editor and its grammars
-keep class io.github.rosemoe.** { *; }
-keep class org.eclipse.tm4e.** { *; }
-keep class org.joni.** { *; }
-keep class org.jcodings.** { *; }
-keep class org.snakeyaml.** { *; }

# ---- made by name by Android libraries
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep public class * extends com.bumptech.glide.module.AppGlideModule

-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# renamed classes go to a package of their own: a project's class can never have the same name
-repackageclasses s2lib

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions,SourceFile,LineNumberTable,MethodParameters

# Desktop-only or optional classes the bundled jars mention and Android does not have
-ignorewarnings
