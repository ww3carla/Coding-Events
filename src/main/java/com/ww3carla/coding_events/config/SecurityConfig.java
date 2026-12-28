package com.ww3carla.coding_events.config;

import com.ww3carla.coding_events.repository.UserRepository;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.data.repository.query.SecurityEvaluationContextExtension;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authConfig -> {
                    // public
                    authConfig.requestMatchers("/", "/login", "/login-error", "/register", "/error", "/css/**").permitAll();
                    authConfig.requestMatchers(HttpMethod.POST, "/createUser").permitAll();

                    // Rules match the path, not only GET, so the form and its submit are protected together.
                    authConfig.requestMatchers("/events/create", "/events/delete", "/events/add-tag").hasAnyAuthority("DEVELOPER", "ADMIN");
                    authConfig.requestMatchers("/users", "/users/*").hasAnyAuthority("DEVELOPER", "ADMIN");
                    authConfig.requestMatchers("/categories/create", "/tags/create").hasAuthority("ADMIN");
                    authConfig.requestMatchers("/roles", "/roles/*").hasAuthority("ADMIN");
                    authConfig.requestMatchers(HttpMethod.GET, "/events", "/events/", "/events/detail", "/categories", "/tags").hasAnyAuthority("USER", "DEVELOPER", "ADMIN");

                    // A new route stays closed until it gets its own rule above.
                    authConfig.anyRequest().denyAll();
                })
                .formLogin(login -> {
                    login.loginPage("/login");
                    login.defaultSuccessUrl("/");
                    login.failureUrl("/login-error");
                })

                .logout(logout -> {
                    logout.logoutUrl("/logout"); //nu pot cu AntRequestMatcher pt ca am alta versiune de spring 4.0.0
                    logout.logoutSuccessUrl("/");
                    logout.deleteCookies("JSESSIONID");
                    logout.invalidateHttpSession(true);
                });
        return http.build();
    }

    @Bean
    UserDetailsService myUserDetailsService(UserRepository userRepository) {
        return new MyUserDetailsService(userRepository);
    }

    @Bean
    BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityEvaluationContextExtension securityEvaluationContextExtension() {
        return new SecurityEvaluationContextExtension();
    }

    @Bean
    ApplicationListener<AuthenticationSuccessEvent> successEvent() {
        return event -> {
            System.out.println("Success Login " + event.getAuthentication().getClass().getSimpleName() + " - " + event.getAuthentication().getName());
        };
    }

    @Bean
    ApplicationListener<AuthenticationFailureBadCredentialsEvent> failureEvent() {
        return event -> {
            System.err.println("Bad Credentials Login " + event.getAuthentication().getClass().getSimpleName() + " - " + event.getAuthentication().getName());
        };
    }
}
