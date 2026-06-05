package com.example.aria

import org.springframework.boot.CommandLineRunner
import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.stereotype.Component

// Define our "caves" with Autowired constructor dependency relationships
@Component
class SurfaceCave

@Component
class MiddleCave(val surfaceCave: SurfaceCave)

@Component
class DeepCave(val middleCave: MiddleCave)

@Component
class DungeonCave(val deepCave: DeepCave, val surfaceCave: SurfaceCave)

@SpringBootApplication
class SpringAriaHelloApplication(
    private val context: ConfigurableApplicationContext
) {
    @Bean
    fun graphRunner() = CommandLineRunner {
        println("\n==================================================")
        println("ARIA HELLO: Mapping Spring Beans to Cave Dependency Graph")
        println("==================================================")

        val beanFactory = context.beanFactory
        val beanNames = context.beanDefinitionNames.toSet()

        // Filter beans belonging to our game package
        val gameBeans = beanNames.filter { name ->
            try {
                val type = context.getType(name)
                type?.packageName?.startsWith("com.example.aria") == true
            } catch (_: Exception) {
                false
            }
        }

        println("Found ${gameBeans.size} game caves in the application context.")
        println("Building dependency tunnels...")

        // Build connection map and compute depths
        val dependencies = gameBeans.associateWith { name ->
            try {
                beanFactory.getDependenciesForBean(name).filter { it in gameBeans }
            } catch (_: Exception) {
                emptyList()
            }
        }

        // Print details of each cave and its tunnel connections
        println("\n--- Cave Dependency Analysis ---")
        dependencies.forEach { (cave, tunnels) ->
            if (tunnels.isEmpty()) {
                println("Cave '$cave' is a surface entry point (no dependency tunnels required).")
            } else {
                println("Cave '$cave' tunnels down to connect to: $tunnels")
            }
        }

        // Generate ASCII map based on dependency hierarchy (depth)
        val depths = mutableMapOf<String, Int>()
        fun dfs(name: String, currentDepth: Int) {
            if ((depths[name] ?: -1) >= currentDepth) return
            depths[name] = currentDepth
            for (dep in dependencies[name] ?: emptyList()) {
                dfs(dep, currentDepth + 1)
            }
        }

        // Run DFS from entry points (caves not depended upon by others)
        val allDeps = dependencies.values.flatten().toSet()
        val entryPoints = gameBeans.filter { it !in allDeps }
        for (entry in entryPoints) {
            dfs(entry, 0)
        }

        // Fallback for isolated components
        for (name in gameBeans) {
            depths.putIfAbsent(name, 0)
        }

        println("\n--- Visualizing the Cave World Graph (Grouped by Depth) ---")
        val maxDepth = depths.values.maxOrNull() ?: 0
        for (d in 0..maxDepth) {
            val levelCaves = depths.filterValues { it == d }.keys
            val indent = "   ".repeat(d)
            println("${indent}Level $d (Depth): $levelCaves")
            if (d < maxDepth) {
                println("${indent}  |  (tunnels to)")
            }
        }

        println("\nDependency graph generated successfully! Closing context.\n")
        SpringApplication.exit(context, { 0 })
    }
}

fun main(args: Array<String>) {
    runApplication<SpringAriaHelloApplication>(*args)
}
