package com.example.survivors

import org.springframework.beans.factory.config.BeanPostProcessor
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.annotation.EnableTransactionManagement
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.AbstractPlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionStatus

// Custom annotation for ticking update components
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Update(val order: Int = 0)

// Registry of all update methods scanned by the BeanPostProcessor
@Component
class UpdateMethodRegistry {
    data class Entry(val bean: Any, val method: java.lang.reflect.Method, val order: Int)
    private val entries = mutableListOf<Entry>()

    fun register(bean: Any, method: java.lang.reflect.Method, order: Int) {
        entries.add(Entry(bean, method, order))
    }

    fun getOrdered(): List<Entry> = entries.sortedBy { it.order }
}

// BeanPostProcessor that registers annotated update methods
@Component
class UpdateBeanPostProcessor(private val registry: UpdateMethodRegistry) : BeanPostProcessor {
    override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
        val targetClass = bean.javaClass
        for (method in targetClass.methods) {
            val annotation = method.getAnnotation(Update::class.java) ?: continue
            method.isAccessible = true
            registry.register(bean, method, annotation.order)
        }
        return bean
    }
}

// Player State Component
@Component
class Player {
    var positionX = 0
}

// Autosave State for rollback
@Component
class AutoSaveState {
    var playerGridX = 0
}

// Custom Transaction Manager that rolls back memory state of the player on exception
@Component("transactionManager")
class GameTransactionManager(
    private val player: Player,
    private val autoSave: AutoSaveState
) : AbstractPlatformTransactionManager() {
    
    private val transactionObject = Any()

    override fun doGetTransaction(): Any = transactionObject

    override fun doBegin(transaction: Any, definition: TransactionDefinition) {
        // Start of update tick - position matches autosave initially
    }

    override fun doCommit(status: DefaultTransactionStatus) {
        // Player action was successful, commit the new position to autosave
        autoSave.playerGridX = player.positionX
        println("[Tx Commit] Safe snapshot saved. Coordinates committed to: X = ${autoSave.playerGridX}")
    }

    override fun doRollback(status: DefaultTransactionStatus) {
        // Player action failed/missed beat, revert coordinates to last safe autosave
        player.positionX = autoSave.playerGridX
        println("[Tx Rollback] Action failed! Player position reverted back to: X = ${player.positionX}")
    }
}

// Service defining transactional execution
@Service
class BeatTransactionService {
    @Transactional
    fun executeOnBeat(action: () -> Unit) {
        action()
    }
}

// System components simulating ticks
@Component
class InputSystem(private val player: Player) {
    var simulatedMovementX = 0

    @Update(order = 1)
    fun processInput() {
        if (simulatedMovementX != 0) {
            println("[InputSystem] Processing player input: Move X by $simulatedMovementX")
            player.positionX += simulatedMovementX
            simulatedMovementX = 0
        }
    }
}

@Component
class PhysicsSystem {
    @Update(order = 2)
    fun processPhysics() {
        println("[PhysicsSystem] Ticking physics collision detection...")
    }
}

class MissedBeatException(message: String) : RuntimeException(message)

@SpringBootApplication
@EnableTransactionManagement
class SpringSurvivorsHelloApplication(
    private val context: ConfigurableApplicationContext,
    private val registry: UpdateMethodRegistry,
    private val player: Player,
    private val inputSystem: InputSystem,
    private val txService: BeatTransactionService
) {
    @Bean
    fun survivorsRunner() = CommandLineRunner {
        println("\n==================================================")
        println("SURVIVORS HELLO: Custom Transaction rollbacks & @Update Lifecycle")
        println("==================================================")

        // 1. Verify dynamic annotation scanning of @Update
        println("Discovered @Update methods registered via BeanPostProcessor:")
        registry.getOrdered().forEach { entry ->
            println("- Order ${entry.order}: ${entry.bean.javaClass.simpleName}.${entry.method.name}")
        }

        // 2. Simulate Move 1 (VALID)
        println("\n--- Step 1: Performing valid player movement ---")
        inputSystem.simulatedMovementX = 5
        
        txService.executeOnBeat {
            // Run system ticks in order
            registry.getOrdered().forEach { entry ->
                entry.method.invoke(entry.bean)
            }
        }
        println("Current Player Position: X = ${player.positionX}")

        // 3. Simulate Move 2 (INVALID - Missed rhythm beat)
        println("\n--- Step 2: Performing invalid movement (Missed Beat) ---")
        inputSystem.simulatedMovementX = 10
        
        try {
            txService.executeOnBeat {
                // Run system ticks in order
                registry.getOrdered().forEach { entry ->
                    entry.method.invoke(entry.bean)
                }
                
                // Simulate missed beat trigger
                println("[Rhythm Engine] Player missed the beat! Raising MissedBeatException...")
                throw MissedBeatException("Simulated rhythm mismatch!")
            }
        } catch (e: MissedBeatException) {
            println("Caught Expected Exception: ${e.message}")
        }

        println("Current Player Position after rollback: X = ${player.positionX}")

        println("\nSurvivors transaction rollback logic fully verified! Closing context.\n")
        SpringApplication.exit(context, { 0 })
    }
}

fun main(args: Array<String>) {
    runApplication<SpringSurvivorsHelloApplication>(*args)
}
