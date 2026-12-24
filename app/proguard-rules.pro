# Readable crash reports in Crashlytics.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Gson fills these by field name.
-keep class exchangerates.complexprogrammer.uz.models.** { *; }
-keepclassmembers class exchangerates.complexprogrammer.uz.services.RatesRepository$StoredHistory { <fields>; <init>(); }
