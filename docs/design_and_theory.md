# abacus 设计与理论

> 对应 `overhaul` 分支重构（commit 25aaf5e）。本文记录整体架构、技术框架设计、
> 背后的数学/数值原理，并以特例分析验证设计决策。测试溯源见 `src/test/java`。

---

## 1. 整体架构

### 1.1 分层

```
┌─────────────────────────────────────────────────────────────────┐
│ API 层        Calculator(builder) · CompiledExpression          │
│               CalcSettings · CalcMode · Abacus(数值facade)       │
├─────────────────────────────────────────────────────────────────┤
│ 编排层        Evaluator：Ziv 双次求值校验 · 升位调度              │
│               finish() 单一出口凑整 · listener 缓冲回放           │
├─────────────────────────────────────────────────────────────────┤
│ 算术内核      Arithmetic：三态分发（符号/数值/遗留逐步）          │
│               PowerNormalizer：因数分解·指数合并·坍缩             │
│               IrrationalEval：牛顿迭代 sqrt/q次根 · 整数 isqrt    │
├─────────────────────────────────────────────────────────────────┤
│ 值模型        ExactValue(Fraction) · PowerValue · NumericValue   │
│               BooleanValue（比较/逻辑结果，原样透传）             │
├─────────────────────────────────────────────────────────────────┤
│ 引擎层        Tokenizer → ExpressionParser → AST(CalcNode)       │
│ (vendor)      EvalContext · CalcFunction 注册表 · ParseException │
└─────────────────────────────────────────────────────────────────┘
```

### 1.2 包结构

| 包 | 职责 | 关键类 |
|---|---|---|
| `com.zincyanide.math` | API 与设置 | `Calculator`、`CompiledExpression`、`CalcSettings`、`CalcMode`、`CalcException` |
| `math.number` | 精确有理数 | `Fraction`（BigInteger num/den，每步 gcd 约分） |
| `math.value` | 三态值模型 | `CalcValue`、`ExactValue`、`PowerValue`、`NumericValue`、`BooleanValue` |
| `math.arithmetic` | 内核与编排 | `Arithmetic`、`PowerNormalizer`、`IrrationalEval`、`Evaluator` |
| `math.engine` | vendor 裁剪引擎 | `Tokenizer`、`ExpressionParser`、`EvalContext`、`CalcFunction`、`ParseException` |
| `math.engine.ast` | 自有 AST | `CalcNode` 接口 + 17 个节点（字面量/变量/函数/六运算符/一元/比较/逻辑/三元） |
| `math.function` | 内置函数 | `Functions`（#sqrt #abs #min #max #round #mod #pow） |
| `math.listener` | 过程记录 | `CalcListener`、`ProcessRecorder` |
| `math.op` | 兼容 facade | `Abacus`（纯数值四则/幂） |

### 1.3 数据流

```
表达式字符串
  → Tokenizer（词法，SpEL 数字边界处理原样保留）
  → ExpressionParser（递归下降，SpEL 优先级/结合性）
  → AST（不可变，不携带任何精度配置）          ← 解析一次
  → 每次求值：EvalContext{变量, 函数表, Arithmetic(工作MathContext)}
  → CalcValue（尽可能停留在符号通道）
  → Evaluator：Exact → 单次凑整（可证明正确）
              非Exact → Ziv 双精度比对，一致才输出
  → BigDecimal（出口 scale + rounding）        ← 凑整只发生这一次
```

### 1.4 核心设计决策

1. **解析与求值彻底分离**。旧引擎把 runningPrecision 在解析期烤进 `OpDivide` 构造参数，
   换精度必须重新解析、表达式无法缓存。新架构所有设置求值期经 `EvalContext` 注入，
   `CompiledExpression` 解析一次可换变量、换设置反复求值，且线程安全。
2. **零 Spring 运行时依赖**。引擎为 Spring 5.3.22 SpEL 源码的 vendor 裁剪（Apache 2.0，
   版权头 + 修改标注 + NOTICE），pom 仅剩 JUnit（test scope）。
3. **纯数值安全子集**。移除 T()/new/方法调用/@bean/字符串/集合/赋值/导航等全部非数值能力，
   消除 SpEL 注入（RCE）面；保留比较/三元/短路逻辑以支持条件公式。
