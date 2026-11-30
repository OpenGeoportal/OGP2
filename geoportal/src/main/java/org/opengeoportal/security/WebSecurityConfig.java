package org.opengeoportal.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.ldap.DefaultSpringSecurityContextSource;
import org.springframework.security.ldap.authentication.BindAuthenticator;
import org.springframework.security.ldap.authentication.LdapAuthenticationProvider;
import org.springframework.security.ldap.search.FilterBasedLdapUserSearch;
import org.springframework.security.ldap.userdetails.UserDetailsContextMapper;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
public class WebSecurityConfig {

    @Value("${login.method:}")
    String loginMethod;

    @Value("${login.in_memory.user:}")
    String inMemoryUser;

    @Value("${login.in_memory.password:}")
    String inMemoryPass;

    @Value("${login.ldap.usersearchbase:}")
    String userSearchBase;

    @Value("${login.ldap.usersearchfilter:(uid={0})}")
    String userSearchFilter;

    @Value("${login.ldap.url:}")
    String ldapUrl;

    /**
     * Builds the authentication manager for the configured login method ({@code in_memory} or
     * {@code ldap}). {@link FormLoginService} authenticates with it directly.
     */
    @Bean
    public AuthenticationManager authenticationManager(
            @Qualifier("ogpUserDetailsContextMapper") UserDetailsContextMapper userDetailsContextMapper) {
        if (loginMethod.isBlank()) {
            throw new IllegalStateException("login.method must be set");
        }
        String method = loginMethod.trim();
        if (method.equalsIgnoreCase("in_memory")) {
            if (inMemoryUser.isBlank() || inMemoryPass.isBlank()) {
                throw new IllegalStateException("username and password must be set for InMemory Authentication");
            }
            InMemoryUserDetailsManager users = new InMemoryUserDetailsManager(
                    User.withUsername(inMemoryUser).password("{noop}" + inMemoryPass).authorities("ROLE_USER").build());
            return new ProviderManager(new DaoAuthenticationProvider(users));
        }
        if (method.equalsIgnoreCase("ldap")) {
            if (ldapUrl.isBlank()) {
                throw new IllegalStateException("login.ldap.url is required to use ldap authentication");
            }
            DefaultSpringSecurityContextSource contextSource = new DefaultSpringSecurityContextSource(ldapUrl);
            contextSource.afterPropertiesSet();
            BindAuthenticator authenticator = new BindAuthenticator(contextSource);
            authenticator.setUserSearch(new FilterBasedLdapUserSearch("", userSearchFilter, contextSource));
            LdapAuthenticationProvider provider = new LdapAuthenticationProvider(authenticator);
            provider.setUserDetailsContextMapper(userDetailsContextMapper);
            return new ProviderManager(provider);
        }
        throw new IllegalStateException("Unknown login.method: " + loginMethod);
    }

    /** Where {@link FormLoginService} saves the logged-in user so later requests in the session see it. */
    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Lets {@code hasPermission(...)} in method security annotations use {@link LayerPermissionEvaluator}. */
    @Bean
    static MethodSecurityExpressionHandler methodSecurityExpressionHandler(LayerPermissionEvaluator layerPermissionEvaluator) {
        DefaultMethodSecurityExpressionHandler handler = new DefaultMethodSecurityExpressionHandler();
        handler.setPermissionEvaluator(layerPermissionEvaluator);
        return handler;
    }

    @Bean
    public WebSecurityCustomizer staticResourcesBypassSecurity() {
        return web -> web.ignoring().requestMatchers("/javascript/**", "/css/**", "/media/**");
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository securityContextRepository)
            throws Exception {
        http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.ALWAYS))
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/restricted/**").authenticated()
                        .anyRequest().permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessUrl("/logoutResponse"))
                .cors(Customizer.withDefaults());
        return http.build();
    }
}
