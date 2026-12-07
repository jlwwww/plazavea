package pe.edu.plazavea.catalogo;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/caja")
class CajaWeb {
    private final ConsultaCaja caja;
    private final CatalogoDao catalogo;

    CajaWeb(ConsultaCaja caja, CatalogoDao catalogo) {
        this.caja = caja;
        this.catalogo = catalogo;
    }

    @GetMapping
    String buscar(@RequestParam(required=false) String codigo, @RequestParam(required=false) String q, Model model) {
        if (codigo != null && !codigo.isBlank()) {
            var productos = caja.porCodigo(codigo.strip());
            if (productos.size() == 1) return "redirect:/caja/" + productos.get(0).get("id_producto");
            model.addAttribute("productos",productos);
            model.addAttribute("codigo",codigo);
        } else if (q != null && !q.isBlank()) {
            model.addAttribute("productos",catalogo.buscar(q.strip()));
            model.addAttribute("q",q);
        }
        return "caja";
    }

    @GetMapping("/{id}")
    String detalle(@PathVariable int id, Model model) {
        LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
        model.addAttribute("f",caja.verificar(id,hoy).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        model.addAttribute("fecha",hoy);
        return "caja";
    }
}