4. **不可变 API**。`Calculator` builder 构建后不可变；AST 不可变；每次求值新建上下文。

---

## 2. 技术框架设计

### 2.1 为什么是 vendor 裁剪，而不是调用 SpEL 公共 API

SpEL 的公共扩展点无法拦截数字算术：`OpPlus`/`OpDivide` 等节点对 `Number` 操作数
直接做原生算术，`OperatorOverloader` 只在非 Number 场景被咨询；`TypeConverter`
只管结果转换，管不到中间过程。而内部解析器/Tokenizer 是包私有类，无法继承。
因此"借用 SpEL"只有两条路：继承公开 ast 类 + 拷贝内部类（旧混合模式，仍依赖 Spring
且被其内部实现锁死），或 vendor 源码裁剪（新架构）。选后者的理由：

- 数字文法稳定，不需要追上游修复；裁剪后词法 ~430 行、解析 ~330 行，完全自主；
- 词法分析中久经考验的数字边界处理（科学计数、L/F/D 后缀、十六进制、前导零）原样白拿；
- 优先级/结合性字面遵循 SpEL（`^` 与比较运算符不可链式，三元右结合），行为可预期；
- 合规：Apache 2.0 §4 —— 保留版权头、附 LICENSE 全文与 NOTICE 署名、修改文件显著标注。

### 2.2 三态值模型与降级规则

| 态 | 表示 | 误差 | 产生 |
|---|---|---|---|
| `ExactValue` | `Fraction`（num/den 既约） | 0 | 字面量（从 token 字符串直接解析，**绕开 double**）、变量、+ - * / % 整数幂 |
| `PowerValue` | coeff × ∏ base^exp | 0 | 分数幂、#sqrt；不变量：底数为 >1 的整数（素数或原子合数），指数非零且至少一个非整数，符号在系数 |
| `NumericValue` | 工作精度 BigDecimal | ~1 ulp | 异幂项相加、#round、分母安全阀、遗留模式 |
| `BooleanValue` | boolean | — | 比较/逻辑；出口原样透传（修复旧 TypeConverter 强转 CCE） |

降级是**单向且局部**的：符号通道能走多远走多远，只有加法不封闭等少数点落入数值通道，
落入后由 Ziv 校验兜底。Exact 与 Numeric 混合运算时 Exact 按工作精度转 decimal。

### 2.3 精度框架：过程与出口的概念分离

旧引擎用 scale（小数位）管中间除法，这是概念错误：**乘法放大绝对误差、不放大相对误差**，
所以过程必须按有效数字（相对精度）管理，出口才按小数位（绝对精度）管理。

- `CalcSettings`：`finalScale`（出口小数位，默认 2）、`rounding`（默认 HALF_UP，全链路生效）、
  `runningScale`（仅遗留模式）、`zivMaxAttempts`（默认 5）、`zivMaxDigits`（默认 200）。
- **EXACT 模式**（默认）：工作精度 D₁ = finalScale + 18 位有效数字起算；
  结果为 Exact → 单次 correctly-rounded 除法，可证明正确，无需校验；
  否则 Ziv：D₂ = D₁ + 16 再算一遍，两次出口凑整一致才输出，不一致继续升位；
  上限仍不收敛 → 抛 `CalcException("rounding undecidable...")`，**绝不沉默返回可能错的值**。
- **STEP_ROUNDING 模式**（遗留合规）：每步运算后按 runningScale + rounding 凑整，
  复现旧引擎行为（旧 precision 测试迁移至此模式），rounding 参数真正生效。
- 内部护栏：无理数求值工作精度 mc+6；比较 mc+16；遗留模式操作数转换 mc = runningScale+12。
- listener 事件按遍缓冲，只回放最终成功一遍，过程记录与返回精度一致。

### 2.4 API 与扩展

```java
Calculator calc = Calculator.builder()
        .scale(2).rounding(RoundingMode.HALF_UP)
        .mode(CalcMode.EXACT)
        .listener(recorder)
        .function("myFn", (args, ctx) -> ...)   // 自定义函数
        .build();
CompiledExpression e = calc.compile("#p + #p % #ir");  // 解析一次
e.eval(vars);                                           // 多次求值
e.eval(vars, otherSettings);                            // 换设置
```

