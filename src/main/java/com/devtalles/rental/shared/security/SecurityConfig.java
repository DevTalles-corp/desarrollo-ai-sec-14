package com.devtalles.rental.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	private final KeycloakJwtAuthenticationConverter authenticationConverter;
	private final SecurityErrorHandler errorHandler;

	public SecurityConfig(
		KeycloakJwtAuthenticationConverter authenticationConverter,
		SecurityErrorHandler errorHandler
	) {
		this.authenticationConverter = authenticationConverter;
		this.errorHandler = errorHandler;
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
			.csrf(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(authorize -> authorize
				.requestMatchers(HttpMethod.GET, "/api/v1/equipment", "/api/v1/equipment/{id}")
				.hasAnyRole(Roles.ADMIN, Roles.CUSTOMER)
				.requestMatchers(HttpMethod.POST, "/api/v1/equipment", "/api/v1/rentals")
				.hasRole(Roles.ADMIN)
				.anyRequest().authenticated()
			)
			.oauth2ResourceServer(resourceServer -> resourceServer
				.authenticationEntryPoint(errorHandler)
				.accessDeniedHandler(errorHandler)
				.jwt(jwt -> jwt.jwtAuthenticationConverter(authenticationConverter))
			);

		return http.build();
	}
}
