package com.research.tasktracker.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final UserDetailsService userDetailsService;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            UserDetailsService userDetailsService,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.userDetailsService = userDetailsService;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/h2-console/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/projects").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/projects/import").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/projects/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/owner").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/archive").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/unarchive").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/soft-delete").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/projects/*/restore").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/tasks/*/restore").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/tasks/*/comments/*/restore").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/projects/*/sla-policies").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/projects/*/sla-policies/check").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/projects/*/sla-policies/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/projects/*/sla-policies/*").hasRole("ADMIN")
                        .requestMatchers("/api/sla-policies/**").hasRole("ADMIN")
                        .requestMatchers("/api/webhooks/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/sprints/*").hasRole("ADMIN")
                        .requestMatchers("/api/users/**").hasRole("ADMIN")
                        .requestMatchers("/api/audit-logs/**").hasRole("ADMIN")
                        .requestMatchers("/api/notifications/emails", "/api/notifications/overdue-check").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/notifications").hasRole("ADMIN")
                        .requestMatchers("/api/notifications/**").hasAnyRole("ADMIN", "MEMBER")
                        .requestMatchers("/api/portfolio/**").hasAnyRole("ADMIN", "MEMBER")
                        .requestMatchers("/api/projects/**", "/api/sprints/**", "/api/labels/**", "/api/tasks", "/api/tasks/**").hasAnyRole("ADMIN", "MEMBER")
                        .anyRequest().authenticated()
                )
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