`%` 保留百分比语义（a*b/100，精确实现）；真取模 `#mod(a,b)`（截断除法余数，符号随被除数）。
`Abacus` 保留为纯数值 facade：add/sub/mul 精确，divide 显式 (scale, rounding)。

---

## 3. 技术原理

### 3.1 精确分数算术 = 值层面的"方程式简化"

有理数域对 + - * / 整数幂封闭。十进制字面量本身是有理数（0.1 = 1/10），
从字符串直接构造分数后，整棵有理数表达式树零误差；每步 gcd 约分就是自动化简：

```
1/200 * 100  =  (1×100)/(200×1)  =  100/200  →约分→  1/2      （精确）
(1/3) * 3    =  3/3  →约分→  1                                  （精确）
```

不需要符号重写引擎，化简是算术的副产品，且**可证明完备**。出口只做一次
correctly-rounded 除法（`BigInteger.divide` 指定 scale + RoundingMode），
最终结果是真实数学值的正确凑整——这是旧引擎任何精度设置都做不到的。

### 3.2 幂次规范化：算术基本定理驱动的符号抵消

分数幂产生无理数，分数表示无能为力。引入规范形 **有理系数 × ∏ 底数^有理指数**：

- 底数经试除分解为素数幂（算术基本定理保证规范形唯一），指数为分数；
- 乘除合并同底指数（分数加减），乘方指数相乘；
- **坍缩规则**：所有指数变为整数 → 整数幂乘积退回 ExactValue。

```
2^(1/2) × 2^(1/2) = 2^1 = 2          （精确，无需任何数值精度策略）
2^(1/2) × 8^(1/2) = 2^(1/2) × 2^(3/2) = 2^2 = 4
169^(1/2) = (13²)^(1/2) = 13         （完全幂检测由因数分解免费获得）
(-8)^(1/3)：q=3 奇 → 符号 (-1)^1 提入系数，8=2³ → 2^1 → 精确 -2
```

工程边界：试除上限 100,000，分解不动的合数余部作为**原子底数**保留——
只损失抵消机会，不损失正确性；因数缓存上限 4096 条防内存增长。
**加法不封闭**是诚实边界：异幂项相加降级数值通道（见特例 5）。

### 3.3 Ziv 双次求值校验

原理（Ziv 1991，MPFR 等库的标准手段）：p 位有效数字求值的相对误差 ~10^(1-p) 量级。
两个不同精度 p、p+Δ 的出口凑整要不同，真值必须落在凑整边界附近宽度 ~10^(1-p) 的窄带内，
对一般输入概率随 Δ 指数下降。**不一致本身就是升位信号**——无需静态量级分析，
灾难性抵消自动触发修正（见特例 4）。

理论边界是**制表者困境（TMD）**：真值精确压在凑整边界上时，任何有限精度近似的误差
符号不定，升位永不保证一致。对策分两层：幂次规范化消灭"经由无理数路径计算的精确 tie"
这一整类（特例 2）；残余的加法型 tie 由上限 + 显式异常兜底（特例 5），诚实失败优于沉默错值。

### 3.4 牛顿迭代与量级归一化

无理数数值求值（`IrrationalEval`）：

- **种子**：double 的 `Math.sqrt`/`Math.pow` 只提供 ~16 位正确数字——用作种子足够，
  绝不作为答案（杜绝旧引擎 `Math.pow` 的 double 污染）。
- **量级归一化**：sqrt 前把参数化为 a = m×10^(2k)，m∈[1,100)；q 次根化为 a = m×10^(qk)，
  m∈[1,10^q)。种子永不溢出/下溢，结果乘回 10^k。
- **二次收敛**：每步正确数字翻倍，迭代次数 = ⌈log₂(p/16)⌉ + 2；工作精度 mc+6 护栏，
  最终 round(mc)，误差 ≤ ~1 ulp，由 Ziv 覆盖正确性。
- **整数 isqrt**：BigInteger 牛顿迭代，纯整数运算，精确 floor(√n)。
- **先根后幂**：a^(p/q) 先开 q 次根再 |p| 次幂，控制中间量级。

### 3.5 误差传播规律（设计依据）

