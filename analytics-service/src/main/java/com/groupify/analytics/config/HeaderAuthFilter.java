package com.groupify.analytics.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Profil "local" uniquement : reconstruit l'utilisateur à partir des en-têtes posés par le front
 * (user-header.interceptor.ts) et transmis tels quels par l'API Gateway. À ne JAMAIS activer en production.
 */
public class HeaderAuthFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String id = req.getHeader("X-User-Id");
        if (id != null && !id.isBlank()) {
            String roles = req.getHeader("X-User-Roles");
            List<GrantedAuthority> authorities = roles == null ? List.of()
                    : Arrays.stream(roles.split(",")).map(String::trim).filter(r -> !r.isEmpty())
                            .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r.toUpperCase())).toList();
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(id.trim(), null, authorities));
        }
        chain.doFilter(req, res);
    }
}
