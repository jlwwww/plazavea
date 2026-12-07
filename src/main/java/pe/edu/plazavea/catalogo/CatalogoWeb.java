package pe.edu.plazavea.catalogo;

import jakarta.validation.Valid;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class CatalogoWeb {
    private final CatalogoDao catalogo;
    private final Environment entorno;

    CatalogoWeb(CatalogoDao catalogo, Environment entorno) {
        this.catalogo = catalogo;
        this.entorno = entorno;
    }

    @ModelAttribute("puedeRegistrar")
    boolean puedeRegistrar(jakarta.servlet.http.HttpServletRequest request) {
        return request.isUserInRole("ADMIN") || request.isUserInRole("INVENTARIO");
    }

    @ModelAttribute("puedeConsultarCaja")
    boolean puedeConsultarCaja(jakarta.servlet.http.HttpServletRequest request) {
        return request.isUserInRole("CAJA") || request.isUserInRole("ADMIN");
    }

    @ModelAttribute("puedeConsultarCasos")
    boolean puedeConsultarCasos(jakarta.servlet.http.HttpServletRequest request) {
        return request.isUserInRole("SERVICIO") || request.isUserInRole("ADMIN");
    }

    @GetMapping("/")
    String buscar(@RequestParam(required=false) String q, Model model) {
        model.addAttribute("modoDemo", entorno.matchesProfiles("demo"));
        model.addAttribute("q", q);
        if (q != null && !q.isBlank()) model.addAttribute("productos", catalogo.buscar(q.strip()));
        return "catalogo";
    }

    @GetMapping("/productos/{id:[0-9]+}")
    String detalle(@PathVariable int id, Model model) {
        model.addAttribute("p", catalogo.detalle(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "detalle";
    }

    @GetMapping("/productos/nuevo")
    String nuevo(Model model) {
        model.addAttribute("alta", new AltaProducto("","","",null,"",null,""));
        return formulario(model);
    }

    @PostMapping("/productos/nuevo")
    String guardar(@Valid @ModelAttribute("alta") AltaProducto alta, BindingResult errores, Model model, RedirectAttributes redirect) {
        if (!errores.hasErrors()) {
            try {
                if (catalogo.insertar(alta) == 1) {
                    redirect.addFlashAttribute("mensaje","Producto registrado.");
                    redirect.addAttribute("q", alta.sku().strip());
                    return "redirect:/";
                }
                errores.rejectValue("categoria","invalida","Selecciona una categoría válida.");
            } catch (DuplicateKeyException ex) {
                errores.rejectValue("sku","duplicado","Ya existe un producto con este SKU.");
            }
        }
        return formulario(model);
    }

    private String formulario(Model model) {
        model.addAttribute("categorias", catalogo.categorias());
        return "alta";
    }
}
