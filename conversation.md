# 修复 HanziSimilar.similar() 线程安全问题

> **Workspace:** /home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60

---

**User**

HanziSimilarHelper.similar()  使用 static final 的  DEFAULT_INSTANCE ，在高并发场景下  HanziSimilar.similar()  方法内部通过 context 读取各维度数据 Map，而 Map 是 HashMap（非线程安全）。多线程并发读取 HashMap 在 Java 8 中可能导致 CPU 100% 死循环（hash 碰撞链表成环）。请将数据 Map 改为  ConcurrentHashMap  或确保初始化后不再修改。

**Assistant**

我来分析这个并发安全问题。首先让我找到相关的代码文件。

让我读取关键文件来分析问题：

现在让我查看 `IHanziData` 接口以及各个数据实现类，了解 `dataMap()` 返回的 Map 类型：



让我再检查一下 `HanziSimilarBs` 和相关相似度计算类，确认是否有地方在运行时修改这些 Map：


让我再检查一下 `HanziSimilarListData` 相关的类，看看是否也有类似的 Map 并发问题：



现在我已经全面了解了问题。让我创建修复计划：



## 问题分析

通过代码审查，我发现了以下并发安全问题：

1. **5 个数据类**（[BushouData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/BushouData.java)、[SijiaoData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/SijiaoData.java)、[UserDefineData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/UserDefineData.java)、[JiegouData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/JiegouData.java)、[BihuashuData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/BihuashuData.java)）都使用 `static final HashMap` 存储数据，且 `dataMap()` 直接返回原始 Map 引用，存在被外部修改的风险。

2. **[HanziSimilarListData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/core/HanziSimilarListData.java)** 中使用了延迟初始化 + DCL，但底层是 `HashMap`，并发场景下可能有问题。

现在开始修复：



现在修复 SijiaoData.java：





现在修复 UserDefineData.java：








现在修复 JiegouData.java：








现在修复 BihuashuData.java：











现在修复 [HanziSimilarListData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/core/HanziSimilarListData.java)。这个类使用了延迟初始化 + DCL，但底层是 HashMap，存在并发安全隐患。我将使用 `ConcurrentHashMap` 并优化初始化逻辑：






现在验证编译是否通过。先看看项目的构建配置：








是 Maven 项目，让我编译验证：





编译通过！让我再运行一下测试确保功能正常：







所有测试通过！让我更新任务状态：








## 修复完成

已成功修复了 `HanziSimilarHelper` 在高并发场景下的 HashMap 并发安全问题。

### 问题分析

- **`HanziSimilarHelper** 使用 `static final` 的 `DEFAULT_INSTANCE` 单例，在多线程环境下共享
- 各维度数据 Map（部首、四角、笔画、结构、用户自定义）底层都是 `HashMap`，非线程安全
- Java 8 中多线程并发读取/修改 HashMap 可能导致链表成环，引发 CPU 100% 死循环

### 修复方案

#### 1. 五个静态数据类（初始化后不再修改）

对以下 5 个数据类，使用 `Collections.unmodifiableMap()` 包装，确保初始化后不可修改：

- [BushouData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/BushouData.java) — 偏旁部首数据
- [SijiaoData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/SijiaoData.java) — 四角编码数据
- [UserDefineData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/UserDefineData.java) — 用户自定义数据
- [JiegouData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/JiegouData.java) — 汉字结构数据
- [BihuashuData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/support/data/BihuashuData.java) — 笔画数数据

**修改要点**：
- 在静态初始化块中先用临时 `HashMap` 加载数据
- 加载完成后用 `Collections.unmodifiableMap()` 包装并赋值给 `static final` 字段
- 由 JVM 类加载机制保证安全发布，且不可被外部修改

#### 2. 延迟初始化数据类

[HanziSimilarListData.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-067/JY-067-60/src/main/java/com/github/houbb/nlp/hanzi/similar/core/HanziSimilarListData.java) — 相似列表数据

**修改要点**：
- 使用 `ConcurrentHashMap` 替代 `HashMap`
- 将 `synchronized(map)` 改为 `synchronized(HanziSimilarListData.class)`，避免空指针风险
- 采用本地变量 `tempMap` 预加载，加载完成后一次性赋值给 `volatile` 字段，确保安全发布

### 验证结果

✅ 编译通过  
✅ 所有测试通过

---

