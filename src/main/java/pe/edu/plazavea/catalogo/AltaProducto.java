package pe.edu.plazavea.catalogo;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record AltaProducto(
    @NotBlank @Size(max=30) String sku,
    @Size(max=20) String barras,
    @NotBlank @Size(max=100) String nombre,
    @NotNull Integer categoria,
    @Size(max=255) String descripcion,
    @NotNull @DecimalMin("0") @Digits(integer=8, fraction=2) BigDecimal precio,
    @Size(max=60) String ubicacion
) {
    public AltaProducto {
        barras = barras == null ? "" : barras.strip();
        descripcion = descripcion == null ? "" : descripcion.strip();
        ubicacion = ubicacion == null ? "" : ubicacion.strip();
    }
}
