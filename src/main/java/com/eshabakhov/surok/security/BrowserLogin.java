/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.UserAccountAuthenticated;
import com.eshabakhov.surok.user.WebSessions;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

/**
 * Exchange a browser cookie for the domain actor for this request.
 *
 * @since 0.0.1
 */
final class BrowserLogin extends OncePerRequestFilter implements AuthenticationEntryPoint,
    AuthenticationSuccessHandler, LogoutHandler {

    /** Browser cookie name. */
    private static final String COOKIE = "SUROK_SESSION";

    /** Local navigation awaiting authentication. */
    private static final String DESTINATION = "surok.login.destination";

    /** Browser sessions. */
    private final WebSessions sessions;

    /** Domain actors. */
    private final DatabaseUserDetailsService accounts;

    /** Require HTTPS for the login cookie. */
    private final boolean secure;

    BrowserLogin(
        final DSLContext database, final ServerProperties server,
        final DatabaseUserDetailsService accounts
    ) {
        this(
            new WebSessions(database, server.getServlet().getSession().getTimeout()),
            accounts, Boolean.TRUE.equals(server.getServlet().getSession().getCookie().getSecure())
        );
    }

    private BrowserLogin(
        final WebSessions sessions, final DatabaseUserDetailsService accounts, final boolean secure
    ) {
        this.sessions = sessions;
        this.accounts = accounts;
        this.secure = secure;
    }

    @Override
    public void commence(
        final HttpServletRequest request, final HttpServletResponse response,
        final AuthenticationException exception
    ) throws IOException, ServletException {
        final String path = request.getRequestURI();
        if ("GET".equals(request.getMethod()) && path.startsWith("/")
            && !path.startsWith("//") && path.indexOf('\\') < 0) {
            final String query = request.getQueryString();
            String target = path;
            if (query != null) {
                target = String.format("%s?%s", path, query);
            }
            request.getSession().setAttribute(BrowserLogin.DESTINATION, target);
        }
        new LoginUrlAuthenticationEntryPoint("/users/login").commence(request, response, exception);
    }

    @Override
    public void onAuthenticationSuccess(
        final HttpServletRequest request, final HttpServletResponse response,
        final Authentication auth
    ) throws IOException {
        response.addCookie(
            this.cookie(
                request, this.sessions.open(
                    ((UserAccountAuthenticated) auth.getPrincipal()).uid(),
                    BrowserLogin.token(request),
                    auth instanceof UsernamePasswordAuthenticationToken
                )
            )
        );
        String target = String.format("%s/schools", request.getContextPath());
        final HttpSession session = request.getSession(false);
        if (session != null) {
            final String saved = (String) session.getAttribute(BrowserLogin.DESTINATION);
            if (saved != null) {
                target = saved;
                session.removeAttribute(BrowserLogin.DESTINATION);
            }
        }
        response.sendRedirect(target);
    }

    @Override
    public void logout(
        final HttpServletRequest request, final HttpServletResponse response,
        final Authentication auth
    ) {
        final String token = BrowserLogin.token(request);
        if (!token.isEmpty()) {
            this.sessions.close(token);
            response.addCookie(this.cookie(request, ""));
        }
    }

    @Override
    public void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response,
        final FilterChain chain
    ) throws IOException, ServletException {
        final String token = BrowserLogin.token(request);
        if (!token.isEmpty() && SecurityContextHolder.getContext().getAuthentication() == null) {
            final Long user = this.sessions.resume(token);
            if (user == null) {
                response.addCookie(this.cookie(request, ""));
            } else {
                final SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated(
                        this.accounts.account(user), null, List.of()
                    )
                );
                SecurityContextHolder.setContext(context);
            }
        }
        chain.doFilter(request, response);
    }

    private Cookie cookie(final HttpServletRequest request, final String value) {
        final Cookie cookie = new Cookie(BrowserLogin.COOKIE, value);
        cookie.setHttpOnly(true);
        cookie.setSecure(this.secure || request.isSecure());
        cookie.setAttribute("SameSite", "Lax");
        String path = request.getContextPath();
        if (path.isEmpty()) {
            path = "/";
        }
        cookie.setPath(path);
        if (value.isEmpty()) {
            cookie.setMaxAge(0);
        }
        return cookie;
    }

    private static String token(final HttpServletRequest request) {
        final Cookie cookie = WebUtils.getCookie(request, BrowserLogin.COOKIE);
        String value = "";
        if (cookie != null) {
            value = cookie.getValue();
        }
        return value;
    }
}
