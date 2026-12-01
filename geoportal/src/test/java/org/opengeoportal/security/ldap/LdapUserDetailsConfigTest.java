package org.opengeoportal.security.ldap;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ldap.core.DirContextAdapter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.ldap.userdetails.UserDetailsContextMapper;

class LdapUserDetailsConfigTest {

	private static UserDetails mapUser(String admins, String username) {
		LdapUserDetailsConfig config = new LdapUserDetailsConfig();
		config.admins = admins;
		UserDetailsContextMapper mapper = config.userDetailsContextMapper();
		DirContextAdapter ctx = new DirContextAdapter("uid=" + username + ",ou=people,dc=example,dc=edu");
		return mapper.mapUserFromContext(ctx, username, List.of());
	}

	private static List<String> roleNames(UserDetails user) {
		return user.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList();
	}

	@Test
	void listedUserGetsAdminRoleRegardlessOfCaseAndSpacing() {
		UserDetails user = mapUser(" alice , BOB ", "bob");
		assertThat(roleNames(user)).containsExactly("ROLE_ADMIN", "ROLE_USER");
	}

	@Test
	void unlistedUserGetsOnlyUserRole() {
		UserDetails user = mapUser("alice", "carol");
		assertThat(roleNames(user)).containsExactly("ROLE_USER");
	}

	@Test
	void noAdminsConfiguredMeansNobodyIsAdmin() {
		assertThat(roleNames(mapUser("", "alice"))).containsExactly("ROLE_USER");
		assertThat(LdapUserDetailsConfig.parseAdminNames(null)).isEmpty();
		assertThat(LdapUserDetailsConfig.parseAdminNames(",, ,")).isEmpty();
	}

	@Test
	void parsesCommaSeparatedNames() {
		assertThat(LdapUserDetailsConfig.parseAdminNames("a, B,c")).isEqualTo(Set.of("a", "b", "c"));
	}
}
