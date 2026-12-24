# AgriMarket Intelligence AI 2.0 — R8 / ProGuard Keep Rules
# Preserve line numbers for readable crash reports while hiding original filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,RuntimeVisibleAnnotations,*Annotation*,EnclosingMethod,InnerClasses

# Firestore POJO serialization models (used via DocumentSnapshot.toObjects)
-keep class com.example.data.MarketObservation { *; }
-keep class com.example.data.ProduceListing { *; }
-keep class com.example.data.SoilReport { *; }
-keep class com.example.data.InsuranceDraft { *; }
-keep class com.example.data.PriceAlert { *; }
-keep class com.example.data.CropCycle { *; }
-keep class com.example.data.FarmExpense { *; }
-keep class com.example.data.BuyerRequirement { *; }
-keep class com.example.data.UserProfile { *; }
-keep class com.example.data.ProduceEnquiry { *; }

# Moshi & Retrofit DTOs / interfaces (Open-Meteo API)
-keep class com.example.data.OpenMeteoResponse { *; }
-keep class com.example.data.CurrentWeatherDto { *; }
-keep class com.example.data.DailyWeatherDto { *; }
-keep class com.example.data.*JsonAdapter { *; }
-keepinterface com.example.data.OpenMeteoApi { *; }
-keepinterface com.example.data.OpenMeteoArchiveApi { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# Firebase AI Logic, App Check, Auth & Credential Manager
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# JobService entry point instantiated by Android OS
-keep class com.example.core.AgriBackgroundRefreshJobService { *; }

# APMARKFED Procurement Moshi DTOs & Retrofit API interface
-keep class com.example.data.procurement.** { *; }
-keepinterface com.example.data.procurement.ProcurementApiService { *; }

