package com.medibook.config;

import com.medibook.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibook.dto.Api.Problem;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.*;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.http.HttpMethod;
import java.util.*;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

@Configuration
@SecurityScheme(name="jwt", type=SecuritySchemeType.HTTP, scheme="bearer", bearerFormat="JWT")
public class SecurityConfig {
    @Bean BCryptPasswordEncoder encoder() { return new BCryptPasswordEncoder(); }

    @Bean AuthenticationManager manager(PatientDetailsService users, BCryptPasswordEncoder encoder) {
        var provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }

    @Bean SecurityFilterChain chain(HttpSecurity http, JwtService jwt, PatientDetailsService users,
                                    @Value("${frontend.url}") String origin, ObjectMapper json) throws Exception {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(origin));
        cors.setAllowedMethods(List.of("GET","POST","DELETE","OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization","Content-Type"));
        return http.csrf(c -> c.disable()).cors(c -> c.configurationSource(req -> cors))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.POST,"/api/auth/register","/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET,"/api/doctors","/api/doctors/*","/api/doctors/*/slots","/api/specialties",
                    "/swagger-ui/**","/swagger-ui.html","/v3/api-docs/**").permitAll()
                // DEBUT US14 : Dev 2 remplace ce bloc avec la gestion multi-roles US02/US21.
                .requestMatchers(HttpMethod.GET,"/api/auth/me").hasAnyRole("PATIENT","DOCTOR","ADMIN","SECRETARY")
                .requestMatchers("/api/secretary/**").hasRole("SECRETARY")
                // FIN US14
                .requestMatchers(HttpMethod.GET,"/api/appointments").hasRole("PATIENT")
                .requestMatchers("/api/doctor/**").hasRole("DOCTOR")
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().denyAll())
            .exceptionHandling(e -> e.authenticationEntryPoint((req,res,ex) -> {
                res.setStatus(401);
                res.setContentType("application/json");
                json.writeValue(res.getOutputStream(),new Problem(401,"Connexion requise.",Map.of()));
            }).accessDeniedHandler((req,res,ex) -> {
                res.setStatus(403);
                res.setContentType("application/json");
                json.writeValue(res.getOutputStream(),new Problem(403,"Accès refusé.",Map.of()));
            }))
            .addFilterBefore(new JwtAuthenticationFilter(jwt,users),UsernamePasswordAuthenticationFilter.class).build();
    }
}
