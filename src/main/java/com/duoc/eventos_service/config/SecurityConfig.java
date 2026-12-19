package com.duoc.eventos_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authorize -> authorize
                // Permitimos TODO temporalmente para no tener problemas de 401 en Postman
                .anyRequest().permitAll() 
            )
            .csrf(csrf -> csrf.disable())
            // Desactivamos la validación de JWT temporalmente
            .oauth2ResourceServer(oauth2 -> oauth2.disable()); 
            
        return http.build();
    }
}