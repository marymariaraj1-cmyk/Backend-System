package com.billing.controller;

import com.billing.config.SessionConfig;
import com.billing.config.SessionUser;
import com.billing.dto.ApiResponse;
import com.billing.dto.AuthRequest;
import com.billing.entity.ClientMaster;
import com.billing.service.ClientMasterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);
    private static final String INVALID_CREDENTIALS = "Invalid username or password";
    private static final String LOGIN_UNAVAILABLE = "Unable to sign in right now. Please try again.";

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();
    private final ClientMasterService clientMasterService;

    @Autowired
    public AuthController(AuthenticationManager authenticationManager, ClientMasterService clientMasterService) {
        this.authenticationManager = authenticationManager;
        this.clientMasterService = clientMasterService;
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, Object>>> login(@RequestBody AuthRequest request,
                                                                  HttpServletRequest httpRequest,
                                                                  HttpServletResponse httpResponse) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);

            String role = authentication.getAuthorities().stream()
                    .findFirst()
                    .map(authority -> authority.getAuthority())
                    .orElse("");

            SessionUser sessionUser;
            if ("ROLE_ADMIN".equals(role)) {
                sessionUser = new SessionUser(null, null, "admin", "Administrator", role);
            } else {
                ClientMaster client = clientMasterService.getClientByUsername(request.getUsername());
                sessionUser = new SessionUser(client.getClientId(), client.getGroupId(),
                        client.getClientUsername(), client.getClientShopName(), role);
            }
            SessionConfig.setSessionUser(sessionUser.getClientId(), sessionUser.getGroupId(),
                    sessionUser.getClientUsername(), sessionUser.getShopName(), sessionUser.getRole());

            return ResponseEntity.ok(ApiResponse.success("Login successful", buildUserData(sessionUser)));
        } catch (BadCredentialsException e) {
            logger.warn("Login failed for '{}': bad credentials", request.getUsername());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error(INVALID_CREDENTIALS));
        } catch (AuthenticationException e) {
            logger.error("Login failed for '{}': authentication service error", request.getUsername(), e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(LOGIN_UNAVAILABLE));
        } catch (Exception e) {
            logger.error("Login failed for '{}': unexpected error", request.getUsername(), e);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(LOGIN_UNAVAILABLE));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null) {
            new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler()
                    .logout(httpRequest, httpResponse, authentication);
        }
        return ResponseEntity.ok(ApiResponse.success("Logged out successfully", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<Map<String, Object>>> me() {
        SessionUser user = SessionConfig.getSessionUser();
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Not authenticated"));
        }
        return ResponseEntity.ok(ApiResponse.success("OK", buildUserData(user)));
    }

    private Map<String, Object> buildUserData(SessionUser user) {
        Map<String, Object> data = new HashMap<>();
        data.put("clientId", user.getClientId());
        data.put("groupId", user.getGroupId());
        data.put("clientUsername", user.getClientUsername());
        data.put("shopName", user.getShopName());
        data.put("role", user.getRole());
        return data;
    }
}
