# Unearthing Spring Semantics and Conventions: An Educational Journey Through Spring Boot Game Development

## Table of Contents

1.  Prelude: Why Games, Why Spring?
2.  The Lay of the Land: Multi-Module Gradle Projects
3.  Spring Boot Auto-Configuration: The Engine That Boots Itself
4.  Custom Annotations: Extending the Framework's Vocabulary
5.  Bean Post-Processing: Intercepting the Spring Lifecycle
6.  The `@Scheduled` Annotation: Spring's Answer to the Game Loop
7.  From Cron to MillisCron: Extending Spring Scheduling
8.  Dependency Injection: The Backbone of Enterprise Gameplay
9.  Spring Data KeyValue: In-Memory Repositories for Game State
10. BeanDefinitionRegistryPostProcessor: Programming the Context Before It Exists
11. BeanRegistrarDsl: A Modern Kotlin DSL for Dynamic Registration
12. Dynamic Bean Destruction: Removing Beans at Runtime
13. Spring Security: Method-Level Authorization as a Gate Mechanic
14. Custom Authentication Tokens: The Player as a Security Principal
15. Transaction Management: ACID Guarantees for Game State
16. Custom Transaction Managers: Rolling Back Player Position
17. Spring Actuator: Health Indicators as a HUD Backend
18. Health Polling: Turning /actuator/health Into a Real-Time Data Feed
19. Micrometer Metrics: Instrumenting Every Slash and Spell
20. Application Events: Loose Coupling Through the Event Bus
21. AOP and Proxying: Sound Effects as Method Interceptors
22. Profiles and Externalized Configuration: YAML as a Level Editor
23. Kotlin-Specific Conventions: Extension Functions, Data Classes, DSLs
24. Testing Spring Games: CommandLineRunner as Integration Test
25. The Dependency Graph as a Game World
26. Conclusion: What We Discovered

---

## 1. Prelude: Why Games, Why Spring?

Before we unearth the semantics, we must ask a foundational question: why would anyone use Spring Boot — a framework designed for enterprise microservices, REST APIs, and database-backed web applications — to build video games? The answer, as this workspace demonstrates, is that Spring's core competencies map surprisingly well onto game architecture when viewed through the right lens.

At its heart, a game loop is a scheduled task: every N milliseconds, update the world state, process input, render the frame. Spring's `@Scheduled` annotation provides this out of the box. The game's entities — players, enemies, items, bullets — are objects with state that need to be wired together. Spring's dependency injection container handles this wiring automatically. Game state needs to be persisted. Spring Data provides repository abstractions. Multiplayer games need authorization. Spring Security provides a comprehensive, annotation-driven security model. Games need monitoring and metrics. Micrometer and Actuator deliver that.

The workspace we are examining is not just a toy. It is a serious pedagogical artifact that demonstrates how deep the Spring Framework's conventions run. By mapping game concepts onto enterprise abstractions, the codebase reveals the underlying semantics of Spring in a way that traditional web applications cannot. When a Boss's hit points are exposed through a Spring Boot Actuator HealthIndicator and polled at 10Hz to drive a HUD bar, we see the Actuator API in a new light. When a player's position is rolled back by a custom `AbstractPlatformTransactionManager` because they missed a rhythm beat, we understand transaction semantics at a visceral level.

This document is an excavation of those semantics. Each section digs into a specific Spring convention as manifested in the game code, explains how it works under the hood, and shows the pattern in practice. By the end, you will have unearthed a deeper understanding of Spring Boot, its conventions, and its extensibility.

---

## 2. The Lay of the Land: Multi-Module Gradle Projects

The workspace is structured as two distinct but related Gradle multi-module projects. Understanding this structure is the first step in understanding Spring conventions, because build configuration _is_ framework configuration in the Spring ecosystem.

### 2.1 The Hello Modules: A Gradle Multi-Project

The root project at `/Users/paulbegley/Documents/learning-spring-boot-games` is a Gradle multi-project defined in `settings.gradle.kts`:

```kotlin
rootProject.name = "learning-spring-boot-games"

include("spring-pong-hello")
include("spring-snake-hello")
include("spring-shooter-hello")
include("spring-aria-hello")
include("spring-souls-hello")
include("spring-survivors-hello")
```

Each included submodule has its own `build.gradle.kts`, but the root `build.gradle.kts` centralizes common configuration through Gradle's `subprojects {}` block:

```kotlin
subprojects {
    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "org.jetbrains.kotlin.plugin.spring")
    apply(plugin = "org.springframework.boot")
    apply(plugin = "io.spring.dependency-management")
    // ...
    dependencies {
        add("implementation", "org.jetbrains.kotlin:kotlin-reflect")
        add("implementation", "org.jetbrains.kotlin:kotlin-stdlib")
        add("implementation", "org.springframework.boot:spring-boot-starter")
    }
}
```

**Convention discovered:** The root project pins the Kotlin version to `2.0.21` and Spring Boot version to `3.4.3` using `apply false` in the `plugins {}` block. This means the plugin JARs are declared at the root but only applied in subprojects that opt in. This is the standard Spring Boot Gradle convention for multi-module projects: centralize version management at the root, keep subproject build files minimal.

Each hello module then adds only the specific dependencies it needs on top of the common base. For example, `spring-souls-hello` adds:

```kotlin
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-security")
}
```

While `spring-survivors-hello` adds:

```kotlin
dependencies {
    implementation("org.springframework:spring-tx")
}
```

**Pattern:** Minimal per-module build files that add only the framework modules relevant to the specific concept being demonstrated. This is IDD — Incremental Dependency Declaration — and it makes each submodule a self-contained lesson.

### 2.2 The Reference Repo: Composite Builds

The `reference-repo/` directory contains a fully independent project called `spring-game`. Its `settings.gradle.kts` uses Gradle's **composite build** mechanism:

```kotlin
rootProject.name = "spring-game"

includeBuild("shared")
includeBuild("spring-pong")
includeBuild("spring-snake")
includeBuild("spring-shooter")
includeBuild("spring-aria")
includeBuild("spring-souls")
includeBuild("spring-survivors")
```

**Convention discovered:** `includeBuild()` is distinct from `include()`. An included build is an independent Gradle project with its own build lifecycle, configuration cache, and dependency resolution. This is the convention for sharing libraries across independently-developed projects without publishing to a repository. The `shared` module is a library used by all six games, but each game module can be developed, tested, and run completely independently.

The README confirms this:

> Modules share this git repo but are **not** a Gradle composite build: every module has its own `build.gradle.kts` and `gradlew`.

This is a crucial semantic distinction. Each game module is self-contained. The `shared` module is consumed as if it were a published library, but Gradle resolves it from the local filesystem through composite build magic.

### 2.3 The Makefile Convention

Both projects include a `Makefile` that serves as a developer-friendly facade over Gradle commands. For the root hello project:

```makefile
run-pong:
    ./gradlew :spring-pong-hello:bootRun

run-survivors:
    ./gradlew :spring-survivors-hello:bootRun
```

**Convention discovered:** Gradle's `bootRun` task (provided by the Spring Boot Gradle plugin) launches the application. This convention eliminates the need to know the exact class name or main method. The plugin automatically finds the class annotated with `@SpringBootApplication` and runs it. This is convention over configuration in action: you don't configure _what_ to run, you annotate your main class and the plugin discovers it.

---

## 3. Spring Boot Auto-Configuration: The Engine That Boots Itself

The central convention of Spring Boot is **auto-configuration**: the framework's ability to automatically configure beans based on the dependencies on the classpath, the properties in the environment, and the annotations present on user code.

### 3.1 The AutoConfiguration.imports Contract

In the `shared` module of the reference-repo, we find the file:

```
META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

Containing a single line:

```
com.glycin.annotations.GameAnnotationsAutoConfiguration
```

**Convention discovered:** This file is the modern (Spring Boot 3.x+) replacement for the older `spring.factories` mechanism. Any JAR on the classpath that contains this file in `META-INF/spring/` will have its listed auto-configuration classes evaluated by Spring Boot's auto-configuration engine.

The `GameAnnotationsAutoConfiguration` class is annotated with `@AutoConfiguration`:

```kotlin
@AutoConfiguration
class GameAnnotationsAutoConfiguration {

