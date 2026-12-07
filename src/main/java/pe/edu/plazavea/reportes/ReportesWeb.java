package pe.edu.plazavea.reportes;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
class ReportesWeb {
    private final Reportes reportes;
    ReportesWeb(Reportes reportes) { this.reportes = reportes; }

    @GetMapping("/reportes")
    String ver(@RequestParam(required=false) Reportes.Tipo tipo, @RequestParam(required=false) String desde,
            @RequestParam(required=false) String hasta, HttpServletRequest request, Model model) {
        var permitidos = Arrays.stream(Reportes.Tipo.values())
            .filter(t -> request.isUserInRole("ADMIN") || request.isUserInRole(t.rol)).toList();
        if (permitidos.isEmpty() || (tipo != null && !permitidos.contains(tipo))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        boolean inicial = tipo == null && desde == null && hasta == null;
        if (tipo == null) tipo = permitidos.get(0);
        if (inicial) {
            LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
            desde = hoy.withDayOfMonth(1).toString();
            hasta = hoy.toString();
        }
        model.addAttribute("tipos",permitidos);
        model.addAttribute("tipo",tipo);
        model.addAttribute("desde",desde);
        model.addAttribute("hasta",hasta);
        if (desde == null || hasta == null || desde.isBlank() || hasta.isBlank()) {
            model.addAttribute("error","Completa las dos fechas del período.");
            return "reportes";
        }
        try {
            LocalDate inicio = LocalDate.parse(desde);
            LocalDate fin = LocalDate.parse(hasta);
            if (inicio.isAfter(fin) || inicio.getYear()<1000 || fin.getYear()>9999) {
                model.addAttribute("error","Revisa el período. La fecha inicial debe ser igual o anterior a la final y ambas deben tener cuatro dígitos de año.");
            } else {
                model.addAttribute("filas",reportes.generar(tipo,inicio,fin));
            }
        } catch (DateTimeParseException ex) {
            model.addAttribute("error","Ingresa fechas válidas para generar el reporte.");
        }
        return "reportes";
    }
}
