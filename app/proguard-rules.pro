# ═══════════════════════════════════════════════════════════════════════════════
# RakkiBento POS — ProGuard Rules
# ═══════════════════════════════════════════════════════════════════════════════

# ── Attributes (required by reflection-heavy libraries) ──────────────────────
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses
-keepattributes SourceFile,LineNumberTable   # readable crash logs in Firebase/Play
-renamesourcefileattribute SourceFile

# ── App data entities ─────────────────────────────────────────────────────────
# Room and Firestore use reflection to map field names. Without this, all
# @Entity and @Document classes will have their fields renamed and break.
-keep class com.rakkibento.pos.data.local.entities.** { *; }
-keep class com.rakkibento.pos.data.** { *; }
-keepclasseswithmembernames class * { native <methods>; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel { public <init>(...);}

# ── Room ──────────────────────────────────────────────────────────────────────
# Room usually handles its own rules, but these help prevent shrinking issues
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Dao interface *
-dontwarn androidx.room.paging.**

# ── Firebase ──────────────────────────────────────────────────────────────────
# Firestore uses reflection to serialize/deserialize your objects.
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.android.gms.** { *; }
-keepnames class com.google.firebase.firestore.FieldValue
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# ── Firebase Auth / Google Sign-In ───────────────────────────────────────────
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**

# ── Google Drive API ─────────────────────────────────────────────────────────
# The Google API client uses reflection heavily for JSON serialisation.
-keep class com.google.api.** { *; }
-keep class com.google.apis.** { *; }
-keep class com.google.api.services.drive.** { *; }
-keep class com.google.api.client.** { *; }
-keep class com.google.api.client.googleapis.** { *; }
-keep class com.google.api.client.json.** { *; }
-keep class com.google.api.client.http.** { *; }
-keepclassmembers class * extends com.google.api.client.json.GenericJson { *** *; }
-keepclassmembers class * extends com.google.api.client.util.GenericData { *** *; }
-keep class com.google.api.client.json.gson.** { *; }
-dontwarn com.google.api.**
-dontwarn com.google.apis.**
# Required by google-api-client-android to suppress legacy Apache HTTP warnings
-dontwarn org.apache.http.**
-dontwarn android.net.http.**

# ── gRPC (Firestore transport) ────────────────────────────────────────────────
-keep class io.grpc.** { *; }
-dontwarn io.grpc.**
-keep class io.perfmark.** { *; }
-dontwarn io.perfmark.**

# ── WorkManager ───────────────────────────────────────────────────────────────
# WorkManager discovers Worker classes by name at runtime.
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.CoroutineWorker
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.work.** { *; }
-dontwarn androidx.work.**

# ── jBCrypt (local password hashing) ─────────────────────────────────────────
# Prevents the hashing logic from being optimized away or broken
-keep class org.mindrot.jbcrypt.** { *; }

# ── BouncyCastle (Firebase scrypt offline verification) ───────────────────────
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# 6. Cloudinary and Coil
# These libraries generally have their own rules, but adding these ensures
# that your image loading works after the app is signed.
-keep class com.cloudinary.** { *; }
-dontwarn com.cloudinary.**
-keep class io.coil.** { *; }

# ── Kotlin coroutines ─────────────────────────────────────────────────────────
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**
-dontwarn kotlin.reflect.**

# ── Gson (used by Google API client) ─────────────────────────────────────────
-keep class com.google.gson.** { *; }
-keepnames class * implements com.google.gson.TypeAdapterFactory
-keepnames class * implements com.google.gson.JsonSerializer
-keepnames class * implements com.google.gson.JsonDeserializer
-dontwarn com.google.gson.**

# ── Miscellaneous suppressions ────────────────────────────────────────────────
-dontwarn javax.annotation.**
-dontwarn sun.misc.**
-dontwarn java.lang.invoke.**