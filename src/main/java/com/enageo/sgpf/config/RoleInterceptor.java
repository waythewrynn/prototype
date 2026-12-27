package com.enageo.sgpf.config;

import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

@Component
public class RoleInterceptor implements HandlerInterceptor {

    private final RoleContext roleContext;

    public RoleInterceptor(RoleContext roleContext) {
        this.roleContext = roleContext;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response,
                           Object handler, ModelAndView modelAndView) {
        if (modelAndView != null && !modelAndView.getViewName().startsWith("redirect:")) {
            modelAndView.addObject("activeRole", roleContext.getActiveRole());
            modelAndView.addObject("activeUserNom", roleContext.getActiveNomComplet());
            modelAndView.addObject("activeUsername", roleContext.getActiveUsername());
            modelAndView.addObject("canSeePrices", roleContext.canSeePrices());
            modelAndView.addObject("isSuperIntendant", roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT));
            modelAndView.addObject("isChefGroupe", roleContext.hasAtLeast(RoleUtilisateur.CHEF_GROUPE));
            modelAndView.addObject("isDirecteur", roleContext.hasAtLeast(RoleUtilisateur.DIRECTEUR));
            modelAndView.addObject("allRoles", RoleUtilisateur.values());
            String ctx = request.getContextPath();
            String uri = request.getRequestURI();
            if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
                uri = uri.substring(ctx.length());
            }
            if (uri.isEmpty()) {
                uri = "/";
            }
            modelAndView.addObject("currentUri", uri);
        }
    }
}
