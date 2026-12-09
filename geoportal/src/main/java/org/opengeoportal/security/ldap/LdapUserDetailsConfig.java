package org.opengeoportal.security.ldap;

import java.util.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.ldap.userdetails.LdapUserDetailsMapper;
import org.springframework.security.ldap.userdetails.UserDetailsContextMapper;

@Configuration
public class LdapUserDetailsConfig {
	/** Comma-separated usernames that get ROLE_ADMIN in addition to ROLE_USER. */
	@Value("${login.ldap.admins:}")
	String admins;

	@Bean("ogpUserDetailsContextMapper")
	public UserDetailsContextMapper userDetailsContextMapper() {
		Set<String> adminNames = parseAdminNames(admins);

		return new LdapUserDetailsMapper() {
			@Override
			public UserDetails mapUserFromContext( DirContextOperations ctx, String username, Collection<? extends GrantedAuthority> authority ){

				UserDetails originalUser = super.mapUserFromContext( ctx, username, authority );

				Set<GrantedAuthority> authorities = new HashSet<GrantedAuthority>();
				authorities.add(new SimpleGrantedAuthority("ROLE_USER"));

				if (adminNames.contains(originalUser.getUsername().toLowerCase(Locale.ROOT))){
					authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
				}

				// create a new user with applied authorities
				return new User(originalUser.getUsername(), "password", authorities);
			}
		};
	}

	static Set<String> parseAdminNames(String commaSeparated) {
		Set<String> names = new HashSet<>();
		if (commaSeparated == null) {
			return names;
		}
		for (String name : commaSeparated.split(",")) {
			String trimmed = name.trim().toLowerCase(Locale.ROOT);
			if (!trimmed.isEmpty()) {
				names.add(trimmed);
			}
		}
		return names;
	}

}
