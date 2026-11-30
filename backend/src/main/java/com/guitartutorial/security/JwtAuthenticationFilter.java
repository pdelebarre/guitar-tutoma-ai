package com.guitartutorial.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Authenticates a request from either an {@code Authorization: Bearer} header (native
 * clients) or the auth cookie (web app).
 * <p>
 * CSRF: a cookie is sent by the browser automatically, so for state-changing methods the
 * cookie is only honoured when the request also carries {@code X-Requested-With}. Browsers
 * do not let another site add that header without a CORS preflight, which we reject.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String CSRF_HEADER = "X-Requested-With";

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    private final JwtTokenProvider jwtTokenProvider;
    private final AuthCookies authCookies;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, AuthCookies authCookies) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.authCookies = authCookies;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = bearerToken(request);
        if (token == null) {
            token = authCookies.read(request);
            if (token != null && !SAFE_METHODS.contains(request.getMethod())
                    && !StringUtils.hasText(request.getHeader(CSRF_HEADER))) {
                log.debug("Ignoring auth cookie on {} {} without {} header",
                        request.getMethod(), request.getRequestURI(), CSRF_HEADER);
                token = null;
            }
        }

        if (StringUtils.hasText(token)) {
            Long userId = jwtTokenProvider.getUserIdFromToken(token);
            if (userId != null) {
                var authentication = new UsernamePasswordAuthenticationToken(userId, null, List.of());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }

        filterChain.doFilter(request, response);
    }

    private static String bearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
