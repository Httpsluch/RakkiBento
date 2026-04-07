# ═══════════════════════════════════════════════════════════════════════════════
# RakkiBento POS — Optimized ProGuard Rules
# ═══════════════════════════════════════════════════════════════════════════════

# ── Global Attributes ─────────────────────────────────────────────────────────
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses, SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# ── Android & Jetpack Core ────────────────────────────────────────────────────
# Ensure ViewModels, Enums, and Parcelables are not stripped or renamed
-keep class * extends androidx.lifecycle.ViewModel { *; }

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepclassmembers class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}

# ── App Data & Room ───────────────────────────────────────────────────────────
# Room needs the Database and the generated _Impl classes
-keep class * extends androidx.room.RoomDatabase
-keep class com.rakkibento.pos.data.local.**_Impl { *; }

# Keep data entities for Room and Firestore serialization
-keep class com.rakkibento.pos.data.local.entities.** { *; }
-keep class com.rakkibento.pos.data.** { *; }

# ── WorkManager ───────────────────────────────────────────────────────────────
# WorkManager uses reflection to instantiate Workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
# Keep your specific worker classes
-keep class com.rakkibento.pos.utils.*Worker { *; }
-keep class com.rakkibento.pos.utils.SalesPDFExportWorker { *; }
-keep class com.rakkibento.pos.utils.SalesPDFBackupWorker { *; }
-dontwarn androidx.work.**

# ── Google API, Drive & Auth ──────────────────────────────────────────────────
-keep class com.google.api.** { *; }
-keep class com.google.apis.** { *; }
-keep class com.google.api.services.drive.** { *; }
-keep class com.google.api.client.** { *; }

# Keep fields annotated with @Key (used for JSON mapping in Google Client)
-keepclassmembers class * {
  @com.google.api.client.util.Key <fields>;
}

-keepclassmembers class * extends com.google.api.client.json.GenericJson { *** *; }
-keepclassmembers class * extends com.google.api.client.util.GenericData { *** *; }

-dontwarn com.google.api.client.extensions.android.**
-dontwarn com.google.api.client.googleapis.extensions.android.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn org.checkerframework.**

# ── Credential Manager & Google ID ───────────────────────────────────────────
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# ── Firebase & Firestore ─────────────────────────────────────────────────────
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
# gRPC warnings (Firestore dependency)
-dontwarn io.grpc.**
-dontwarn com.google.common.util.concurrent.**

# ── BouncyCastle & jBCrypt ────────────────────────────────────────────────────
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-keep class org.mindrot.jbcrypt.** { *; }

# ── Thermal Printer (ESCPOS) ──────────────────────────────────────────────────
-keep class com.github.DantSu.** { *; }
-dontwarn com.github.DantSu.**

# ── Cloudinary & Coil ─────────────────────────────────────────────────────────
-keep class com.cloudinary.** { *; }
-dontwarn com.cloudinary.android.download.glide.**
-dontwarn com.cloudinary.android.download.picasso.**
-dontwarn com.bumptech.glide.**
-dontwarn com.squareup.picasso.**

-keep class io.coil.** { *; }
-dontwarn io.coil.**

# ── Coroutines & Networking ───────────────────────────────────────────────────
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**
-dontwarn kotlin.reflect.**

-keep class com.google.gson.** { *; }
-keepnames class * implements com.google.gson.TypeAdapterFactory
-keepnames class * implements com.google.gson.JsonSerializer
-keepnames class * implements com.google.gson.JsonDeserializer

-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn org.conscrypt.**
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# ── Miscellaneous Suppressions ───────────────────────────────────────────────
-dontwarn javax.annotation.**
-dontwarn sun.misc.**
-dontwarn java.lang.invoke.**
-dontwarn org.apache.http.**
-dontwarn android.net.http.**
-keepclasseswithmembernames class * { native <methods>; }