| 运算 | 绝对误差 | 相对误差 | 设计含义 |
|---|---|---|---|
| 加/减 | 传播相加 | 抵消时爆炸 | 过程精度不能按结果量级估 |
| 乘/除 | 被乘子放大/缩小 | 基本不变 | 过程按有效数字管理 |
| 乘大倍数 M | ×M | 不变 | 工作位数 ≥ 出口位数 + log₁₀M + 护栏 |

---

## 4. 特例分析

以下特例均有对应测试（`CalculatorTest` / `KernelTest` / `EngineTest`）。

### 特例 1：中途截取的误差放大（旧引擎病理）

`1/200*100`，真值 0.5：

| 策略 | 过程 | 结果 | 误差 |
|---|---|---|---|
| 旧 running=2 | 0.005→0.01→×100 | 1.0 | **100%** |
| 旧 running=3 | 0.005→×100 | 0.5 | 0（侥幸） |
| 新 EXACT | 1/200×100 = 1/2（精确） | 0.5000 | 0（保证） |

除法截取丢掉的位被后续乘法放大回整数位；且 `a/b*c` 与 `a*c/b` 旧引擎结果不同。
新内核分数通道与运算顺序无关（`rationalFragmentIsExact` 断言两种顺序相等）。

### 特例 2：TMD 精确 tie —— 符号化简消灭一整类失效

`2^0.5 * 2^0.5 / 400`，数学真值 = 2/400 = **0.005，恰为 2 位小数 HALF_UP 边界**。

- 无符号化简：任何有限精度下 sqrt(2)² 带符号不定的微误差，结果在 0.005 两侧摆动，
  不同精度凑整出 0.01 / 0.00，Ziv 升位永不一致 → 只能上限异常。
- 有幂次规范化：2^(1/2)×2^(1/2) 坍缩为精确 2 → 2/400 = 1/200 精确分数 →
  出口 HALF_UP 确定性给 **0.01**（HALF_DOWN 给 0.00），单次求值，无需 Ziv。

测试：`exactTieThroughIrrationalCancellation`、`roundingModes`。

### 特例 3：无理数被大倍数放大

`2^0.5 * 10^10`，真值 ≈ 14142135623.7309504880…，出口 2 位：

| 中间精度 | sqrt(2) 中间值 | ×10^10 后误差 |
|---|---|---|
| 6 位小数（旧思路） | 1.414214 | ≈ 4376，全错 |
| 6 位有效数字 | 1.41421 | ≈ 35623，全错 |
| 需求反推 2+10+护栏 ≈ 20 位 | 1.4142135623730950488 | ~1e-16，正确 |

新引擎 D₁ = 2+18 = 20 位直接覆盖；D₂ = 36 位复核一致 → **14142135623.73**。
测试：`irrationalAmplification`。

### 特例 4：灾难性抵消 —— 静态量级估计的陷阱与 Ziv 的自我修正

`(2^0.5 - 1.41421356237) * 10^13`，真值 ≈ 30.95048801688724…

- **陷阱**：若按*结果*量级（~31）定工作精度 ≈ 10 位有效数字，sqrt(2)→1.414213562，
  差值 −3.7e-10，×10^13 → **−3700.00**，符号都错。正确需求由*最大中间项*（乘子 10^13）决定。
- **新引擎**：D₁=20 位 → 30.950488 → 30.95；D₂=36 位 → 30.95，一致输出。
- **升位真实触发的变体**：乘子换成 10^30 时 D₁=20 不够（误差 ~1e10），
  r₁ 与 r₂（36 位，误差 ~1e-6）不一致 → 自动升位 D₃=52 → r₃=r₂ → 输出正确值。
  Ziv 不需要知道"为什么错"，不一致本身就是修正信号。

测试：`catastrophicCancellationEscalates`。

### 特例 5：加法不封闭 —— 符号层的诚实边界

`(2^0.5 + 1) - 2^0.5`：真值 1。符号形对加法不封闭（2^0.5 与 1 幂项不同），
第一步即降级数值通道；但 20 位工作精度下结果 1.0000000000000000000，
Ziv 复核一致 → **1.00**，数值通道 + 校验仍然正确。

极端变体：`(2^0.5 + 1) - 2^0.5 - 0.995`，真值恰为 0.005（加法型精确 tie，
乘法规范化无法抵消）→ 近似值跨边界振荡 → 升位至上限 → **显式抛异常**。
这是设计内的诚实失败：宁可报告"无法判定"，不返回可能错的值。
（完全覆盖此类需要分配律展开/代数数域扩张，属小型 CAS，本期明确不做。）

