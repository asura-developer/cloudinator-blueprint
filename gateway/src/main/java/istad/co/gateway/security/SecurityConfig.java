package istad.co.gateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.client.oidc.web.server.logout.OidcClientInitiatedServerLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.server.DefaultServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.RedirectServerAuthenticationFailureHandler;
import org.springframework.security.web.server.authentication.RedirectServerAuthenticationSuccessHandler;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            ReactiveClientRegistrationRepository repository) {

        http
                .authorizeExchange(exchange -> exchange
                        // Allow public access to OAuth2 callback, login, and error pages
                        .pathMatchers(
                                "/",
                                "/index",
                                "/resources/**",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/login/**",
                                "/oauth2/**",
                                "/error/**",
                                "/logout/**",
                                "/en/**",
                                "/auth/**"
                        ).permitAll()
                        // Require authentication for all other requests
                        .anyExchange().authenticated()
                );

        http
                .oauth2Login(oAuth2LoginSpec -> {
                    // Success: redirect to home page
                    oAuth2LoginSpec.authenticationSuccessHandler(
                            new RedirectServerAuthenticationSuccessHandler("/")
                    );
                    // Failure: redirect to error page with better message
                    oAuth2LoginSpec.authenticationFailureHandler(
                            new RedirectServerAuthenticationFailureHandler("/error?auth=failed")
                    );
                    // Enable PKCE for security
                    oAuth2LoginSpec.authorizationRequestResolver(pkceResolver(repository));
                })
                .oauth2Client(oAuth2ClientSpec -> {
                    // This enables TokenRelay filter to work properly
                })
                .oauth2ResourceServer(oauth2 -> oauth2
                        // Enable JWT Bearer token authentication for API clients (like Postman)
                        .jwt(jwt -> jwt
                                .jwkSetUri("http://localhost:8080/oauth2/jwks")
                        )
                )
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(ServerHttpSecurity.CorsSpec::disable)
                .logout(logoutSpec -> logoutSpec
                        .logoutSuccessHandler(oidcLogoutSuccessHandler(repository))
                );

        return http.build();
    }

    /**
     * Configures PKCE (Proof Key for Code Exchange) for enhanced security
     */
    private ServerOAuth2AuthorizationRequestResolver pkceResolver(
            ReactiveClientRegistrationRepository repository) {
        var resolver = new DefaultServerOAuth2AuthorizationRequestResolver(repository);
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        return resolver;
    }

    /**
     * Configures OIDC logout to properly logout from the authorization server
     */
    private ServerLogoutSuccessHandler oidcLogoutSuccessHandler(
            ReactiveClientRegistrationRepository repository) {

        OidcClientInitiatedServerLogoutSuccessHandler logoutSuccessHandler =
                new OidcClientInitiatedServerLogoutSuccessHandler(repository);

        // Set the post-logout redirect URI (where user goes after logout)
        logoutSuccessHandler.setPostLogoutRedirectUri("{baseUrl}/login?logout=true");

        return logoutSuccessHandler;
    }
}