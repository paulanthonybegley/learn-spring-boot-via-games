package com.example.pong

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory
import org.springframework.beans.factory.support.BeanDefinitionRegistry
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor
import org.springframework.beans.factory.support.GenericBeanDefinition
import org.springframework.boot.CommandLineRunner
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.stereotype.Component
import kotlin.random.Random

private val logger = LoggerFactory.getLogger(PongBeanRegistrar::class.java)

interface CoolService {
    fun getMessage(): String
}

class WinnerService : CoolService {
    override fun getMessage() = "Congratulations! You won the game, so WinnerService was dynamically registered!"
}

class LoserService : CoolService {
    override fun getMessage() = "Too bad! You lost the game, so LoserService was dynamically registered!"
}

@Configuration
@Import(PongBeanRegistrar::class)
class PongBeanConfiguration

class PongBeanRegistrar : BeanDefinitionRegistryPostProcessor {
    override fun postProcessBeanDefinitionRegistry(registry: BeanDefinitionRegistry) {
        println("\n==================================================")
        println("PONG HELLO: Simulating a quick game to register beans...")
        val playerWon = Random.nextBoolean()
        
        val targetClass = if (playerWon) {
            println(">>> Game result: PLAYER WINS! <<<")
            println("Registering WinnerService bean programmatically...")
            WinnerService::class.java
        } else {
            println(">>> Game result: AI WINS! <<<")
            println("Registering LoserService bean programmatically...")
            LoserService::class.java
        }

        val definition = GenericBeanDefinition().apply {
            beanClass = targetClass
        }
        registry.registerBeanDefinition("dynamicCoolService", definition)
        println("==================================================\n")
    }

    override fun postProcessBeanFactory(beanFactory: ConfigurableListableBeanFactory) {}
}

@SpringBootApplication
class SpringPongHelloApplication {
    @Bean
    fun runner(coolService: CoolService) = CommandLineRunner {
        println("\n--- CommandLineRunner Execution ---")
        println("Fetched CoolService bean from ApplicationContext:")
        println("Service Message: ${coolService.getMessage()}")
        println("-----------------------------------\n")
    }
}

fun main(args: Array<String>) {
    runApplication<SpringPongHelloApplication>(*args)
}
