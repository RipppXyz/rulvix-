# Consumer proguard rules for :core module
-keep class kotlin.coroutines.jvm.internal.SpillingKt { *; }
-keep class com.dokar.quickjs.** { *; }
-keep class com.rulvix.core.sync.supabase.** { *; }
-keepclassmembers class com.rulvix.core.sync.supabase.** { *; }
-keep class com.rulvix.core.gifts.** { *; }
-keepclassmembers class com.rulvix.core.gifts.** { *; }