    companion object {
        @JvmStatic
        @Bean
        fun soundBeanPostProcessor() = SoundBeanPostProcessor()

        @JvmStatic
        @Bean
        fun gameManagerRegistrar() = GameManagerRegistrar()

        @JvmStatic
        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        fun updateMethodRegistry() = UpdateMethodRegistry()

        @JvmStatic
        @Bean
        fun updateBeanPostProcessor(registry: UpdateMethodRegistry) = UpdateBeanPostProcessor(registry)

        @JvmStatic
        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        fun rendererMethodRegistry() = RendererMethodRegistry()

        @JvmStatic
        @Bean
        fun rendererBeanPostProcessor(registry: RendererMethodRegistry) = RendererBeanPostProcessor(registry)
    }
}
```

### 3.2 What Makes AutoConfiguration Special

`@AutoConfiguration` is a specialization of `@Configuration` with additional semantics:

1. **Conditional evaluation:** Auto-configuration classes typically use `@ConditionalOnClass`, `@ConditionalOnMissingBean`, `@ConditionalOnProperty`, etc., to activate only when certain conditions are met.
2. **Ordering:** Auto-configurations are ordered. You can use `@AutoConfigureBefore`, `@AutoConfigureAfter`, and `@AutoConfigureOrder` to control the ordering relative to other auto-configurations.
3. **Phase:** Auto-configurations run after user-defined `@Configuration` classes, but before the application context finishes refreshing.

In this case, the auto-configuration unconditionally registers six beans. The `@Role(BeanDefinition.ROLE_INFRASTRUCTURE)` annotation on `updateMethodRegistry()` and `rendererMethodRegistry()` marks them as infrastructure beans — they are not considered for repository scanning or other bean post-processing, and they are not exported by default.

### 3.3 The @EnableAutoConfiguration Convention

When you annotate a class with `@SpringBootApplication`, you are implicitly applying `@EnableAutoConfiguration`. This triggers Spring Boot to scan all `AutoConfiguration.imports` files on the classpath and evaluate each listed class. This is the mechanism by which adding `spring-boot-starter-web` to your build automatically configures a `DispatcherServlet`, a `Tomcat` embedded container, Jackson serialization, and so on — all without writing a single line of configuration.

The game modules extend this mechanism to auto-configure game-specific infrastructure: post-processors for `@Update` and `@Renderer` annotations, a registrar for `@GameManager` beans, and a sound effect interceptor factory.

---

## 4. Custom Annotations: Extending the Framework's Vocabulary

The most visible convention in this codebase is the creation of custom annotations that mimic Spring's own meta-annotation patterns. This is one of the most powerful extensibility mechanisms in Spring: the ability to define your own annotations and process them through the same infrastructure that Spring uses for `@Transactional`, `@Cacheable`, `@Async`, and others.

### 4.1 The @Update Annotation

```kotlin
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Update(val order: Int = 0)
```

This annotation is modeled directly on Spring's `@Scheduled` annotation pattern. It targets functions (methods) and is retained at runtime so that Spring's bean post-processor can reflectively discover it. The `order` parameter allows methods to be sorted into a sequence, analogous to Spring's `@Order` annotation.

The `@Update` annotation is processed by `UpdateBeanPostProcessor`, which scans every bean that passes through the `postProcessAfterInitialization` lifecycle hook and registers any method annotated with `@Update` into the `UpdateMethodRegistry`.

**Convention discovered:** Custom annotations follow the same `@Target`/`@Retention` pattern as Spring's own annotations. Runtime retention is required because Spring processes annotations reflectively at runtime, not at compile time.

### 4.2 The @Renderer Annotation

```kotlin
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Renderer
```

Identical in pattern to `@Update` but simpler — no ordering parameter. This annotation marks methods that should be called during the rendering phase of the game loop. It is processed by `RendererBeanPostProcessor` and collected into `RendererMethodRegistry`.

**Convention discovered:** The separation of `@Update` and `@Renderer` into distinct annotations mirrors the separation of concerns in game architecture (the update-render loop) and parallels Spring's separation of `@RequestMapping` into different HTTP method annotations (`@GetMapping`, `@PostMapping`, etc.).

### 4.3 The @GameManager Annotation

```kotlin
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class GameManager
```

Unlike the previous two, `@GameManager` targets CLASSES, not functions. It is processed by `GameManagerRegistrar`, a `BeanDefinitionRegistryPostProcessor` that uses a classpath scanner to find classes annotated with `@GameManager` and register them as Spring beans.

**Convention discovered:** Custom annotations can target either methods (to mark individual behaviors) or classes (to mark entire components). `@GameManager` is the custom equivalent of `@Component` — it designates a class for automatic bean registration but restricts the scope to classes that serve as game managers, providing semantic clarity.

### 4.4 The @WithSound and @WithLoopingSound Annotations

```kotlin
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class WithSound(val value: String)

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class WithLoopingSound(
    val value: String,
    val stopCondition: String = "",
    val volume: Float = 1.0f
)
```

These annotations are the game equivalent of `@Transactional` or `@Cacheable`. They mark methods that should have side effects — in this case, playing sound effects. The `value` parameter is the path to the audio file (which can contain property placeholders resolved by the `Environment`). `@WithLoopingSound` adds parameters for volume control and a `stopCondition` — the name of a method that returns a boolean indicating whether the looping sound should stop.

**Convention discovered:** Side-effect annotations follow the same declarative model as `@Transactional`. You don't write `try { player.playSound(); doAction(); } finally { player.stopSound(); }`. You annotate `doAction()` with `@WithLoopingSound` and let the framework handle the lifecycle. This is AOP — aspect-oriented programming — elevated to a game pattern.

### 4.5 The Annotation Processing Convention

All four custom annotations are processed through the same lifecycle:

1. **Definition:** A Kotlin annotation class with `@Target` and `@Retention(RUNTIME)`.
2. **Registry:** A Spring `@Component` (or `@Bean`) that acts as a collector, storing discovered methods/classes.
3. **Post-processor:** A `BeanPostProcessor` or `BeanDefinitionRegistryPostProcessor` that scans beans during Spring's initialization lifecycle.
4. **Execution:** At runtime, the game loop iterates over the collected entries and invokes them through reflection.

This is precisely the same pattern that Spring uses internally for `@EventListener` (collected by `EventListenerMethodProcessor`), `@Scheduled` (collected by `ScheduledAnnotationBeanPostProcessor`), and `@Transactional` (processed by `BeanFactoryTransactionAttributeSourceAdvisor`).

---

## 5. Bean Post-Processing: Intercepting the Spring Lifecycle

`BeanPostProcessor` is one of the most important extension points in Spring. It allows you to intercept every bean that Spring creates, inspect or modify it before or after initialization, and even replace it with a proxy. The game codebase uses `BeanPostProcessor` in three distinct ways.

### 5.1 The @Update and @Renderer BeanPostProcessors

The `UpdateBeanPostProcessor` is the cleanest example:

```kotlin
class UpdateBeanPostProcessor(
    private val registry: UpdateMethodRegistry,
) : BeanPostProcessor, Ordered {

    override fun getOrder(): Int = Ordered.LOWEST_PRECEDENCE

    override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
        val targetClass = AopUtils.getTargetClass(bean)
        if (!AnnotationUtils.isCandidateClass(targetClass, Update::class.java)) return bean

        for (method in targetClass.methods) {
            val annotation = AnnotationUtils.findAnnotation(method, Update::class.java) ?: continue
            method.isAccessible = true
            registry.register(beanName, bean, method, annotation.order)
        }
        return bean
    }
}
```

Key conventions demonstrated:

1. **`Ordered` interface:** The post-processor implements `Ordered` with `LOWEST_PRECEDENCE` to ensure it runs after other post-processors. This is Spring's convention for controlling processor ordering.
2. **`AopUtils.getTargetClass()`:** This unwraps AOP proxies to get the actual target class. Without this, methods on proxy subclasses would not have the annotation visible. This is a critical convention when your beans might be proxied.
3. **`AnnotationUtils.isCandidateClass()`:** A fast-path check that avoids scanning classes that definitely don't have the annotation. Spring's own internal annotations use the same optimization.
4. **`AnnotationUtils.findAnnotation()`:** This is the correct way to find annotations in Spring, as it handles bridged methods, synthesized annotations, and `@AliasFor` semantics. Never use `method.getAnnotation()` directly in Spring code.

The `RendererBeanPostProcessor` follows the same pattern, demonstrating that once you have established the convention, you can replicate it for multiple annotation types with minimal code.

### 5.2 The SoundBeanPostProcessor: AOP Proxy Creation

The `SoundBeanPostProcessor` is more sophisticated. It doesn't just collect annotations — it creates AOP proxies around beans that have `@WithSound` or `@WithLoopingSound` annotations:

```kotlin
class SoundBeanPostProcessor : BeanPostProcessor, EnvironmentAware {

    override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
        val targetClass = AopUtils.getTargetClass(bean)
        val hasSoundAnnotation = targetClass.methods.any {
            AnnotationUtils.findAnnotation(it, WithSound::class.java) != null ||
                AnnotationUtils.findAnnotation(it, WithLoopingSound::class.java) != null
        }
        if (!hasSoundAnnotation) return bean

        return ProxyFactory(bean).apply {
            isProxyTargetClass = true
            addAdvice(MethodInterceptor { invocation ->
                val withSound = invocation.method.getAnnotation(WithSound::class.java)
                if (withSound != null) {
                    val resolvedPath = resolvePath(withSound.value)
                    soundPlayers.computeIfAbsent(resolvedPath) {
                        SoundPlayer(SoundClip(it))
                    }.play()
                }

                val withLoopingSound = invocation.method.getAnnotation(WithLoopingSound::class.java)
                if (withLoopingSound != null) {
                    val resolvedPath = resolvePath(withLoopingSound.value)
                    val player = soundPlayers.computeIfAbsent(resolvedPath) {
                        SoundPlayer(SoundClip(it))
                    }
                    val shouldStop = withLoopingSound.stopCondition.takeIf { it.isNotEmpty() }?.let { condition ->
                        val method = stopConditionMethods.computeIfAbsent(condition) {
                            AopUtils.getTargetClass(invocation.`this`!!).getMethod(it)
                        }
                        method.invoke(invocation.`this`) as Boolean
                    } ?: false

                    if (shouldStop) {
                        player.stop()
                    } else if (!player.isPlaying()) {
                        player.setVolume(withLoopingSound.volume)
                        player.loop()
                    }
                }

                invocation.proceed()
            })
        }.proxy
    }
}
```

This is a significant demonstration of Spring AOP conventions:

1. **`ProxyFactory`:** Spring's programmatic proxy factory. It creates a JDK dynamic proxy or CGLIB proxy around the target bean.
2. **`isProxyTargetClass = true`:** Forces CGLIB proxying, which is required when the target class does not implement an interface.
3. **`MethodInterceptor`:** The AOP Alliance interceptor interface. The `invocation.proceed()` call delegates to the original method.
4. **`EnvironmentAware`:** The post-processor implements `EnvironmentAware` to receive the Spring `Environment`, which it uses to resolve property placeholders in the sound file paths. This means `@WithSound("\${game.sounds.hit}")` works as expected.
5. **`stopCondition` method reflection:** The `stopCondition` parameter of `@WithLoopingSound` is the name of a method on the same bean that returns a boolean. The post-processor uses `AopUtils.getTargetClass(invocation.this)` to find the target class (not the proxy) and reflectively invokes the stop condition method. This is a creative use of Spring's reflective capabilities.

**Convention discovered:** `BeanPostProcessor` can replace beans with AOP proxies to add cross-cutting behavior transparently. This is how Spring implements `@Transactional`, `@Async`, and `@Cacheable`. The game codebase replicates this pattern for sound effects, proving that the convention is not limited to enterprise concerns.

---

## 6. The @Scheduled Annotation: Spring's Answer to the Game Loop

Every game needs a loop. In traditional game development, you write a `while(running)` loop with a delta-time calculation. In the Spring game codebase, you annotate a method with `@Scheduled`.

### 6.1 The Snake Game Loop

```kotlin
@Component
class SnakeGameLoop(
    private val context: ConfigurableApplicationContext
) {
    @Scheduled(fixedDelayString = "\${game.settings.tick-rate}")
    fun tick() {
        // game logic...
    }
}
```

The `@Scheduled` annotation is Spring's declarative mechanism for executing methods on a schedule. The `fixedDelayString` parameter accepts a property placeholder `${game.settings.tick-rate}` which resolves to `1000` milliseconds from `application.properties`.

**Convention discovered:** Spring's property placeholder resolution works inside annotation parameters. The `${...}` syntax is processed by Spring's `Environment` abstraction, supporting property sources from `application.properties`, YAML files, environment variables, JVM system properties, and command-line arguments — all with zero configuration.

### 6.2 The Reference Snake Game Loop

The reference `spring-snake` module uses a slightly different syntax:

```kotlin
@Scheduled(fixedRateString = $$"${game.settings.tick-rate}")
fun tick() { ... }
```

The `$$` prefix is a Kotlin-specific Spring convention. In Kotlin, `"${}"` is string template syntax. The `$$` tells the Kotlin compiler to produce a literal `$` in the string, so that Spring's `Environment` receives `${game.settings.tick-rate}` as a literal placeholder string rather than Kotlin interpolating a variable.

### 6.3 The 3D Souls Game Loop at 60 FPS

```kotlin
@Scheduled(fixedRateString = "#{1000 / \${game.settings.fps}}")
fun tick() { ... }
```

Here we see a **Spring Expression Language (SpEL)** expression embedded in the annotation parameter. The `#{}` syntax tells Spring to evaluate the expression `1000 / ${game.settings.fps}` using SpEL. Since `game.settings.fps` is `60`, this evaluates to approximately `16` milliseconds — 60 frames per second.

