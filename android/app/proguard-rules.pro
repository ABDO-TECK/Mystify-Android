# Keep JNI bridge methods called from native Rust code.
-keepclasseswithmembernames class com.mystify.android.core.MystifyNative {
    native <methods>;
}
