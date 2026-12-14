# ---------- 熊猫TV桌面 R8 规则 ----------
# 自家类全保留：都是界面/媒体入口，R8 删字段反而容易踩运行时反射，收益也不大
-keep class com.pandadesk.tvlauncher.** { *; }

# 泛型签名、注解、内部类名（Media3 / AndroidX 运行时按名字找东西）
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Media3（ExoPlayer）：官方不要求额外规则，但播放器扩展/渲染器会按名字反射
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# ZXing：二维码生成用，纯 Java，无反射，但保留公共 API 免得 R8 内联炸栈
-keep class com.google.zxing.** { *; }

# Kotlin 协程 / 可空注解
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlinx.coroutines.**