The `game.settings.fps` property is defined in `application.yaml`:

```yaml
game:
  settings:
    fps: 60
```

And is used elsewhere through:

```kotlin
@Value("#{1000.0 / \${game.settings.fps} / 1000.0}") private val deltaTimeSeconds: Double
```

This computes the per-frame delta time as `1000.0 / 60 / 1000.0 = 0.01666...` seconds, which is used for physics calculations that need to be frame-rate independent.

**Convention discovered:** The combination of `@Scheduled` with `@Value` using SpEL expressions creates a declarative timing system. The game's frame rate is a configuration property, not a compile-time constant. Changing `game.settings.fps` in the YAML file changes the game's behavior without recompilation.

### 6.4 The @EnableScheduling Convention

For `@Scheduled` to work, the `@EnableScheduling` annotation must be present on a `@Configuration` class:

```kotlin
@SpringBootApplication
@EnableScheduling
class SpringSnakeHelloApplication
```

**Convention discovered:** Spring's `@Enable*` annotations are feature toggles. They import configuration classes that register the infrastructure beans needed for the feature. `@EnableScheduling` registers `ScheduledAnnotationBeanPostProcessor`, which collects all `@Scheduled` methods and registers them with a `TaskScheduler`. This is the same convention used by `@EnableTransactionManagement`, `@EnableAsync`, `@EnableCaching`, `@EnableWebMvc`, and `@EnableMethodSecurity`.

---

## 7. From Cron to MillisCron: Extending Spring Scheduling

One of the most creative extensions in the codebase is the `MillisCronTrigger`. Standard Spring cron expressions support six fields (second, minute, hour, day-of-month, month, day-of-week) with a minimum resolution of one second. For a game running at 60 FPS, one-second resolution is useless.

### 7.1 The MillisCronTrigger

```kotlin
class MillisCronTrigger(expression: String) : Trigger {

    private val millisInterval: Long
    private val cronExpression: CronExpression
    // ...

    init {
        val fields = expression.trim().split(WHITESPACE)
        require(fields.size == 7) {
            "Millis cron requires 7 fields: <millis> <second> <minute> <hour> <day-of-month> <month> <day-of-week>"
        }

        millisInterval = when {
            fields[0] == "*"           -> 1L
            fields[0].startsWith("*/") -> fields[0].removePrefix("*/").toLong()
            else                       -> fields[0].toLong()
        }
        cronExpression = CronExpression.parse(fields.drop(1).joinToString(" "))
    }
    // ...
}
```

This class extends Spring's `Trigger` interface, which defines a single method:

```kotlin
fun nextExecution(context: TriggerContext): Instant?
```

The trigger invents a 7-field cron dialect: `millis second minute hour day-of-month month day-of-week`. The millis field controls the tick interval (e.g., `*/16` = every 16ms ≈ 60 FPS). The remaining six fields are standard Spring cron and act as a calendar gate — ticks only fire during seconds that match the cron expression.

The documentation in the source code explains:

```
// Examples:
//   "*/16 * * * * * *"         → 60 FPS, always
//   "*/16 * * 9-17 * * MON-FRI"   → 60 FPS, but only on business hours
//   "*/8 * * * * * SAT-SUN"    → 120 FPS, but only on weekends
```

**Convention discovered:** Spring's `Trigger` interface is an extensibility point. You can implement custom triggers for any scheduling strategy. The `MillisCronTrigger` demonstrates how to extend Spring's scheduling infrastructure by implementing `Trigger` and using `CronExpression` for the calendaring portion.

The actual game loop uses a simpler approach with `@Scheduled(fixedRateString = ...)`, but the `MillisCronTrigger` exists as a demonstration of how far Spring's scheduling semantics can be pushed.

---

## 8. Dependency Injection: The Backbone of Enterprise Gameplay

Dependency injection is Spring's core paradigm. The game codebase demonstrates DI conventions at every level.

### 8.1 Constructor Injection as the Gold Standard

Every game component uses **constructor injection**, which is Spring's recommended approach:

```kotlin
@Component
class GameLoop(
    private val renderService: RenderService,
    private val inputService: InputService,
    private val player: Player,
    private val metricsService: GameMetricsService,
    private val levelService: LevelService,
    private val playerRenderService: PlayerRenderService,
    private val hudRenderService: HudRenderService,
    private val mainMenuRenderService: MainMenuRenderService,
    private val playerAuthentication: PlayerAuthentication,
    private val doorService: DoorService,
    private val audioService: AudioService,
    private val applicationContext: ConfigurableApplicationContext,
    @Value("#{1000.0 / \${game.settings.fps} / 1000.0}") private val deltaTimeSeconds: Double,
) { ... }
```

**Convention discovered:** Constructor injection ensures that all dependencies are provided at construction time, making the component immutable (with `val` in Kotlin) and testable. The `@Component` annotation on the class makes it discoverable by component scanning. Spring infers the constructor parameters as dependencies and resolves them from the application context.

### 8.2 The @Lazy Convention for Circular Dependencies

```kotlin
@Component
class Player(
    private val levelService: LevelService,
    @Lazy private val potionRepository: PotionRepository,
    @Lazy private val metricsService: GameMetricsService,
    registry: MeterRegistry,
) { ... }
```

**Convention discovered:** `@Lazy` on a constructor parameter tells Spring to create a lazy-initializing proxy for that dependency. The actual bean is not instantiated until a method is called on the proxy. This solves circular dependency problems (Player references PotionRepository which references Player, etc.) without restructuring the code. The `@Lazy` convention is a way to break circular references while maintaining constructor injection.

### 8.3 @Value: Injecting Configuration

```kotlin
@Value("#{1000.0 / \${game.settings.fps} / 1000.0}") private val deltaTimeSeconds: Double
```

**Convention discovered:** `@Value` injects values from the Spring `Environment`. The `#{}` syntax uses SpEL, while `${}` uses property placeholders. They can be nested: `#{1000.0 / ${game.settings.fps} / 1000.0}` first resolves the property placeholder `game.settings.fps` to `60`, then evaluates the SpEL expression to `0.01666...`.

### 8.4 The @Configuration and @Bean Convention

Spring's Java-based container configuration uses `@Configuration` classes with `@Bean` methods:

```kotlin
@Configuration
class EnemyConfig {

    @Bean
    fun gruntEnemy() = SimpleEnemy("Grunt Alien", 50)

    @Bean
    fun eliteEnemy() = SimpleEnemy("Elite Destroyer", 100)

    @Bean
    fun bossEnemy() = SimpleEnemy("Boss Overlord", 250)
}
```

**Convention discovered:** `@Bean` methods in `@Configuration` classes produce beans that Spring manages. The method name becomes the bean name by default. The return type determines the bean type. Bean methods can inject dependencies through their parameters. This is a typesafe, refactor-friendly alternative to XML configuration.

---

## 9. Spring Data KeyValue: In-Memory Repositories for Game State

The reference `spring-snake` module uses Spring Data KeyValue with `@EnableMapRepositories` to create in-memory repositories for game state. This is a lesser-known Spring Data module that provides the same repository abstraction used by JPA, MongoDB, and Redis, but backed by an in-memory `java.util.Map`.

### 9.1 The FoodRepository in Spring Snake

```kotlin
@Repository
class FoodRepository {

    var food: Vec2 = Vec2.zero
    var foodType: FoodType = FoodType.EGG

    fun spawn(occupied: List<Vec2>): Vec2 {
        var pos: Vec2
        do {
            pos = Vec2(
                Random.nextInt(GRID_WIDTH).toFloat(),
                Random.nextInt(GRID_HEIGHT).toFloat(),
            )
        } while (pos in occupied)
        food = pos
        foodType = FoodType.entries.random()
        return food
    }
}
```

