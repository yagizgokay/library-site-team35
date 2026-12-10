package com.team35.library.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Gives every page, error pages included, what the shared top bar needs (LIB-73): the signed-in
 * user name, whether the user is a librarian, so only the links of that role are shown (UR-08),
 * and the current path, to mark the current page.
 */
@ControllerAdvice
public class LayoutModelAdvice {

    @ModelAttribute
    public void addLayout(HttpServletRequest request, Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean signedIn = auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
        model.addAttribute("navUser", signedIn ? auth.getName() : null);
        model.addAttribute("navLibrarian", signedIn && auth.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_LIBRARIAN".equals(authority.getAuthority())));
        model.addAttribute("navPath", request.getRequestURI().substring(request.getContextPath().length()));
    }
}
