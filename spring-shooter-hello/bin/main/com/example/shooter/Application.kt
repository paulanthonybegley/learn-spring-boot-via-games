package com.example.shooter

import org.springframework.beans.factory.support.DefaultListableBeanFactory
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class SimpleEnemy(val name: String, val health: Int)

@Configuration
class EnemyConfig {
    @Bean
    fun gruntEnemy() = SimpleEnemy("Grunt Alien", 50)

    @Bean
    fun eliteEnemy() = SimpleEnemy("Elite Destroyer", 100)

    @Bean
    fun bossEnemy() = SimpleEnemy("Boss Overlord", 250)
}

@SpringBootApplication
class SpringShooterHelloApplication(
    private val context: ConfigurableApplicationContext
) {
    @Bean
    fun gameRunner() = CommandLineRunner {
        println("\n==================================================")
        println("SHOOTER HELLO: Destroying Bean Definitions on Hit")
        println("==================================================")

        val beanFactory = context.beanFactory as DefaultListableBeanFactory

        // Querying application context for enemy beans
        val getEnemies = {
            beanFactory.getBeanNamesForType(SimpleEnemy::class.java).toList()
        }

        var enemies = getEnemies()
        println("Currently loaded enemy beans in ApplicationContext: $enemies")

        for (enemyBeanName in enemies) {
            val enemy = beanFactory.getBean(enemyBeanName, SimpleEnemy::class.java)
            println("\n[Action] Player fires laser at $enemyBeanName (${enemy.name})!")
            println(">>> HIT! Dealing damage to ${enemy.name}...")
            
            // Programmatically destroy and remove the bean from the Spring context
            println("Destroying singleton instance and removing bean definition for '$enemyBeanName'...")
            beanFactory.destroySingleton(enemyBeanName)
            if (beanFactory.containsBeanDefinition(enemyBeanName)) {
                beanFactory.removeBeanDefinition(enemyBeanName)
            }
            
            println("Bean '$enemyBeanName' is now completely removed from context.")
            println("Current enemy beans remaining: ${getEnemies()}")
        }

        println("\nAll enemy beans have been shot and removed from the context!")
        println("Closing ApplicationContext and exiting game... Goodbye!\n")
        context.close()
    }
}

fun main(args: Array<String>) {
    runApplication<SpringShooterHelloApplication>(*args)
}