The `SnakeService` consumes this repository:

```kotlin
@Service
class SnakeService {
    var direction = Vec2.right
    val body = mutableListOf(
        Vec2(5f, 5f),
        Vec2(4f, 5f),
        Vec2(3f, 5f),
    )
    // ...
}
```

And the `GameLoop` injects both:

```kotlin
@Component
class GameLoop(
    private val snakeService: SnakeService,
    private val foodRepository: FoodRepository,
    private val gameRenderService: GameRenderService,
) { ... }
```

**Convention discovered:** Spring's `@Repository` annotation marks a class as a Data Access Object. In traditional Spring Data usage, `@Repository` triggers exception translation (converting database-specific exceptions into Spring's `DataAccessException` hierarchy). Even for in-memory repositories, the annotation convention serves as a documentation marker and enables component scanning.

### 9.2 PotionRepository in Spring Souls

The `spring-souls` module uses a more sophisticated pattern with a custom `PotionRepository`:

```kotlin
// PotionRecord is the domain entity
// PotionRepository provides CRUD operations
```

These repositories demonstrate that Spring Data's conventions apply equally to game state: repositories are injectable services that abstract away storage details, whether the backing store is an in-memory map, a relational database, or a Redis instance.

---

## 10. BeanDefinitionRegistryPostProcessor: Programming the Context Before It Exists

`BeanDefinitionRegistryPostProcessor` is Spring's most powerful extension point. It runs before any beans are instantiated, allowing you to programmatically register bean definitions. The `GameManagerRegistrar` uses this mechanism:

```kotlin
class GameManagerRegistrar : BeanDefinitionRegistryPostProcessor {

    override fun postProcessBeanDefinitionRegistry(registry: BeanDefinitionRegistry) {
        val scanner = ClassPathBeanDefinitionScanner(registry)
        scanner.addIncludeFilter(AnnotationTypeFilter(GameManager::class.java))
        scanner.scan("com.glycin")
    }

    override fun postProcessBeanFactory(beanFactory: ConfigurableListableBeanFactory) {}
}
```

### 10.1 What This Does

1. It creates a `ClassPathBeanDefinitionScanner` — the same scanner Spring uses for `@ComponentScan`.
2. It adds an include filter that matches any class annotated with `@GameManager`.
3. It scans the `com.glycin` package (and all subpackages) for matching classes.
4. For each matching class, it creates a `BeanDefinition` and registers it with the `BeanDefinitionRegistry`.

The result is that any class annotated with `@GameManager` anywhere in the `com.glycin` package hierarchy is automatically registered as a Spring bean, even if it is not annotated with `@Component`, `@Service`, or `@Repository`.

### 10.2 The Hello Module Equivalent

The `spring-pong-hello` module demonstrates the same concept more simply:

```kotlin
class PongBeanRegistrar : BeanDefinitionRegistryPostProcessor {
    override fun postProcessBeanDefinitionRegistry(registry: BeanDefinitionRegistry) {
        val playerWon = Random.nextBoolean()
        val targetClass = if (playerWon) {
            WinnerService::class.java
        } else {
            LoserService::class.java
        }

        val definition = GenericBeanDefinition().apply {
            beanClass = targetClass
        }
        registry.registerBeanDefinition("dynamicCoolService", definition)
    }
}
```

**Convention discovered:** `BeanDefinitionRegistryPostProcessor` is the earliest extension point in Spring's lifecycle. It runs before any bean instantiation, bean post-processing, or bean initialization. This makes it the correct place for programmatic bean registration. The `GenericBeanDefinition` is the programmatic equivalent of XML's `<bean>` element.

### 10.3 The @Import Convention

In the pong module, the `PongBeanRegistrar` is imported via `@Import`:

```kotlin
@Configuration
@Import(PongBeanRegistrar::class)
class PongBeanConfiguration
```

**Convention discovered:** `@Import` tells Spring to register the specified class as a bean definition. When the imported class is a `BeanDefinitionRegistryPostProcessor`, Spring detects this and processes it during the appropriate lifecycle phase. The `@Import` annotation is Spring's mechanism for declaratively including configuration classes and components from other packages without using `@ComponentScan`.

---

## 11. BeanRegistrarDsl: A Modern Kotlin DSL for Dynamic Registration

The full `spring-pong` module demonstrates a more sophisticated approach using Spring's Kotlin DSL:

```kotlin
class CoolBeanRegistrar : BeanRegistrarDsl({
    val playerWon = PongGame.play()
    if (playerWon) {
        logger.info("Player wins! Registering SuperCoolService")
        registerBean<SuperCoolService>()
    } else {
        logger.info("AI wins! Registering KindaCoolService")
        registerBean<KindaCoolService>()
    }
})
```

### 11.1 What Is BeanRegistrarDsl?

`BeanRegistrarDsl` is a Spring Framework 6+ / Spring Boot 3+ Kotlin DSL that provides a typesafe way to register beans programmatically. The lambda receiver (`BeanRegistrarDsl`) provides `registerBean<T>()` functions that create bean definitions with type inference.

The `CoolBeanRegistrar` is itself imported via `@Import(CoolBeanRegistrar::class)` in a `@Configuration` class:

```kotlin
@Configuration
@Import(CoolBeanRegistrar::class)
class CoolBeanConfiguration
```

### 11.2 The Game-Driven Bean Registration

The crucial detail is that `PongGame.play()` is a synchronous blocking call that displays a Swing window and plays a real Pong game. The player plays Pong. The outcome determines which bean is registered. If the player wins, `SuperCoolService` (with "coolness" 9001) is registered. If the AI wins, `KindaCoolService` (with "coolness" 1337) is registered.

Then a `@RestController` consumes the dynamically registered bean:

```kotlin
@RestController
class RestController(
    private val coolService: CoolService
) {
    @GetMapping("/cool")
    fun getCoolFactor() = coolService.getCoolness()
}
```

**Convention discovered:** Dynamic bean registration via `BeanRegistrarDsl` allows bean creation decisions to depend on runtime conditions — in this case, the outcome of a game. This is a profound demonstration of Spring's flexibility: the bean that serves the `/cool` endpoint is determined by how well the player plays Pong.

The `PongGame` uses `CountDownLatch` for synchronous blocking:

```kotlin
fun play(): Boolean {
    val latch = CountDownLatch(1)
    var playerWon = false
    // ... Swing game runs on Event Dispatch Thread ...
    game.onGameEnd = { result ->
        playerWon = result
        CoroutineScope(Dispatchers.Swing).launch {
            delay(2000)
            frame.dispose()
            latch.countDown()
        }
    }
    latch.await()
    return playerWon
}
```

**Convention discovered:** `CountDownLatch` is the standard Java concurrency primitive for blocking a thread until one or more asynchronous operations complete. In Spring, it is commonly used when a blocking initialization step (like playing a game) must complete before the application context finishes loading.

---

## 12. Dynamic Bean Destruction: Removing Beans at Runtime

Just as beans can be registered programmatically, they can be destroyed programmatically. The `spring-shooter-hello` module demonstrates this:

```kotlin
@SpringBootApplication
class SpringShooterHelloApplication(
    private val context: ConfigurableApplicationContext
) {
    @Bean
    fun gameRunner() = CommandLineRunner {
        val beanFactory = context.beanFactory as DefaultListableBeanFactory
        var enemies = beanFactory.getBeanNamesForType(SimpleEnemy::class.java)

        for (enemyBeanName in enemies) {
            val enemy = beanFactory.getBean(enemyBeanName, SimpleEnemy::class.java)
            println(">>> HIT! Dealing damage to ${enemy.name}...")

            beanFactory.destroySingleton(enemyBeanName)
            if (beanFactory.containsBeanDefinition(enemyBeanName)) {
                beanFactory.removeBeanDefinition(enemyBeanName)
            }
            println("Bean '$enemyBeanName' is now completely removed from context.")
        }
        context.close()
    }
}
```

### 12.1 The Mechanics of Bean Destruction

1. **`beanFactory.destroySingleton(beanName)`**: Calls the bean's `@PreDestroy` callback and removes it from the singleton cache.
2. **`beanFactory.removeBeanDefinition(beanName)`**: Removes the bean's metadata from the registry, preventing future lazy instantiation.
3. **`context.close()`**: Gracefully shuts down the entire application context.

**Convention discovered:** The `DefaultListableBeanFactory` — Spring's default bean factory implementation — provides programmatic access to bean registration, destruction, and definition management. Casting `ConfigurableApplicationContext.beanFactory` to `DefaultListableBeanFactory` gives you full control over the container. This is intentionally similar to how entities in a game are spawned and despawned — but in this case, the entities *are* Spring beans.

---

## 13. Spring Security: Method-Level Authorization as a Gate Mechanic

One of the most brilliant conceptual mappings in this codebase is using Spring Security's `@PreAuthorize` annotation as a game mechanic for blocking doors and walls. In a souls-like game, fog walls block the player's progress until they have proven themselves worthy. In the Spring game, those same fog walls are guarded by Spring Security.

### 13.1 The DoorService

```kotlin
@Service
class DoorService {

    @WithLoopingSound("audio/boss_theme.wav", volume = 0.6f)
    @PreAuthorize("hasAuthority('BOSS')")
    fun traverseWhiteFogWall(): DoorResult {
        logger.info("White fog wall dissolved")
        return DoorResult.OPENED
    }

    @PreAuthorize("hasAuthority('KEY_GOLDEN')")
    fun openGoldenDoor(doorX: Int, doorZ: Int): DoorResult {
        logger.info("Golden door opened at ({}, {})", doorX, doorZ)
        return DoorResult.OPENED
    }
}
```

### 13.2 How It Works as a Game Mechanic

