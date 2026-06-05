package com.example.snake

import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import kotlin.math.sign
import kotlin.random.Random

data class Vec2(val x: Int, val y: Int)

@Component
class SnakeGameLoop(
    private val context: ConfigurableApplicationContext
) {
    private var snakeHead = Vec2(0, 0)
    private var food = Vec2(2, 2)
    private var score = 0
    private var tickCount = 0

    @Scheduled(fixedDelayString = "\${game.settings.tick-rate}")
    fun tick() {
        tickCount++
        println("--- Snake Game Loop: Tick $tickCount ---")
        println("Snake Position: (${snakeHead.x}, ${snakeHead.y}) | Food Position: (${food.x}, ${food.y}) | Score: $score")

        if (snakeHead == food) {
            score++
            println(">>> YUM! Snake ate food! New Score: $score <<<")
            // Spawning new food
            food = Vec2(Random.nextInt(0, 5), Random.nextInt(0, 5))
            println("New food spawned at: (${food.x}, ${food.y})")
        } else {
            // Move head towards food
            val dx = (food.x - snakeHead.x).sign
            val dy = (food.y - snakeHead.y).sign
            snakeHead = if (dx != 0) {
                Vec2(snakeHead.x + dx, snakeHead.y)
            } else {
                Vec2(snakeHead.x, snakeHead.y + dy)
            }
            println("Snake moved towards food. New head position: (${snakeHead.x}, ${snakeHead.y})")
        }

        // Graceful exit after first score to let automated tests/builds finish
        if (score >= 1 || tickCount >= 10) {
            println("Snake game target reached (Score: $score, Ticks: $tickCount). Exiting context gracefully...\n")
            SpringApplication.exit(context, { 0 })
        }
    }
}

@SpringBootApplication
@EnableScheduling
class SpringSnakeHelloApplication

fun main(args: Array<String>) {
    runApplication<SpringSnakeHelloApplication>(*args)
}
