package pe.edu.plazavea.atencion;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/atencion")
class AtencionWeb {
    private final Casos casos;
    AtencionWeb(Casos casos) { this.casos = casos; }

    @GetMapping
    String buscar(@RequestParam(required=false) Integer codigo, Model model, HttpServletRequest request) {
        model.addAttribute("codigo",codigo);
        model.addAttribute("casos",casos.buscar(codigo));
        model.addAttribute("puedeCrear",request.isUserInRole("SERVICIO"));
        return "casos";
    }

    @GetMapping("/nuevo")
    String nuevo(Model model) {
        model.addAttribute("alta",new Casos.Alta(null,"","","",UUID.randomUUID()));
        return "nuevo-caso";
    }

    @PostMapping("/nuevo")
    String guardar(@Valid @ModelAttribute("alta") Casos.Alta alta, BindingResult errores, Principal usuario, Model model,
            RedirectAttributes flash) {
        if (errores.hasErrors()) return "nuevo-caso";
        try {
            int id = casos.registrar(alta,usuario.getName());
            flash.addFlashAttribute("mensaje","Caso registrado.");
            return "redirect:/atencion/" + id;
        } catch (DataAccessException ex) {
            model.addAttribute("error","No se pudo confirmar el registro. Reintenta con este formulario.");
            return "nuevo-caso";
        }
    }

    @GetMapping("/{id:[0-9]+}")
    String detalle(@PathVariable int id, Model model) {
        var ficha = casos.ficha(id);
        model.addAttribute("s",ficha.caso());
        model.addAttribute("historial",ficha.historial());
        model.addAttribute("opciones",ficha.opciones());
        model.addAttribute("operacion",UUID.randomUUID());
        return "caso";
    }

    @PostMapping("/{id}/seguimiento")
    String actualizar(@PathVariable int id, @RequestParam Casos.Estado anterior, @RequestParam Casos.Estado destino,
            @RequestParam(defaultValue="") String comentario, @RequestParam UUID operacion, Principal usuario, RedirectAttributes flash) {
        try {
            casos.actualizar(id,anterior,destino,comentario,operacion,usuario.getName());
            flash.addFlashAttribute("mensaje","Seguimiento guardado.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error",ex.getMessage());
            flash.addFlashAttribute("nota",comentario);
        }
        return "redirect:/atencion/" + id;
    }
}