1. The player walks toward a white fog wall in the 3D world.
2. The game loop detects the player is adjacent to a boss-wall tile.
3. It calls `doorService.traverseWhiteFogWall()`.
4. Spring Security's `@PreAuthorize("hasAuthority('BOSS')")` checks the `SecurityContext`.
5. If the player does not have the `BOSS` authority, an `AccessDeniedException` is thrown.
6. The game loop catches the exception and displays a notification: "A SCRUM WALL BLOCKS YOUR PATH."
7. If the player defeats all enemies, the game loop grants the `BOSS` authority: `playerAuthentication.grant("BOSS")`.
8. The next attempt to traverse the fog wall succeeds, and the wall dissolves.

```kotlin
// In GameLoop.tick():
if (tile == TILE_BOSS_WALL) {
    try {
        doorService.traverseWhiteFogWall()
        levelRenderService.removeAllBossWalls()
        hudRenderService.showNotification("THE SCRUM WALL DISSOLVES", 3f, 0.9f, 0.9f, 1f)
        metricsService.recordDoorOpened("fog_wall")
    } catch (e: AccessDeniedException) {
        hudRenderService.showNotification("A SCRUM WALL BLOCKS YOUR PATH", 3f, 0.8f, 0.2f, 0.2f)
        metricsService.recordDoorDenied("fog_wall")
    }
}
```

**Convention discovered:** Spring Security's `@PreAuthorize` is designed for web endpoint authorization, but it is a general-purpose AOP mechanism. Methods on any Spring bean can be annotated with `@PreAuthorize`. When the method is invoked, Spring Security's method interceptor checks the authorization expression against the current `Authentication` in the `SecurityContext`. This is identical to how it secures `@RequestMapping` methods in controllers — the same mechanism, just applied to a different domain.

### 13.3 The @EnableMethodSecurity Convention

For `@PreAuthorize` to work, the `@EnableMethodSecurity` annotation must be present:

```kotlin
@Configuration
@EnableMethodSecurity
class SecurityConfig { ... }
```

**Convention discovered:** `@EnableMethodSecurity` (Spring Security 6+, replacing the older `@EnableGlobalMethodSecurity`) registers the `AuthorizationManagerBeforeMethodInterceptor` that processes `@PreAuthorize`, `@PostAuthorize`, `@PreFilter`, and `@PostFilter` annotations. Like all `@Enable*` annotations, it imports the necessary infrastructure beans.

---

## 14. Custom Authentication Tokens: The Player as a Security Principal

Spring Security's `Authentication` interface represents the currently authenticated user. The game codebase extends this with a custom `PlayerAuthentication` implementation that mutates at runtime as the player gains and loses abilities.

### 14.1 PlayerAuthentication

```kotlin
class PlayerAuthentication(
    private val playerName: String,
    private val playerAuthorities: MutableSet<GrantedAuthority> = ConcurrentHashMap.newKeySet(),
) : AbstractAuthenticationToken(playerAuthorities) {

    init {
        isAuthenticated = true
    }

    override fun getCredentials(): Any? = null
    override fun getPrincipal(): String = playerName

    fun grant(authority: String) {
        playerAuthorities.add(SimpleGrantedAuthority(authority))
    }

    fun revoke(authority: String) {
        playerAuthorities.removeIf { it.authority == authority }
    }

    override fun getAuthorities(): MutableCollection<out GrantedAuthority> = playerAuthorities
}
```

### 14.2 How It Integrates with Spring Security

`AbstractAuthenticationToken` is Spring Security's base implementation of `Authentication`. By extending it, `PlayerAuthentication` gets:

1. **`isAuthenticated` property management**: The base class tracks whether the token is authenticated.
2. **`authorities` collection**: The base class manages the collection of `GrantedAuthority` objects.
3. **Principal/credentials separation**: The player name serves as the principal, and credentials are null (since this is not a password-based system).

### 14.3 Dynamic Authority Grants

The `grant()` and `revoke()` methods use `ConcurrentHashMap.newKeySet()`, which creates a thread-safe `Set<GrantedAuthority>`. This is important because the security context may be accessed from multiple threads (e.g., the game loop thread and the HTTP actuator thread).

The `PlayerAuthentication` is created in `SecurityConfig`:

```kotlin
@Configuration
class SecurityConfig {
    @Bean
    fun playerAuthentication(): PlayerAuthentication {
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL)
        val auth = PlayerAuthentication("Alex")
        SecurityContextHolder.getContext().authentication = auth
        return auth
    }
}
```

**Convention discovered:** `SecurityContextHolder.MODE_INHERITABLETHREADLOCAL` is a strategy where the security context is inherited by child threads. This is essential in the game context because the game loop runs on a thread pool (configured with `spring.task.scheduling.pool.size: 2`), and child threads dispatched from the main thread need to inherit the player's authentication state.

### 14.4 Authority Granting as Game Progression

The grant mechanism is used throughout the game as a progression system:

- Defeating all enemies grants `BOSS` authority (enabling fog wall passage).
- Picking up a key grants `KEY_GOLDEN` authority (enabling golden door passage).
- In the survivors module, completing upgrade tiers grants specific upgrade authorities.

```kotlin
// In UpgradeManager:
playerAuthentication.grant("UPGRADE_BASE_T1")
upgrade.grantedAuthority?.let { playerAuthentication.grant(it) }
```

And the `UpgradeGateService` checks these authorities:

```kotlin
@Service
class UpgradeGateService {
    @PreAuthorize("hasAuthority(#authority)")
    fun requireAuthority(authority: String): Boolean = true
}
```

**Convention discovered:** Spring Security's `#authority` syntax in SpEL expressions refers to the method parameter named `authority`. This allows dynamic authority checking at the method level.

---

## 15. Transaction Management: ACID Guarantees for Game State

The `spring-survivors` module uses Spring's transaction management to implement a rhythm game with state rollback. The player moves on a grid on every beat of the music. If the player misses a beat, the game should roll back their position to the last safe state.

### 15.1 The BeatTransactionService

```kotlin
@Service
class BeatTransactionService {

    @Transactional
    fun <T> executeOnBeat(action: () -> T): T = action()
}
```

This service defines a `@Transactional` boundary around a lambda. The `action` lambda is executed within a Spring transaction context. If the action throws a runtime exception (like `MissedBeatException`), the transaction is rolled back.

### 15.2 The GameTransactionManager

The transaction is managed by a custom `AbstractPlatformTransactionManager`:

```kotlin
@GameManager
class GameTransactionManager(
    private val player: Player,
    private val autoSaveGameState: AutoSaveGameState,
) : AbstractPlatformTransactionManager() {

    private val transactionObject = Any()

    override fun doGetTransaction(): Any = transactionObject
    override fun doBegin(transaction: Any, definition: TransactionDefinition) {}

    override fun doCommit(status: DefaultTransactionStatus) {
        if (autoSaveGameState.snapshotRequested) {
            autoSaveGameState.snapshotRequested = false
            autoSaveGameState.playerGridPos = player.gridPos
        }
    }

    override fun doRollback(status: DefaultTransactionStatus) {
        player.moveTo(autoSaveGameState.playerGridPos)
    }
}
```

### 15.3 How the Transaction Semantics Work

1. **The game loop calls `txService.executeOnBeat { ... }`** which starts a Spring transaction. The `@Transactional` annotation triggers `TransactionInterceptor` to begin a transaction using the `PlatformTransactionManager`.
2. **Inside the transaction**, the game processes player input, updates positions, and performs attacks. If the player successfully hits the beat, execution continues.
3. **On commit**: The `GameTransactionManager.doCommit()` method is called. If a snapshot was requested (the player successfully performed an action on the beat), the player's current grid position is saved to `AutoSaveGameState`.
4. **On missed beat**: A `MissedBeatException` (a `RuntimeException`) is thrown. Spring's transaction interceptor detects the exception and calls `doRollback()`.
5. **On rollback**: The `GameTransactionManager.doRollback()` reverts the player's position to the last saved snapshot. The player is effectively teleported back to where they were before the missed beat.

**Convention discovered:** Spring's `AbstractPlatformTransactionManager` is designed for database transactions (JDBC `Connection` commit/rollback, JTA XA transactions, etc.). But the abstraction is general enough to manage *any* stateful resource. The game repurposes it for in-memory game state, demonstrating that transaction semantics are about atomicity and consistency, not just databases.

The `@EnableTransactionManagement` annotation enables this feature:

```kotlin
@SpringBootApplication
@EnableTransactionManagement
class SpringSurvivorsHelloApplication
```

---

## 16. Custom Transaction Managers: Rolling Back Player Position

The hello module version of the survivor's transaction manager provides a simpler, self-contained demonstration:

```kotlin
@Component("transactionManager")
class GameTransactionManager(
    private val player: Player,
    private val autoSave: AutoSaveState
) : AbstractPlatformTransactionManager() {

    private val transactionObject = Any()

    override fun doGetTransaction(): Any = transactionObject
    override fun doBegin(transaction: Any, definition: TransactionDefinition) {}
    override fun doCommit(status: DefaultTransactionStatus) {
        autoSave.playerGridX = player.positionX
        println("[Tx Commit] Safe snapshot saved. Coordinates committed to: X = ${autoSave.playerGridX}")
    }
    override fun doRollback(status: DefaultTransactionStatus) {
        player.positionX = autoSave.playerGridX
        println("[Tx Rollback] Action failed! Player position reverted back to: X = ${player.positionX}")
    }
}
```

### 16.1 The @Component("transactionManager") Convention

**Convention discovered:** The bean is named `"transactionManager"` via the `@Component` value. Spring's `@Transactional` infrastructure looks for a bean named `"transactionManager"` by default. If it finds one, it uses it as the transaction manager. This is an example of convention over configuration: name your transaction manager bean `"transactionManager"` and Spring automatically discovers it.

If you need multiple transaction managers, you would use `@Transactional("otherTransactionManager")` to specify which one to use.

### 16.2 The AutoSaveState Component

```kotlin
@Component
class AutoSaveState {
    var playerGridX = 0
}
```

