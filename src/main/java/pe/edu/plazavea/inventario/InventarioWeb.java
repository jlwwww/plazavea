package pe.edu.plazavea.inventario;

import java.security.Principal;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/inventario")
class InventarioWeb {
    private final Inventario inventario;

    private final Reposiciones reposiciones;

    InventarioWeb(Inventario inventario, Reposiciones reposiciones) {
        this.inventario = inventario;
        this.reposiciones = reposiciones;
    }

    @GetMapping("/{id}")
    String ficha(@PathVariable int id, Model model) {
        model.addAttribute("p", inventario.ficha(id));
        model.addAttribute("id",id);
        model.addAttribute("operacion",UUID.randomUUID());
        model.addAttribute("abierta",reposiciones.abierta(id));
        model.addAttribute("movimientos",inventario.movimientos(id));
        return "inventario";
    }

    @GetMapping("/alertas")
    String alertas(Model model) {
        model.addAttribute("alertas",inventario.alertas());
        return "alertas";
    }

    @PostMapping("/{id}/movimientos")
    String registrar(@PathVariable int id, @RequestParam Inventario.Tipo tipo, @RequestParam int cantidad,
            @RequestParam String motivo, @RequestParam UUID operacion, Principal principal, RedirectAttributes flash) {
        try {
            inventario.registrar(id,tipo,cantidad,motivo,operacion,principal.getName());
            flash.addFlashAttribute("mensaje","Movimiento registrado.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error",ex.getMessage());
        }
        return "redirect:/inventario/" + id;
    }

    @PostMapping("/{id}/minimo")
    String minimo(@PathVariable int id, @RequestParam int minimo, RedirectAttributes flash) {
        try {
            inventario.configurarMinimo(id,minimo);
            flash.addFlashAttribute("mensaje","Stock mínimo actualizado.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error",ex.getMessage());
        }
        return "redirect:/inventario/" + id;
    }
}
