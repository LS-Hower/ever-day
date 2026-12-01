# ever-day R8 规则
#
# 数据包与配对身份都用 Gson 的 JsonObject 手工构造，不依赖反射，
# 因此不需要保留任何模型类。

# zxing 内部有少量可选依赖，缺失时不应阻断构建
-dontwarn com.google.zxing.**
-keep class com.google.zxing.** { *; }

# Room：只保留数据库基类，实体由生成的代码引用
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# 保留行号信息，便于线上排错（不含源文件名）
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
