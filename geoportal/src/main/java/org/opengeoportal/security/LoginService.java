package org.opengeoportal.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface LoginService {

	  LoginStatus getStatus();

	  LoginStatus login(String username, String password, HttpServletRequest request, HttpServletResponse response);

	LoginStatus logoutResponse();
	}