This is a simple mutable state holder, analogous to a database savepoint. It stores the last committed player position and is shared between the transaction manager and the game loop.

---

## 17. Spring Actuator: Health Indicators as a HUD Backend

Spring Boot Actuator is typically used for production monitoring: health checks, metrics, environment information, and thread dumps. The Spring Souls module repurposes Actuator's health endpoint as a real-time data feed for the game's HUD.

### 17.1 Custom Health Indicators

The module defines four custom `HealthIndicator` beans:

**Player HP:**

```kotlin
@Component("playerHp")
class PlayerHpHealthIndicator(
    private val player: Player,
) : HealthIndicator {

    override fun health(): Health {
        val builder = when {
            !player.isAlive -> Health.down()
            player.hpPercent <= 0.0f -> Health.status("OUT_OF_SERVICE")
            else -> Health.up()
        }
        return builder
            .withDetail("hp", player.hp)
            .withDetail("maxHp", player.maxHp)
            .withDetail("percentage", "%.0f%%".format(player.hpPercent * 100))
            .build()
    }
}
```

**Stamina:**

```kotlin
@Component("stamina")
class StaminaHealthIndicator(
    private val player: Player,
) : HealthIndicator {
    override fun health(): Health {
        val builder = when {
            player.stamina <= 0f -> Health.status("OUT_OF_SERVICE")
            else -> Health.up()
        }
        return builder
            .withDetail("stamina", "%.1f".format(player.stamina))
            .withDetail("maxStamina", "%.1f".format(player.maxStamina))
            .withDetail("percentage", "%.0f%%".format(player.staminaPercent * 100))
            .build()
    }
}
```

**Potion charges:**

```kotlin
@Component("potion")
class PotionHealthIndicator(
    private val potionRepository: PotionRepository,
) : HealthIndicator {
    override fun health(): Health {
        val potions = potionRepository.findAll()
        val builder = if (potions.isNotEmpty()) Health.up() else Health.unknown()
        return builder
            .withDetail("charges", potions.size)
            .withDetail("potions", potions.map { "potion(heal=${(it.healPercent * 100).toInt()}%)" })
            .build()
    }
}
```

**Boss HP:**

```kotlin
@Component("bossHp")
class BossHpHealthIndicator(
    private val bossRenderService: BossRenderService,
) : HealthIndicator {
    override fun health(): Health {
        val boss = bossRenderService.boss
            ?: return Health.up()
                .withDetail("hp", 0)
                .withDetail("maxHp", 0)
                .withDetail("percentage", "N/A")
                .build()
        // ...
    }
}
```

### 17.2 The @Component Naming Convention

**Convention discovered:** The `@Component("playerHp")` annotation gives the bean a specific name. For `HealthIndicator` beans, this name becomes the component name in the health endpoint response. The Actuator response will have a `components` map with keys matching these bean names:

```json
{
  "status": "UP",
  "components": {
    "playerHp": {
      "status": "UP",
      "details": { "hp": 75, "maxHp": 100, "percentage": "75%" }
    },
    "stamina": { "status": "UP", "details": { ... } },
    "potion": { "status": "UP", "details": { ... } },
    "bossHp": { "status": "UP", "details": { ... } }
  }
}
```

### 17.3 Health Status Conventions

The `Health` builder supports standard status values:
- `Health.up()` - Component is healthy (green in the HUD)
- `Health.down()` - Component is failing (player is dead)
- `Health.unknown()` - Status is unknown (no potions)
- `Health.status("OUT_OF_SERVICE")` - Custom status for depleted resources (no stamina)

The status mapping:
- `Health.up()` -> HUD bar is green
- `Health.down("OUT_OF_SERVICE")` -> HUD bar is red (stamina depleted, player dead)

---

## 18. Health Polling: Turning /actuator/health Into a Real-Time Data Feed

The `HealthPollingService` is the bridge between Spring Boot Actuator and the game's HUD. It polls the `/actuator/health` endpoint at 10Hz (every 100ms) and maps the response to HUD state:

```kotlin
@Service
class HealthPollingService(
    private val hudRenderService: HudRenderService,
    @Value("${server.port:8080}") private val serverPort: Int,
) {
    private val restClient = RestClient.create()

    @Scheduled(fixedRate = 100)
    fun pollHealth() {
        try {
            val response = restClient.get()
                .uri("http://localhost:$serverPort/actuator/health")
                .retrieve()
                .body<HealthResponse>() ?: return

            val hp = response.components.playerHp
            val hpCurrent = (hp.details["hp"] as? Number)?.toFloat() ?: 0f
            val hpMax = (hp.details["maxHp"] as? Number)?.toFloat() ?: 1f
            hudRenderService.hpPercent = hpCurrent / hpMax
            hudRenderService.hpStatus = hp.status
            // ... stamina, potions, boss HP ...
        } catch (e: Exception) {
            logger.trace("Health poll failed (server may not be ready yet): {}", e.message)
        }
    }
}
```

### 18.1 The Self-Polling Architecture

This is one of the most conceptually wild patterns in the codebase: the Spring Boot application runs an embedded Tomcat server on port 8080. The same application has a `@Scheduled` method that makes an HTTP GET request to `http://localhost:8080/actuator/health`. It is a self-referential architecture — the application consumes its own API to read state that it itself published.

**Breakdown:**
1. The `Player` component manages HP, stamina, and position in memory.
2. The custom `HealthIndicator` beans query the `Player` and `PotionRepository` and format the data as a health response.
3. Actuator publishes this via HTTP at `/actuator/health`.
4. The `HealthPollingService` makes an HTTP request to this same endpoint.
5. It parses the response and updates the `HudRenderService`, which draws the HUD overlay in the OpenGL rendering.

### 18.2 Why Not Direct State Access?

The architecture chooses REST polling over direct bean access. This is arguably an anti-pattern (why not just inject `Player` into `HudRenderService`?), but it demonstrates an important Spring convention: **Actuator endpoints are first-class data sources**. The pattern makes sense if you consider:
1. **Decoupling**: The rendering code never needs to know about the `Player` bean.
2. **Uniform access**: The same endpoint that feeds the HUD could feed an external monitoring dashboard.
3. **Network transparency**: The HUD could theoretically run on a separate machine (e.g., a stream overlay).

### 18.3 The RestClient Convention

**Convention discovered:** `RestClient` is the Spring Framework 6+ replacement for `RestTemplate`. It provides a fluent, synchronous HTTP API. The `create()` factory method creates a default instance, and `get().uri(...).retrieve().body<T>()` performs a GET request and deserializes the response to the specified type.

The `@Value("${server.port:8080}")` demonstrates the property placeholder default value convention: if `server.port` is not set, default to `8080`.

---

## 19. Micrometer Metrics: Instrumenting Every Slash and Spell

Micrometer is the application metrics facade that ships with Spring Boot. It provides a vendor-neutral API for instrumenting code with counters, timers, gauges, and distribution summaries. The game modules use it extensively.

### 19.1 The Souls GameMetricsService

```kotlin
@Service
class GameMetricsService(
    private val registry: MeterRegistry,
) {
    private val tickTimer = registry.timer("game.tick.duration")

    fun recordDeath(cause: String) {
        registry.counter("deaths.total", "cause", cause).increment()
    }

    fun recordDamageDealt(amount: Double, weapon: String, enemyType: String) {
        registry.summary("damage.dealt", "weapon", weapon, "enemy_type", enemyType).record(amount)
    }

    fun recordDoorOpened(doorName: String) {
        registry.counter("doors.opened", "door_name", doorName).increment()
    }

    fun startBossFight(bossName: String): Timer.Sample = Timer.start(registry)

    fun endBossFight(sample: Timer.Sample, bossName: String, outcome: String) {
        sample.stop(registry.timer("boss.fight.duration", "boss_name", bossName, "outcome", outcome))
    }

    fun timeGameTick(block: () -> Unit) {
        tickTimer.record(block)
    }
}
```

### 19.2 Micrometer Conventions

1. **`MeterRegistry` injection**: Spring Boot auto-configures a `MeterRegistry` bean (composite of all registered registries: Prometheus, OTel, JMX, etc.). You inject this into your service and use it to create meters.

2. **Counter**: `registry.counter("name", "tag1", "val1", "tag2", "val2")` creates or retrieves a counter. Tag key-value pairs are alternated in the varargs. Counters can only increase (monotonic).

3. **Timer**: `registry.timer("name")` creates a timer for recording durations. `Timer.Sample` provides `start()`/`stop()` for measuring elapsed time.

4. **DistributionSummary**: `registry.summary("name", ...)` records a stream of values (not just durations) and provides percentile approximations.

5. **Gauge**: `registry.gauge("name", stateObject, lambda)` creates a gauge that observes a value by applying a function to a state object. Unlike counters/timers/summaries, gauges are sampled, not recorded.

### 19.3 Direct Gauge Registration in Player

```kotlin
class Player(..., registry: MeterRegistry) {
    init {
        registry.gauge("player.hp", this) { it.hp.toDouble() }
        registry.gauge("player.stamina", this) { it.stamina.toDouble() }
        registry.gauge("player.potion.charges", this) { it.potionCharges.toDouble() }
    }
}
```

**Convention discovered:** Gauges can be registered inline in any component constructor. The gauge takes a reference to the state object (`this` in this case) and a `ToDoubleFunction` that extracts the current value. This is the idiomatic way to monitor mutable state — the gauge always reflects the current value when sampled, without requiring explicit updates.

### 19.4 The Survivors GameMetricsService

```kotlin
@Service
class GameMetricsService(
    private val registry: MeterRegistry,
    difficultyManager: DifficultyManager,
) {
    private val highestCombo = AtomicInteger(0)

    init {
        registry.gauge("combo.highest", highestCombo) { it.toDouble() }
        registry.gauge("beats.total", difficultyManager) { it.totalBeats.toDouble() }
    }

    fun recordBeatHit() { registry.counter("beats.hit").increment() }
    fun recordBeatMissed() { registry.counter("beats.missed").increment() }

    @EventListener
    fun onEnemyDied(event: EnemyDiedEvent) {
        registry.counter("enemies.defeated", "enemy_type", event.enemyType.name).increment()
    }

    fun recordUpgradeChosen(upgradeName: String) {
        registry.counter("upgrades.chosen", "upgrade_name", upgradeName).increment()
    }
}
```

