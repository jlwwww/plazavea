package pe.edu.plazavea.inventario;

import java.security.Principal;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/inventario")
class ReposicionesWeb {
    private final Reposiciones reposiciones;

    ReposicionesWeb(Reposiciones reposiciones) { this.reposiciones = reposiciones; }

    @GetMapping("/reposiciones")
    String listar(Model model) {
        model.addAttribute("solicitudes",reposiciones.listar());
        return "reposiciones";
    }

    @GetMapping("/reposiciones/{id}")
    String detalle(@PathVariable int id, Model model) {
        var solicitud = reposiciones.detalle(id);
        model.addAttribute("s",solicitud);
        model.addAttribute("historial",reposiciones.historial(id));
        model.addAttribute("siguientes",Reposiciones.Estado.valueOf((String) solicitud.get("estado")).siguientes());
        return "reposicion";
    }

    @PostMapping("/{producto}/reposiciones")
    String registrar(@PathVariable int producto, @RequestParam int cantidad, @RequestParam(defaultValue="") String observaciones,
            @RequestParam UUID operacion, Principal principal, RedirectAttributes flash) {
        try {
            var resultado = reposiciones.registrar(producto,cantidad,observaciones,operacion,principal.getName());
            flash.addFlashAttribute("mensaje",resultado.nueva() ? "Solicitud registrada." : "Ya existe una solicitud. Revisa su seguimiento.");
            return "redirect:/inventario/reposiciones/" + resultado.id();
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error",ex.getMessage());
            return "redirect:/inventario/" + producto;
        }
    }

    @PostMapping("/reposiciones/{id}/estado")
    String cambiar(@PathVariable int id, @RequestParam Reposiciones.Estado anterior, @RequestParam Reposiciones.Estado destino,
            Principal principal, RedirectAttributes flash) {
        try {
            reposiciones.cambiar(id,anterior,destino,principal.getName());
            flash.addFlashAttribute("mensaje","Estado actualizado.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error",ex.getMessage());
        }
        return "redirect:/inventario/reposiciones/" + id;
    }
}
