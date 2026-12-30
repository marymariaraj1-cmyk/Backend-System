package com.billing.interceptor;

import com.billing.config.GroupContext;
import com.billing.config.SessionConfig;
import com.billing.config.SessionUser;
import com.billing.dao.ClientMasterDao;
import com.billing.dto.ApiResponse;
import com.billing.entity.ClientMaster;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * Re-reads the authenticated user's GROUP_ID from CLIENT_MASTER on every API
 * request (R1), so a mapping changed by the administrator takes effect without
 * forcing the user to log in again.
 *
 * <p>A USER with no group (0 / null) is blocked with the R9 message. The admin
 * account is exempt because it is not a CLIENT_MASTER row. {@code /api/auth/me}
 * is allowed through even when unassigned, so the SPA can render the
 * "not assigned" screen after a page reload.</p>
 */
@Component
public class GroupAccessInterceptor implements HandlerInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(GroupAccessInterceptor.class);
    private static final String ME_PATH = "/api/auth/me";

    private final ClientMasterDao clientMasterDao;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GroupAccessInterceptor(ClientMasterDao clientMasterDao) {
        this.clientMasterDao = clientMasterDao;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        SessionUser user = SessionConfig.getSessionUser();
        if (user == null || !"ROLE_USER".equals(user.getRole())) {
            return true;
        }

        ClientMaster client = clientMasterDao.findByUsername(user.getClientUsername());
        Long groupId = client != null ? client.getGroupId() : null;
        boolean assigned = groupId != null && groupId > 0L;

        if (assigned) {
            if (!groupId.equals(user.getGroupId())) {
                logger.info("preHandle: refreshing groupId for username={} from {} to {}",
                        user.getClientUsername(), user.getGroupId(), groupId);
                SessionConfig.refreshGroupId(groupId);
            }
            return true;
        }

        SessionConfig.refreshGroupId(0L);

        if (ME_PATH.equals(request.getRequestURI())) {
            return true;
        }

        logger.warn("preHandle: blocking unassigned user username={} on {}", user.getClientUsername(),
                request.getRequestURI());
        writeForbidden(response);
        return false;
    }

    private void writeForbidden(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(GroupContext.UNASSIGNED_MESSAGE));
    }
}
