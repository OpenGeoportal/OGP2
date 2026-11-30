package org.opengeoportal.controllers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.opengeoportal.security.LoginService;
import org.opengeoportal.security.LoginStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class LoginController {
	final
	LoginService loginService;
	final Logger logger = LoggerFactory.getLogger(this.getClass());

	@Autowired
	public LoginController(@Qualifier("formLoginService") LoginService loginService) {
		this.loginService = loginService;
	}

	@RequestMapping(value="loginStatus", method=RequestMethod.GET, produces="application/json")
	@ResponseBody public LoginStatus getStatus() {
		logger.debug("Login status checked");
		return loginService.getStatus();
	}

	@RequestMapping(value="login", method=RequestMethod.POST, produces="application/json")
	@ResponseBody public LoginStatus login(@RequestParam("username") String username,
                         @RequestParam("password") String password,
                         HttpServletRequest request, HttpServletResponse response) {
		logger.debug("Login attempted");

		return loginService.login(username, password, request, response);
	}
	
	@RequestMapping(value="logoutResponse", method=RequestMethod.GET, produces="application/json")
	@ResponseBody public LoginStatus logout() {
		
		logger.info("Logout attempted");

		return loginService.logoutResponse();
	}
}
