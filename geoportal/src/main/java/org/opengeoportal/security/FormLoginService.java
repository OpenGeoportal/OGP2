package org.opengeoportal.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service("formLoginService")
public class FormLoginService implements LoginService {
	final Logger logger = LoggerFactory.getLogger(this.getClass());

    final
    AuthenticationManager authenticationManager;

    final SecurityContextRepository securityContextRepository;

    @Autowired
    public FormLoginService(AuthenticationManager authenticationManager,
                            SecurityContextRepository securityContextRepository) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    public LoginStatus getStatus() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        logger.debug(auth.getName());
        logger.debug(auth.getAuthorities().iterator().next().toString());
        logger.debug(Boolean.toString(auth.isAuthenticated()));
        if (auth != null && !auth.getName().equals("anonymousUser") && auth.isAuthenticated()) {
            return new LoginStatus(true, auth.getName(), auth.getAuthorities());
        } else {
            return new LoginStatus(false, null, auth.getAuthorities());
        }
    }

    public LoginStatus login(String username, String password, HttpServletRequest request, HttpServletResponse response) {
        UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(username, password);
        
        logger.debug("Attempting login.");
        Authentication auth = null;
        try {
            auth = authenticationManager.authenticate(token);
            logger.debug("Login succeeded!");
        } catch (BadCredentialsException e){
        	logger.error(e.getMessage());
        	Collection<? extends GrantedAuthority> authorities = new ArrayList<GrantedAuthority>();
            LoginStatus errorStatus =  new LoginStatus(false, null, authorities);
            errorStatus.setMessage(e.getMessage());
            return errorStatus;
        }
        try{
            // A new session id at login (session fixation protection): an id an attacker planted
            // before login must not end up authenticated. The session keeps its contents.
            if (request.getSession(false) != null) {
                request.changeSessionId();
            }
            // Save the login to the session explicitly; Spring Security no longer does it automatically.
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);
            Collection<? extends GrantedAuthority> authorities = null;
            if (auth.getAuthorities().isEmpty()){
            	authorities = new ArrayList<GrantedAuthority>();
            } else {
            	authorities = auth.getAuthorities();
            }
            return new LoginStatus(auth.isAuthenticated(), auth.getName(), authorities);
        } catch (Exception e) {
        	logger.error(e.getMessage());
        	Collection<? extends GrantedAuthority> authorities = new ArrayList<GrantedAuthority>();
            LoginStatus errorStatus =  new LoginStatus(false, null, authorities);
            errorStatus.setMessage(e.getMessage());
            return errorStatus;
        }
    }

	@Override
	public LoginStatus logoutResponse() {     
		logger.debug("Logout succeeded!");

        List<GrantedAuthority> authorities = new ArrayList<GrantedAuthority>();
        return new LoginStatus(false, null, authorities);
        
	}
}
