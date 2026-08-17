# kotlinx.serialization keeps generated serializers reachable via reflection on the
# companion; the plugin ships consumer rules, these cover the @Serializable classes.
-keepclassmembers class com.theogordon.commutenow.** {
    *** Companion;
}
-keepclasseswithmembers class com.theogordon.commutenow.** {
    kotlinx.serialization.KSerializer serializer(...);
}