**Convention discovered:** Micrometer gauges work with `AtomicInteger` (a thread-safe mutable holder). The lambda `{ it.toDouble() }` converts the `AtomicInteger` to a `double` for the gauge. This is the standard pattern for gauges that need to be updated from multiple threads.

### 19.5 OTLP Export Configuration

From `application.yaml`:

```yaml
management:
  otlp:
    metrics:
      export:
        url: http://localhost:4318/v1/metrics
        step: 5s
```

**Convention discovered:** Spring Boot AutoConfiguration for OTLP metrics export configures the Micrometer OTLP registry to send metrics to an OpenTelemetry Collector. The `step: 5s` controls how often metrics are exported. The OTel Collector then forwards to Prometheus, which Grafana queries for dashboards. This is the standard Spring Boot observability stack.

---

## 20. Application Events: Loose Coupling Through the Event Bus

Spring's `ApplicationEventPublisher` provides a publish-subscribe event bus within the application context. The survivors module uses this extensively for decoupled communication between game systems.

### 20.1 Publishing Events

The `UpgradeManager` publishes a `LevelUpEvent` when the player gains enough XP:

```kotlin
// In XpManager:
eventPublisher.publishEvent(LevelUpEvent(this))
```

The `EnemyManager` publishes an `EnemyDiedEvent` when an enemy is defeated:

The `LightningEffect` publishes a `LightningFinishedEvent` when a lightning animation completes:

### 20.2 Listening for Events

```kotlin
@GameManager
class UpgradeManager(...) {

    @EventListener
    fun onLevelUp(event: LevelUpEvent) {
        gameState.frozen = true
        // ... create upgrade pickups ...
    }

    @EventListener
    fun onLightningFinished(event: LightningFinishedEvent) {
        val pickup = pendingUpgrades.remove(event.gridPos) ?: return
        pickups[event.gridPos] = pickup
    }
}
```

And in the metrics service:

```kotlin
@Service
class GameMetricsService(...) {

    @EventListener
    fun onEnemyDied(event: EnemyDiedEvent) {
        registry.counter("enemies.defeated", "enemy_type", event.enemyType.name).increment()
    }
}
```

### 20.3 Event Conventions

1. **`@EventListener`**: Marks a method as an event listener. Spring's `EventListenerMethodProcessor` (itself a `BeanPostProcessor`) discovers these methods and registers them with the application event multicaster.
2. **Type-based dispatch**: The event type is inferred from the method parameter. Spring dispatches events to all listeners whose parameter type matches the event type (or is a supertype).
3. **Synchronous by default**: Event listeners are invoked synchronously by default, in the publisher's thread. Use `@Async` for asynchronous handling.
4. **Generic events**: You can listen to `PayloadApplicationEvent<T>` for type-safe generic event handling.

**Convention discovered:** Spring's event system is a lightweight alternative to a full message broker for in-process communication. It enforces loose coupling — the publisher and listener don't know about each other — while maintaining type safety.

---

## 21. AOP and Proxying: Sound Effects as Method Interceptors

The `SoundBeanPostProcessor` (detailed in Section 5.2) creates AOP proxies around beans annotated with `@WithSound` or `@WithLoopingSound`. This is Spring AOP in its most raw form.

### 21.1 ProxyFactory

```kotlin
return ProxyFactory(bean).apply {
    isProxyTargetClass = true
    addAdvice(MethodInterceptor { invocation ->
        // ... play sound before method execution ...
        invocation.proceed()
    })
}.proxy
```

`ProxyFactory` is Spring's programmatic proxy factory. It supports:
- **JDK dynamic proxies**: When the bean implements at least one interface.
- **CGLIB proxies**: When `isProxyTargetClass = true` or the bean has no interfaces.

The `proxy` property returns the created proxy, which is then returned from `postProcessAfterInitialization` in place of the original bean. Spring stores the proxy in the application context, and all other beans that depend on this bean receive the proxy.

### 21.2 The MethodInterceptor Interface

`MethodInterceptor` is an AOP Alliance interface with a single method:

```kotlin
fun invoke(invocation: MethodInvocation): Any?
```

The `invocation.proceed()` call executes the original method. The interceptor can:
1. Do something before `proceed()` (like starting a sound).
2. Do something after `proceed()` (like stopping a sound).
3. Modify the return value.
4. Wrap `proceed()` in a `try/catch`.

**Convention discovered:** This is the same `MethodInterceptor` used by Spring's `@Transactional`, `@Async`, and `@Retryable`. The annotation-based sound effect system is architecturally identical to these enterprise patterns.

---

## 22. Profiles and Externalized Configuration: YAML as a Level Editor

Spring Boot's externalized configuration convention is put to creative use in the shooter and survivors modules.

### 22.1 Profile-Specific Configuration as Game Levels

In `spring-shooter`, the game has multiple YAML configuration files:

- `application.yaml` — base configuration
- `application-tutorial.yaml` — tutorial level configuration
- `application-level1.yaml` — first level configuration

Spring Boot's profile convention dictates that `application-{profile}.yaml` files override properties from `application.yaml` when the corresponding profile is active. The game uses this to switch between levels:

```kotlin
// In GameLoop:
environment.setActiveProfiles("level1")  // or "tutorial"
```

### 22.2 The Level Map in application.yaml (Spring Souls)

The 3D souls game embeds the entire level map as YAML:

```yaml
game:
  level:
    rows:
      - "1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1"
      - "1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,0,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1,1"
      # ... 85 more rows ...
```

Where:
- `0` = empty floor
- `1` = wall
- `2` = door
- `3` = potion
- `4` = boss wall
- `5` = enemy
- `6` = key
- `7` = boss

**Convention discovered:** YAML multi-line strings and nested mappings provide a human-readable level editor format. The `@Value` annotation or `@ConfigurationProperties` can bind these values to Java/Kotlin objects. This is the standard Spring Boot convention for complex configuration — keep it as structured YAML, not flat properties.

### 22.3 The Millis Cron in YAML

```yaml
game:
  settings:
    cron: "*/16 * * * * * *"
```

This 7-field cron expression is consumed by `MillisCronTrigger` (Section 7) and controls the game's update rate.

### 22.4 Configuration Property Class Pattern

```kotlin
@Component
@ConfigurationProperties("game.settings")
class GameSettings {
    var fps: Int = 60
    var windowWidth: Int = 1200
    var windowHeight: Int = 800
    // ...
}
```

**Convention discovered:** `@ConfigurationProperties` binds external configuration to structured objects. The prefix `game.settings` maps properties like `game.settings.fps` to the `fps` field. This is the idiomatic alternative to scattering `@Value` annotations throughout the codebase.

---

## 23. Kotlin-Specific Conventions: Extension Functions, Data Classes, DSLs

The codebase uses Kotlin conventions extensively, and these interact with Spring conventions in interesting ways.

### 23.1 Extension Functions

The `MathExtensions.kt` and `ImageExtensions.kt` files add extension functions:

```kotlin
// MathExtensions.kt
fun Vec3.normalized(): Vec3 { ... }
operator fun Vec3.plus(other: Vec3): Vec3 { ... }

// ImageExtensions.kt
fun BufferedImage.toTexture(): Texture { ... }
```

**Convention discovered:** Kotlin extension functions allow adding methods to existing classes without modifying them. This is used to add game-specific operations to math primitives and image classes.

### 23.2 Data Classes for Value Objects

```kotlin
data class Vec2(val x: Float, val y: Float)
data class GridPos(val col: Int, val row: Int)
```

**Convention discovered:** Kotlin data classes provide `equals()`, `hashCode()`, `toString()`, `copy()`, and destructuring automatically. They are ideal for value objects like vectors, positions, and configuration data.

### 23.3 The DSL Convention for Bean Registration

The `BeanRegistrarDsl` is a Kotlin DSL:

```kotlin
class CoolBeanRegistrar : BeanRegistrarDsl({
    registerBean<SuperCoolService>()
})
```

The lambda with receiver pattern (`BeanRegistrarDsl.() -> Unit`) allows the DSL to provide type-safe builder functions. This is a Kotlin convention that Spring adopted for its Kotlin support.

### 23.4 The Spring-Provided DSLs

Spring Boot provides several Kotlin DSLs:
- `BeanRegistrarDsl` — for programmatic bean registration
- `bean { }` in `BeanDefinitionDsl` — for functional bean definitions
- `http { }` in `HttpSecurityDsl` — for Spring Security configuration

The security configuration uses this:

```kotlin
@Configuration
class SecurityConfig {
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            csrf { disable() }
            formLogin { disable() }
            httpBasic { disable() }
            authorizeHttpRequests {
                authorize(anyRequest, permitAll)
            }
        }
        return http.build()
    }
}
```

The `http { }` block is the Kotlin DSL for configuring `HttpSecurity`. Each nested block (`csrf { }`, `authorizeHttpRequests { }`) corresponds to a configuration step. The `import org.springframework.security.config.annotation.web.invoke` import enables the `invoke` operator that makes this DSL work.

---

## 24. Testing Spring Games: CommandLineRunner as Integration Test

The hello modules demonstrate a testing convention that leverages Spring Boot's `CommandLineRunner` as an integration test mechanism.

### 24.1 The CommandLineRunner Convention

```kotlin
@SpringBootApplication
class SpringSoulsHelloApplication(
    private val context: ConfigurableApplicationContext,
    private val doorService: DoorService,
    private val playerAuth: PlayerAuthentication
) {
    @Bean
    fun soulsRunner() = CommandLineRunner {
        // ... test security scenarios ...
        println("All security checks successfully demonstrated! Closing context.")
        SpringApplication.exit(context, { 0 })
    }
}
```

