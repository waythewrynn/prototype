package com.enageo.sgpf.web;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.Utilisateur;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.repository.UtilisateurRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class HomeController {

    private final RoleContext roleContext;
    private final UtilisateurRepository userRepo;

    public HomeController(RoleContext roleContext, UtilisateurRepository userRepo) {
        this.roleContext = roleContext;
        this.userRepo = userRepo;
    }

    @GetMapping("/")
    public String home() {
        if (roleContext.hasAtLeast(RoleUtilisateur.DIRECTEUR)) {
            return "redirect:/dashboard";
        }
        if (roleContext.hasAtLeast(RoleUtilisateur.CHEF_GROUPE)) {
            return "redirect:/attachements";
        }
        return "redirect:/projets";
    }

    @PostMapping("/switch-role")
    public String switchRole(@RequestParam RoleUtilisateur role,
                             HttpServletRequest request,
                             RedirectAttributes ra) {
        Utilisateur u = userRepo.findByRole(role).orElse(null);
        roleContext.setActiveRole(role);
        if (u != null) {
            roleContext.setActiveUsername(u.getUsername());
            roleContext.setActiveNomComplet(u.getNomComplet());
        } else {
            roleContext.setActiveUsername(role.name().toLowerCase());
            roleContext.setActiveNomComplet(role.getLabel());
        }
        ra.addFlashAttribute("successMsg", "Profil actif basculé vers : " + roleContext.getActiveNomComplet());
        String referer = request.getHeader("Referer");
        return "redirect:" + (referer != null && !referer.contains("/switch-role") ? referer : "/");
    }
}
