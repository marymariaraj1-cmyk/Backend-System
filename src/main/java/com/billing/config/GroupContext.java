package com.billing.config;

/**
 * Single entry point for the request-scoped data scope (R1/R9).
 *
 * <p>Controllers resolve the group here once and pass it into the service/DAO
 * layer as an explicit {@code groupId} parameter. DAOs never read the session
 * directly, so the same statement can be tested or reused with another group.</p>
 *
 * <p>The group is re-read from CLIENT_MASTER on every request by
 * {@link com.billing.interceptor.GroupAccessInterceptor}; this class only exposes
 * the value that was just validated for the current session.</p>
 */
public final class GroupContext {

    public static final String UNASSIGNED_MESSAGE =
            "Your account is not assigned to a group. Please contact the administrator.";

    private GroupContext() {
    }

    /** Current group, or {@code null} for the admin account / an unassigned user. */
    public static Long getGroupId() {
        SessionUser user = SessionConfig.getSessionUser();
        return user != null ? user.getGroupId() : null;
    }

    /**
     * Group for a data operation. Throws when the user has no group; the
     * interceptor normally rejects the request earlier with a 403.
     */
    public static Long requireGroupId() {
        Long groupId = getGroupId();
        if (groupId == null || groupId <= 0L) {
            throw new IllegalStateException(UNASSIGNED_MESSAGE);
        }
        return groupId;
    }

    public static Long getClientId() {
        SessionUser user = SessionConfig.getSessionUser();
        return user != null ? user.getClientId() : null;
    }

    public static String getUsername() {
        SessionUser user = SessionConfig.getSessionUser();
        return user != null ? user.getClientUsername() : null;
    }

    public static String getRole() {
        SessionUser user = SessionConfig.getSessionUser();
        return user != null ? user.getRole() : null;
    }

    public static boolean isAdmin() {
        return "ROLE_ADMIN".equals(getRole());
    }

    public static boolean isUser() {
        return "ROLE_USER".equals(getRole());
    }
}
