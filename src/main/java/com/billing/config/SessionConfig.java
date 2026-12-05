package com.billing.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public class SessionConfig {

    public static final String SESSION_KEY = "SESSION_USER";

    public static void setSessionUser(Long clientId, Long groupId, String clientUsername, String shopName, String role) {
        HttpSession session = getCurrentSession();
        if (session != null) {
            session.setAttribute(SESSION_KEY, createSessionUser(clientId, groupId, clientUsername, shopName, role));
        }
    }

    public static SessionUser createSessionUser(Long clientId, Long groupId, String clientUsername, String shopName, String role) {
        return new SessionUser(clientId, groupId, clientUsername, shopName, role);
    }

    /**
     * Refreshes the group of the logged-in user after the mapping was re-read from
     * CLIENT_MASTER (see GroupAccessInterceptor). Keeps the session principal current
     * without forcing the user to log in again.
     */
    public static void refreshGroupId(Long groupId) {
        HttpSession session = getCurrentSession();
        if (session != null) {
            Object obj = session.getAttribute(SESSION_KEY);
            if (obj instanceof SessionUser) {
                SessionUser user = (SessionUser) obj;
                user.setGroupId(groupId);
                session.setAttribute(SESSION_KEY, user);
            }
        }
    }

    public static SessionUser getSessionUser() {
        HttpSession session = getCurrentSession();
        if (session != null) {
            Object obj = session.getAttribute(SESSION_KEY);
            if (obj instanceof SessionUser) {
                return (SessionUser) obj;
            }
        }
        return null;
    }

    public static Long getCurrentClientId() {
        SessionUser user = getSessionUser();
        return user != null ? user.getClientId() : null;
    }

    public static Long getCurrentGroupId() {
        SessionUser user = getSessionUser();
        return user != null ? user.getGroupId() : null;
    }

    public static String getCurrentClientUsername() {
        SessionUser user = getSessionUser();
        return user != null ? user.getClientUsername() : null;
    }

    public static String getCurrentShopName() {
        SessionUser user = getSessionUser();
        return user != null ? user.getShopName() : null;
    }

    public static String getCurrentRole() {
        SessionUser user = getSessionUser();
        return user != null ? user.getRole() : null;
    }

    public static boolean hasRole(String role) {
        String currentRole = getCurrentRole();
        return currentRole != null && !currentRole.isEmpty() && currentRole.equals(role);
    }

    public static boolean isAdmin() {
        return hasRole("ROLE_ADMIN");
    }

    public static boolean isUser() {
        return hasRole("ROLE_USER");
    }

    private static HttpSession getCurrentSession() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs != null) {
            HttpServletRequest request = attrs.getRequest();
            return request.getSession(false);
        }
        return null;
    }
}