`CommandLineRunner` is a Spring Boot functional interface that gets executed after the application context is fully loaded but before the application "starts" in the traditional sense. The beans `run()` method receives command-line arguments.

**Convention discovered:** By injecting all the beans the test needs into the `@SpringBootApplication` class itself and defining a `CommandLineRunner` bean, the hello modules create self-contained integration tests that:
1. Start the full Spring context.
2. Execute a sequence of operations demonstrating a concept.
3. Print debug output showing what happened.
4. Gracefully exit via `SpringApplication.exit()`.

This pattern eliminates the need for a separate test framework. The application IS the test.

### 24.2 Graceful Exit via SpringApplication.exit()

```kotlin
SpringApplication.exit(context, { 0 })
```

This calls `context.close()` and then calls `SpringApplication.exit()` which calls `System.exit()` with the specified exit code (0 = success). The lambda `{ 0 }` is a `ExitCodeGenerator` — an alternative to implementing the interface.

### 24.3 The @SpringBootTest Convention

The reference repo also includes proper integration tests using `@SpringBootTest`:

```kotlin
@SpringBootTest
class SpringSoulsApplicationTests {
    @Test
    fun contextLoads() { }
}
```

**Convention discovered:** The `contextLoads()` test is the default Spring Boot integration test. It verifies that the application context starts without errors. `@SpringBootTest` starts the full application context with auto-configuration, making all production beans available for injection using `@Autowired`.

---

## 25. The Dependency Graph as a Game World

The most meta pattern in the codebase is the `BeanGraphService` in the spring-aria module, which builds the game world's cave system from Spring's dependency graph.

### 25.1 How It Works

```kotlin
@Service
class BeanGraphService(
    applicationContext: ConfigurableApplicationContext,
) {
    private val beanFactory = applicationContext.beanFactory
    private val beanNames = applicationContext.beanDefinitionNames.toSet()
    private val beanTypes = beanNames.associateWith { name ->
        try { applicationContext.getType(name) } catch (_: Exception) { null }
    }

    fun buildCaveLayout(seed: Long): List<BeanCave> {
        val dependencies = beanNames.associateWith { name ->
            try {
                beanFactory.getDependenciesForBean(name).filter { it in beanNames }
            } catch (_: Exception) { emptyList() }
        }

        val isUser = beanNames.associateWith { name ->
            beanTypes[name]?.packageName?.startsWith("com.glycin") == true
        }

        val depths = computeDepths(dependencies)
        return layoutCaves(dependencies, depths, isUser, seed)
    }
}
```

The algorithm:
1. **Read every bean definition** from the `ConfigurableApplicationContext`.
2. **Compute dependency relationships** using `beanFactory.getDependenciesForBean(name)`.
3. **Build a directed acyclic graph** (DAG) of bean dependencies.
4. **Compute depths** using DFS from root beans (beans that no other bean depends on).
5. **Layout caves** based on depth: beans at depth 0 become surface caves, depth 1 are middle caves, depth N are deep caves.
6. **Add SimplexNoise offsets** to make the cave layout organic.

### 25.2 The Conceptual Leap

What makes this remarkable is the conceptual mapping:

| Spring Concept | Game Concept |
|---|---|
| Bean definition | Cave |
| Dependency | Underground tunnel |
| Dependency depth | Cave layer (depth) |
| User-defined bean | Larger, more interesting cave |
| Spring infrastructure bean | Cave wall / terrain |
| Bean name | Cave name |
| Dependency graph | Cave system topology |

### 25.3 The Simple Hello Version

The spring-aria-hello module demonstrates this pattern simply:

```kotlin
@Component
class SurfaceCave

@Component
class MiddleCave(val surfaceCave: SurfaceCave)

@Component
class DeepCave(val middleCave: MiddleCave)

@Component
class DungeonCave(val deepCave: DeepCave, val surfaceCave: SurfaceCave)
```

The `CommandLineRunner` then analyzes this dependency graph:

```kotlin
@Bean
fun graphRunner() = CommandLineRunner {
    val dependencies = gameBeans.associateWith { name ->
        beanFactory.getDependenciesForBean(name).filter { it in gameBeans }
    }
    // Build ASCII map...
    println("Level 0 (Depth): [surfaceCave]")
    println("   |  (tunnels to)")
    println("Level 1 (Depth): [middleCave]")
    println("   |  (tunnels to)")
    println("Level 2 (Depth): [deepCave]")
    println("   |  (tunnels to)")
    println("Level 3 (Depth): [dungeonCave]")
}
```

**Convention discovered:** The `beanFactory.getDependenciesForBean(name)` method returns the list of bean names that the specified bean depends on. This is Spring's internal representation of the dependency graph. By reading this programmatically, you can introspect the entire wiring topology of the application — beans, their dependencies, and their relative depths.

---

## 26. Conclusion: What We Discovered

### 26.1 Spring Is a Framework of Conventions

The conventions documented in this codebase are not accidental. They follow a consistent philosophy:

1. **Declarative over imperative**: Annotate methods with `@Scheduled`, `@PreAuthorize`, `@Transactional`, `@WithSound` rather than writing boilerplate loops, checks, or try/finally blocks.

2. **Extensible through the same mechanisms the framework uses**: Custom annotations, `BeanPostProcessor`, `Trigger`, `HealthIndicator`, and `AbstractPlatformTransactionManager` — these are the same extension points that Spring's own features use.

3. **Configuration is code**: YAML files serve as level editors. Property placeholders resolve at runtime. SpEL expressions compute frame rates dynamically.

4. **The IoC container is a runtime**: Beans can be registered based on game outcomes, destroyed based on player actions, and introspected to generate game worlds.

5. **AOP is a game mechanic**: Authorization, transaction management, sound effects, and metrics are all implemented as cross-cutting concerns through the same AOP infrastructure. The game treats these not as infrastructure but as gameplay.

### 26.2 The Spectrum of Convention Depth

We can organize the conventions by their "depth" in the Spring framework:

**Level 1 — Configuration conventions:**
- `@SpringBootApplication` combines `@Configuration`, `@EnableAutoConfiguration`, and `@ComponentScan`.
- `application.properties` and `application.yaml` as configuration sources.
- Profile-specific configuration files (`application-{profile}.yaml`).
- Property placeholder resolution (`${property}`) and SpEL (`#{expr}`).

**Level 2 — Bean management conventions:**
- Constructor injection as the standard for dependency injection.
- `@Component`, `@Service`, `@Repository`, `@Controller` as stereotype annotations.
- `@Configuration` + `@Bean` for explicit bean definitions.
- `@Lazy` for circular dependency resolution.
- `@Value` for configuration injection.

**Level 3 — Lifecycle conventions:**
- `BeanPostProcessor` for intercepting bean initialization.
- `BeanDefinitionRegistryPostProcessor` for programmatic bean registration.
- `CommandLineRunner` and `ApplicationRunner` for post-initialization logic.
- `@PostConstruct` and `@PreDestroy` for lifecycle callbacks.

**Level 4 — Feature-specific conventions:**
- `@EnableScheduling` + `@Scheduled` for task scheduling.
- `@EnableMethodSecurity` + `@PreAuthorize` for method-level security.
- `@EnableTransactionManagement` + `@Transactional` for declarative transactions.
- `@EventListener` for event-driven communication.
- Micrometer `MeterRegistry` for metrics.
- Actuator `HealthIndicator` for health checks.

**Level 5 — Extensibility conventions:**
- Custom annotations processed by custom `BeanPostProcessor`s.
- `Trigger` interface for custom scheduling strategies.
- `AbstractPlatformTransactionManager` for custom transaction semantics.
- `AbstractAuthenticationToken` for custom security principals.
- `AutoConfiguration.imports` for library auto-configuration.
- `ProxyFactory` for programmatic AOP.

### 26.3 The Educational Value

This codebase is extraordinary pedagogical material because:

1. **Every Spring convention is demonstrated in a visible, tangible way.** `@Transactional` in a web app is invisible — you just see data being saved. `@Transactional` in the survivor game visibly rolls back the player's position with console output. The abstraction is made concrete.

2. **Game mechanics map directly to enterprise concepts.** The "cost" of learning Spring is reduced because the concepts are contextualized in a domain everyone understands: games.

3. **Edge cases and boundaries are explored.** You don't just see "happy path" Spring usage. You see beans registered based on Pong outcomes, beans destroyed by shooting them, health indicators used as a real-time HUD feed, and a custom 7-field cron trigger.

4. **The progression is natural.** The hello modules demonstrate one concept each in isolation. The reference-repo modules combine them into complex, working games. You can learn each convention on its own before seeing how they compose.

### 26.4 Final Thoughts

The title of this document promised "unearthing" Spring semantics, and that is exactly what we have done. We have dug through the layers of abstraction — from `@SpringBootApplication` to `AbstractPlatformTransactionManager`, from `application.properties` to custom `AutoConfiguration.imports`, from `@Scheduled` to `MillisCronTrigger` — and revealed the conventions that make Spring Boot work.

The game codebase proves something important: Spring is not just for enterprise applications. The conventions of dependency injection, aspect-oriented programming, declarative transactions, and annotation-driven behavior are general-purpose programming patterns that work in any domain. The framework's extensibility means you can adapt it to any problem, including one as far from enterprise Java as 3D game rendering with LWJGL and OpenGL.

The next time you annotate a method with `@Transactional`, remember the survivor game rolling back a player's missed beat. The next time you write a `HealthIndicator`, remember the boss HP bar rendered from its output. The next time you configure `@EnableScheduling`, remember the snake game loop driven by `@Scheduled(fixedDelayString = "${game.settings.tick-rate}")`.

Spring's conventions are not arbitrary. They are the result of decades of refinement, and this codebase demonstrates that they are powerful enough to build not just enterprise applications, but entire worlds.