测试：`zivCapThrowsInsteadOfSilentWrongValue`（以 zivMaxAttempts=1 确定性触发上限路径）。

### 特例 6：负底数分数幂 —— 实数域判定

- `(-8)^(1/3)`：q=3 奇，符号 (−1)^p 提入系数，|−8|=2³ → 2^1 → 精确 **−2.00**。
- `(-2)^0.5`：q=2 偶，实数域无解 → `CalcException("even root of a negative number is not real")`。
- `0^(-1)`、`1/0`、`#mod(x,0)`：显式除零/负幂异常；`0^0 = 1` 沿用约定。

测试：`powerNormalization`、`errorCases`。

### 特例 7：分母爆炸安全阀

长链除法使既约分母比特数增长。`Arithmetic.exact()` 设 4096 bit 上限
（分子分母同查），超限降级 `NumericValue` + Ziv——正确性由校验兜底，
防止 BigInteger 运算时间与内存失控。

### 特例 8：大底数分解失败 —— 只丢抵消，不丢正确

底数含 >100,000 试除上限的合数因子时，余部作为原子底数保留。
不同原子底数间可能共享因子而无法抵消（如两个大合数底数），
但规范形运算仍然数学正确，只是该表达式走数值通道 + Ziv。

### 特例 9：遗留模式的合规语义

`STEP_ROUNDING, runningScale=2, scale=4`：`1/200*100` → 0.005→0.01→1.00 → **1.0000**
（旧引擎行为，作为显式模式保留）；同式 HALF_DOWN → 0.00→0.00 → **0.0000**
（旧引擎 rounding 参数被静默丢弃的 bug 已修复，凑整规则逐步生效）。
测试：`stepRoundingLegacyBehavior`。

### 特例 10：安全面与 double 污染边界

- `T(java.lang.Runtime).getRuntime().exec(...)`、`new java.io.File(...)`、字符串、
  赋值、`@bean` 等全部**解析期拒绝**（ParseException），注入面清零。
  测试：`removedFeaturesAreParseErrors`、`errorCases`。
- 变量以 double 传入（如 `0.1+0.2` 上游已算成 double）：`toString()` 最短表示
  不放大误差，但**无法撤销**调用方已有的二进制误差——需要完全精确时传
  `BigDecimal` 或字符串字面量（表达式内字面量永远从 token 字符串精确解析）。
- 无理指数（`2^#sqrt(2)`）：v1 显式抛异常，不做 `Math.pow` double 兜底。

### 特例 11：词法/文法边界（vendor 保留 SpEL 行为）

`0x1F+1`=32、`0xFFL`=255、`2.5F+0.5`=3、`1e3`=1000、`1.5E-2`=0.015→0.02、
`007`=7、`--3`=3；`2^3^2` 与 `1<2<3` 解析错误（SpEL 非链式）；
文本运算符 `7 div 2`=3.5、`10 mod 3`=0.30（文本 mod 即百分比运算符），
而 `#mod(10,3)`=1.00（函数名允许与文本运算符同名，经 IDENTIFIER 回退识别）。
测试：`EngineTest` 全部。

---

## 5. 已知边界与演进方向

| 边界 | 现状 | 可能演进 |
|---|---|---|
| 加法型符号抵消 | 降级数值 + Ziv | 分配律展开 / 代数数域扩张（小型 CAS，成本高） |
| 无理指数、超越函数 | 显式异常 | 高精度 exp/ln（泰勒 + 参数归约） |
| 加法型精确 tie | 上限显式异常 | 区间算术可"认证不可判定"，本期明确不引入（复杂度收益比低） |
| 原子底数共享因子 | 不抵消 | 更强因数分解（Pollard rho），收益有限 |

## 6. 参考

- Apache License 2.0（vendor 合规）；Spring Framework 5.3.22 spring-expression（引擎来源）
- A. Ziv, *Fast Evaluation of Elementary Mathematical Functions with Correctly
  Rounded Last Bit*, 1991（双次求值校验）
- 制表者困境（Table Maker's Dilemma）：正确舍入超越函数求值的固有困难
- 算术基本定理（幂次规范形唯一性）；牛顿法二次收敛（无理数求值）
