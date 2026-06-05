package com.example.souls

import org.springframework.boot.CommandLineRunner
import org.springframework.boot.SpringApplication
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import java.util.concurrent.ConcurrentHashMap

// Custom Player Authentication Token
class PlayerAuthentication(
    private val playerName: String,
    private val playerAuthorities: MutableSet<GrantedAuthority> = ConcurrentHashMap.newKeySet()
) : AbstractAuthenticationToken(playerAuthorities) {
    init {
        isAuthenticated = true
    }
    override fun getCredentials(): Any? = null
    override fun getPrincipal(): String = playerName
    override fun getAuthorities(): MutableCollection<out GrantedAuthority> = playerAuthorities

    fun grant(authority: String) {
        playerAuthorities.add(SimpleGrantedAuthority(authority))
    }
}

@Configuration
@EnableMethodSecurity
class SecurityConfig {
    @Bean
    fun playerAuthentication(): PlayerAuthentication {
        // Mode inheritable so context is shared across threads if needed
        SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL)
        val auth = PlayerAuthentication("Alex")
        SecurityContextHolder.getContext().authentication = auth
        return auth
    }
}

@Service
class DoorService {
    @PreAuthorize("hasAuthority('SLAYER')")
    fun traverseWhiteFogWall(): String {
        return "SUCCESS: The white fog wall dissolves! You walk into the Boss Arena."
    }

    @PreAuthorize("hasAuthority('KEY_GOLDEN')")
    fun openGoldenDoor(): String {
        return "SUCCESS: The heavy golden door creaks open with the Golden Key."
    }
}

@SpringBootApplication
class SpringSoulsHelloApplication(
    private val context: ConfigurableApplicationContext,
    private val doorService: DoorService,
    private val playerAuth: PlayerAuthentication
) {
    @Bean
    fun soulsRunner() = CommandLineRunner {
        println("\n==================================================")
        println("SOULS HELLO: Method-Level Authorization with Spring Security")
        println("==================================================")
        
        println("Player name: ${playerAuth.name}")
        println("Initial Authorities: ${playerAuth.authorities}")

        // 1. Try to cross the fog wall without permission
        println("\n[Action] Alex tries to traverse the White Fog Wall...")
        try {
            doorService.traverseWhiteFogWall()
        } catch (e: AccessDeniedException) {
            println(">>> ACCESS DENIED: A dark barrier blocks you. You lack 'SLAYER' authority. <<<")
        }

        // 2. Grant authority and try again
        println("\n[Action] Alex slays the Gargoyle! Granting 'SLAYER' authority...")
        playerAuth.grant("SLAYER")
        println("Player Authorities now: ${playerAuth.authorities.map { it.authority }}")
        
        println("[Action] Alex tries to traverse the White Fog Wall again...")
        val result1 = doorService.traverseWhiteFogWall()
        println(result1)

        // 3. Try to open golden door
        println("\n[Action] Alex tries to open the Golden Door...")
        try {
            doorService.openGoldenDoor()
        } catch (e: AccessDeniedException) {
            println(">>> ACCESS DENIED: The lock is shut tight. You lack 'KEY_GOLDEN' authority. <<<")
        }

        // 4. Grant authority and try again
        println("\n[Action] Alex finds the Golden Key chest! Granting 'KEY_GOLDEN' authority...")
        playerAuth.grant("KEY_GOLDEN")
        println("Player Authorities now: ${playerAuth.authorities.map { it.authority }}")
        
        println("[Action] Alex tries to open the Golden Door again...")
        val result2 = doorService.openGoldenDoor()
        println(result2)

        println("\nAll security checks successfully demonstrated! Closing context.\n")
        SpringApplication.exit(context, { 0 })
    }
}

fun main(args: Array<String>) {
    runApplication<SpringSoulsHelloApplication>(*args)
}
