# abacus

基于**精确分数内核**的数字计算工具：表达式引擎由 Spring SpEL 源码裁剪而来（纯数值安全子集，
零 Spring 运行时依赖），有理数计算全程精确，无理数计算经符号规范化 + 双次求值校验（Ziv 策略），
**凑整只在出口发生一次**。Java 8+。

## 快速开始

### 1. 数值计算
基础工具类 `Abacus`，入参支持任意 `Number`：
```java
Number b = (byte) 1;
Number d = 8.08D;
Abacus.add(b, d);                          // 9.08
Abacus.subtract(b, d);                     // -7.08
Abacus.multiply(b, d);                     // 8.08
Abacus.divide(b, d);                       // 0.12（默认2位 HALF_UP）
Abacus.divide(1, 8, 2, RoundingMode.HALF_DOWN); // 0.12（凑整规则真正生效）
```

### 2. 表达式计算
```java
Calculator.calc("4 % 1", null);            // 0.04
Calculator.calc("0 / 1", null);            // 0.00
Calculator.calc("1 / 200 * 100", null);    // 0.50 —— 任何精度设置下都精确
```
`%` 为**百分比**语义：`a % b = a * b / 100`；真取模用 `#mod(a, b)`。

### 3. 变量
变量名前加 `#`，以 `Map<String, Number>` 传入：
```java
Map<String, Number> vars = new HashMap<>();
vars.put("a", 5);
vars.put("b", 12);
vars.put("p", 1_0000);
vars.put("ir", 0.7);

Calculator.calc("(#a^2 + #b^2)^0.5", vars); // 13.00（169=13²，符号坍缩为精确值）
Calculator.calc("#p + #p % #ir", vars);     // 10070.00
```

### 4. Builder 与精度
```java
Calculator calc = Calculator.builder()
        .scale(4)                          // 出口小数位，默认2
        .rounding(RoundingMode.HALF_UP)    // 出口凑整规则，默认 HALF_UP
        .build();                          // 不可变、线程安全
calc.eval("1 / 200 * 100");                // 0.5000
```

**精度模型**：过程按*有效数字*（相对精度）管理，出口按*小数位*（绝对精度）管理。
+ 有理数片段（+ - * / % 整数幂）用 BigInteger 分数精确计算，每步约分——
  `(1/3)*3 = 1`、`0.1+0.2 = 0.3`，结果与运算顺序无关，可证明正确
+ 分数幂进入符号幂次规范形（有理系数 × ∏底数^有理指数，底数因数分解）：
  `2^0.5 * 2^0.5 = 2`、`2^0.5 * 8^0.5 = 4`、`169^0.5 = 13` 全部精确抵消
+ 不可约无理数用 Ziv 双次校验：两个工作精度各算一遍，出口凑整一致才输出，
  不一致自动升位；放大与抵消场景均能正确收敛：
```java
Calculator.calc("2^0.5 * 10^10", null);                  // 14142135623.73
Calculator.calc("(2^0.5 - 1.41421356237) * 10^13", null); // 30.95
```
+ 升位到上限仍不收敛（真值精确压在凑整边界的极端情形）→ 抛 `CalcException`，
  **绝不沉默返回可能错的值**

### 5. 逐步凑整（遗留模式）
某些财务规则要求每步凑整。显式开启 `STEP_ROUNDING`，每步按 `runningScale` 凑整：
```java
Calculator legacy = Calculator.builder()
        .mode(CalcMode.STEP_ROUNDING)
        .runningScale(2)
        .scale(4)
        .build();
legacy.eval("1 / 200 * 100");   // 1.0000（0.005→0.01→×100，旧引擎行为）
```
注意该模式会放大中间舍入误差，仅为合规场景保留；默认 `EXACT` 模式无此问题。

### 6. 表达式缓存
解析一次，多次求值（AST 不携带精度配置，设置求值期注入）：
```java
CompiledExpression e = calc.compile("#p + #p % #ir");
e.eval(vars);                          // 10070.00
e.eval(otherVars);                     // 换变量
e.eval(vars, otherCalculator.getSettings()); // 换设置
```

### 7. 函数与条件表达式
内置函数：`#sqrt #abs #min #max #round(x, scale) #mod(a, b) #pow(a, b)`，
可通过 `builder().function(name, fn)` 注册自定义函数。
保留比较（`< <= > >= == !=`）、三元（`?:`）、逻辑（`and/or/not`、`&&/||/!`，短路）：
```java
calc.eval("#amount > 1000 ? #amount * 0.9 : #amount", vars); // 阶梯计价
calc.evalValue("1 < 2 and 2 < 3");                           // Boolean.TRUE（非数值结果原样返回）
```

### 8. 过程记录
```java
ProcessRecorder recorder = new ProcessRecorder();
Calculator calc = Calculator.builder().listener(recorder).build();
BigDecimal res = calc.eval("(1 + 2) * 3");
System.out.println(recorder.generateProcessReport("(1 + 2) * 3", res));
// CalcProcess: (1 + 2) * 3
// - 1 + 2 = 3
// - 3 * 3 = 9
//
// 9.00
```
Ziv 多遍求值时只回放最终成功一遍的步骤。

## 表达式语法
数字字面量（十进制、科学计数 `1.5E-2`、十六进制 `0xFF`、后缀 `5L/2.5F/3D`）、
`#变量`、`#函数(...)`、`+ - * / % ^`、括号、比较/三元/逻辑、文本运算符（`div mod eq ne lt le gt ge not`）。
优先级与结合性遵循 SpEL（`^` 与比较运算符不可链式）。
已移除全部非数值能力（`T()`/`new`/方法调用/`@bean`/字符串/集合/赋值等），无 SpEL 注入面。

## 构建与测试
```bash
mvn test
```

## 许可证
本项目包含来自 Spring Framework 5.3.22（spring-expression，Apache License 2.0）的裁剪修改源码，
版权头与修改标注见 `com.zincyanide.math.engine` 各文件，署名见 [NOTICE](NOTICE)，
许可证全文见 [LICENSE](LICENSE)。
