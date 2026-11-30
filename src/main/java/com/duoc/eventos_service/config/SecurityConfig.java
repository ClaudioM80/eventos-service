package com.duoc.eventos_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.Collections;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity // <-- IMPORTANTE: Esto habilita el uso de @PreAuthorize en tus controladores
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authorize -> authorize
                .anyRequest().authenticated() // Todo requiere autenticación
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(customJwtConverter())) // <-- Aquí conectamos nuestro conversor
            )
            .csrf(csrf -> csrf.disable()); // Deshabilitado para APIs REST
        return http.build();
    }

    // ====================================================================
    // ESTE ES EL MÉTODO QUE LEE TU CLAIM DE AZURE Y LO CONVIERTE EN ROL
    // ====================================================================
    public Converter<Jwt, AbstractAuthenticationToken> customJwtConverter() {
        return jwt -> {
            // 1. Extraemos el valor de tu claim personalizado
            String role = jwt.getClaimAsString("extension_consultaRole");
            
            Collection<GrantedAuthority> authorities = Collections.emptyList();
            
            // 2. Si el claim no está vacío, lo convertimos en un Rol de Spring
            if (role != null && !role.isEmpty()) {
                // Spring Security por convención requiere el prefijo "ROLE_"
                authorities = Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role));
            }
            
            // 3. Retornamos el token enriquecido con el rol
            return new JwtAuthenticationToken(jwt, authorities);
        };
    }
}