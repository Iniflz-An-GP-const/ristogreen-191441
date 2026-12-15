# Full name obfuscation ON (R8 shrink + optimize + rename). The keeps below protect every by-name
# lookup (nav routes, serialization, @Serializable/persisted models, manifest components) so renaming
# is safe. Do NOT add -dontobfuscate.
-keep class kotlin.Metadata { *; }
-keepclassmembers class ** { @kotlin.jvm.JvmStatic *; @kotlin.jvm.JvmField *; }
-dontwarn kotlin.**
# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**
# Serialization
-keepattributes *Annotation*, InnerClasses
-keepclasseswithmembers class **.*$serializer { static **.*$serializer INSTANCE; }
-keep,includedescriptorclasses class **$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class ** { *** Companion; *** INSTANCE; kotlinx.serialization.KSerializer serializer(...); public <init>(...); }
# Navigation routes + enum nav args (mandatory)
-keep class d7man.ristogreen.digital.ui.composable.navigation.NavRoute { *; }
-keep class d7man.ristogreen.digital.ui.composable.navigation.NavRoute$* { *; }
-keep class d7man.ristogreen.digital.data.model.** { *; }
# Every @Serializable / persisted model
-keep @kotlinx.serialization.Serializable class d7man.ristogreen.digital.** { *; }
# Manifest-referenced components
-keep class d7man.ristogreen.digital.DIRILApplication { *; }
-keep class d7man.ristogreen.digital.MainActivity { *; }
-keep class d7man.ristogreen.digital.service.ZorbixAppFirebaseMessagingService { *; }
# Koin
-keep class org.koin.** { *; }
-dontwarn org.koin.**
# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Database class * { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.TypeConverter class * { *; }
-dontwarn androidx.room.**
# DataStore
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**
# GAID / play-services
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
# Firebase (FCM integration present)
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
# Compose
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**
# Coil
-dontwarn coil.**
# OkHttp / Okio (WebView deps)
-dontwarn okhttp3.**
-dontwarn okio.**
# Crash-trace line numbers (de-obfuscate via mapping.txt)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
