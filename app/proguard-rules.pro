# ever-day R8 规则
#
# 数据包用 Gson 的 JsonObject 手工构造，不依赖反射，因此不需要保留任何模型类。

# Room：只保留数据库基类，实体由生成的代码引用
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# 保留行号信息，便于线上排错（不含源文件名）
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
