# Plaza Vea · Inventario y atención al cliente

Prototipo académico del Grupo 9. El primer módulo permite registrar productos, buscarlos por SKU, código de barras, nombre o categoría y consultar ubicación, stock y fecha de actualización.

## Ejecutar en Windows

Se requiere un JDK 17 o posterior y Maven 3.9. Desde la carpeta del proyecto, en PowerShell:

```powershell
$env:APP_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Clave inicial para admin' -AsSecureString)).Password
mvn spring-boot:run
```

Abre [el aplicativo local](http://localhost:8080) e ingresa con el usuario `admin` y la clave elegida. La clave se usa al crear la primera cuenta. Los siguientes inicios conservan su contraseña. Para una demostración local, los datos se guardan en H2 dentro de `datos/`.

## Modo de demostración para la sustentación

Con Java 17 o posterior, abre PowerShell en la carpeta de `inventario-0.7.0.jar` y ejecuta:

```powershell
$env:APP_DEMO_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Clave de demostración' -AsSecureString)).Password
java -jar .\inventario-0.7.0.jar --spring.profiles.active=demo
```

Elige una clave de al menos ocho caracteres para las cuatro cuentas de prueba. Abre [la demostración local](http://127.0.0.1:8081). Usa **Salir** antes de cambiar de cuenta. Si compilas desde el código fuente, puedes generar el JAR con `mvn package`; queda dentro de `target`.

| Usuario | Recorrido para mostrar |
| --- | --- |
| `inventario` | Busca `DEMO-ARROZ` y abre **Gestionar inventario**. Tiene 12 unidades y un mínimo de 5. Registra una salida de 7, comprueba la alerta y pide 10 unidades desde la ficha. Avanza la solicitud hasta **Atendida** y registra la entrada de 10 para mostrar el cierre de la alerta. |
| `caja` | En **Consultar precio en caja**, ingresa `0000000000024` o `DEMO-CAFE`. Verás la descripción, el precio regular de S/ 12.90 y la oferta vigente de S/ 9.50. |
| `servicio` | En **Atención al cliente**, abre el reclamo ficticio precargado o registra uno nuevo. Añade una observación, cambia el estado y muestra el historial con el responsable de cada actualización. |
| `admin` | Abre **Reportes** y revisa los datos generados en la sesión. Para llenar el reporte de consultas atendidas, registra y resuelve una consulta con `servicio`. |

La demostración escucha solo en el equipo local y usa una base H2 en memoria. Cada vez que detienes el aplicativo con **Ctrl+C** y lo vuelves a iniciar en este modo, recuperas los datos de ejemplo y se pierden los cambios de la sesión de prueba. El catálogo habitual y MySQL conservan sus propios datos. Para el modo habitual, ejecuta el JAR sin `--spring.profiles.active=demo` y usa la configuración habitual.

## Usar MySQL

Crea una base vacía llamada `plazavea` en MySQL 8 y asigna al usuario del aplicativo permisos para crear tablas y referencias, leer, insertar y actualizar datos en esa base. Antes de iniciar el aplicativo en la misma terminal, define:

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/plazavea'
$env:DB_USER = 'plazavea_app'
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Clave de MySQL' -AsSecureString)).Password
```

Spring ejecuta el esquema al iniciar. Cada base nueva requiere la clave inicial de administrador.

## Alcance funcional

El prototipo cubre el catálogo, el inventario, la reposición, la consulta en caja, la atención al cliente y los reportes.

| Requisitos | Flujo | Estado |
| --- | --- | --- |
| RF-01 | Registrar un producto con SKU único | Implementado para administración e inventario |
| RF-02 y RF-03 | Buscar, seleccionar un producto y consultar existencias | Implementado para usuarios internos |
| RF-04 y RF-05 | Registrar entradas, salidas y ajustes, evaluar el stock mínimo | Implementado para administración e inventario |
| RF-06 | Solicitar y seguir una reposición | Implementado para administración e inventario |
| RF-07 | Validar precios y promociones vigentes en caja | Implementado para caja y administración |
| RF-08 y RF-09 | Registrar consultas, solicitudes y reclamos y consultar su seguimiento | Implementado para atención al cliente, con supervisión de administración |
| RF-10 | Generar reportes de inventario, reposición y atención | Implementado con filtros por período y permisos por rol |

Las vistas usan Thymeleaf, los controladores usan Spring MVC y el catálogo accede a la base mediante un DAO con JDBC. Spring Security aplica los permisos en el servidor. Se inicializan los roles ADMIN, INVENTARIO, CAJA y SERVICIO y una única cuenta administradora. El canal de consulta para clientes externos queda pendiente de definición.

El alta crea la ficha del producto. Si todavía no hay un registro de inventario, el detalle indica «Disponibilidad sin confirmar». Una existencia registrada de cero se muestra como «0 unidades». Las cinco categorías iniciales son datos de demostración.

## Movimientos y alertas

Desde la ficha de un producto, abre **Gestionar inventario**. Una entrada suma unidades y una salida las descuenta si hay existencias suficientes. Para conciliar un conteo físico, selecciona **Ajuste** e ingresa el total contado, que puede ser cero. Cada movimiento guarda el motivo, el usuario, la fecha y los saldos anterior y resultante.

Después del primer movimiento puedes configurar el mínimo en esa misma pantalla. Al guardar el mínimo o registrar un movimiento, el aplicativo abre una alerta si el saldo es igual o inferior al umbral. Los cambios posteriores actualizan la alerta abierta. Cuando el saldo supera el umbral, pasa a atendida. El catálogo incluye el enlace **Alertas de stock mínimo** para revisar los productos que requieren atención.

## Solicitudes de reposición

Desde la alerta o la ficha de inventario, ingresa las unidades solicitadas y, si corresponde, una observación. El producto debe estar agotado o tener un saldo igual o inferior a su mínimo. Si ya tiene una solicitud abierta, la ficha enlaza al pedido existente.

En **Solicitudes de reposición** puedes consultar el código, el producto, el estado y el historial de cada pedido. La solicitud comienza pendiente, pasa a **En proceso** y termina **Atendida**. También puede cancelarse desde cualquiera de los dos estados abiertos. Cada cambio conserva el usuario y la fecha. Registra las unidades efectivamente recibidas mediante una entrada de inventario (RF-04).

## Consulta en caja

Desde el catálogo, selecciona **Consultar precio en caja**. Escanea el código de barras con un lector que envíe Enter o escribe el SKU. Si hay varias coincidencias, elige el producto por su nombre y SKU. También puedes buscarlo manualmente.

La ficha muestra la descripción, el precio registrado y las promociones activas en la fecha de Perú. La vigencia incluye el primer y el último día. El precio aplicable es el registrado cuando no hay promociones, o el promocional cuando las ofertas vigentes coinciden en el importe. Las ofertas no se acumulan. Si indican importes diferentes, el promocional supera al registrado o el producto tiene una revisión pendiente, caja muestra la incidencia y deja el precio por verificar.

Los datos para esta consulta se cargan en la base: cada fila de `promocion` vincula un producto con una descripción, un precio promocional y fechas de inicio y fin. Una fila en `revision_precio` identifica el producto y el motivo de revisión. La consulta de caja es de solo lectura.

## Atención al cliente

Con el rol SERVICIO, abre **Atención al cliente → Registrar caso**. Selecciona consulta, solicitud o reclamo y describe lo ocurrido. El nombre y el contacto del cliente son opcionales. Al guardar, el sistema asigna un código, registra la fecha y el usuario y abre el historial en estado **Registrada**.

SERVICIO y ADMIN pueden buscar por código o elegir uno de los últimos 50 casos. En **Agregar seguimiento** se puede conservar el estado y escribir una observación o avanzar de **Registrada** a **En proceso**, luego a **Resuelta** y finalmente a **Cerrada**. El historial registra la fecha y el responsable de cada actualización. Los casos cerrados quedan disponibles para consulta.

## Reportes

En el catálogo, abre **Reportes**, elige un tipo y selecciona las fechas inicial y final. Ambas fechas se incluyen. La primera consulta usa el mes en curso hasta hoy. Cada reporte muestra su total y el detalle que lo compone.

| Reporte | Qué cuenta durante el período | Acceso |
| --- | --- | --- |
| Productos con bajo stock | Productos distintos con una alerta abierta en algún momento del período, incluso si empezó antes. Los saldos y mínimos rotulados como actuales corresponden al momento de la consulta. | Administración e inventario |
| Discrepancias de inventario | Ajustes por conteo físico cuya cantidad difiere de un saldo previo conocido. La diferencia es el conteo menos el saldo anterior. | Administración e inventario |
| Reposiciones | Solicitudes registradas durante el período, con las unidades solicitadas y su último estado hasta la fecha final. | Administración e inventario |
| Consultas atendidas | Casos de tipo CONSULTA que pasaron por primera vez a RESUELTA durante el período. Las notas posteriores y el cierre no suman otra atención. | Administración y servicio al cliente |

Desde la versión 0.6 se conserva la fecha de cierre de las alertas de stock. Para alertas que ya estaban atendidas al actualizar y carecen de esa fecha, el reporte solo puede acreditar el día de apertura. Las alertas que siguen abiertas se incluyen desde su apertura hasta hoy. El rol de caja carece de acceso a los reportes.

## Verificación con MySQL

El 6 de diciembre de 2026 se verificó la versión 0.6.0 con MySQL Community Server 8.4.11, InnoDB y el modo estricto habilitado. El aplicativo inicializó una base vacía con el esquema del proyecto. Se utilizaron datos ficticios y cuatro cuentas con los roles de administración, inventario, caja y servicio al cliente.

| Requisitos | Comprobación realizada desde el aplicativo |
| --- | --- |
| RF-01 a RF-03 | Registro de un producto, rechazo de SKU duplicado, búsqueda por cuatro criterios y consulta de ubicación y existencias antes y después de la primera entrada. |
| RF-04 y RF-05 | Entrada, salida y ajuste con historial; rechazo de una salida excesiva; apertura de alerta al alcanzar el mínimo, actualización sin duplicados y cierre al recuperar stock. |
| RF-06 | Registro de una reposición, reenvío del formulario y seguimiento desde pendiente hasta atendida. |
| RF-07 | Consulta por código de barras de un producto con descripción, precio registrado y oferta vigente. |
| RF-08 y RF-09 | Registro de los tres tipos de caso, búsqueda por código, nota de seguimiento y consulta del historial hasta el cierre. |
| RF-10 | Generación de los cuatro reportes para el día de prueba. Se cotejaron los totales con las operaciones realizadas y los permisos con cada uno de los cuatro roles. |

También pasaron las 15 pruebas automáticas en una segunda base MySQL aislada. Para repetirlas, prepara una base vacía de uso exclusivo para pruebas: la suite inserta datos y algunas pruebas los conservan. En PowerShell configura las credenciales de esa base y ejecuta:

```powershell
$env:PLAZAVEA_TEST_MYSQL_URL = 'jdbc:mysql://localhost:3306/plazavea_pruebas'
$env:DB_USER = 'plazavea_pruebas_app'
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Clave de la base de pruebas' -AsSecureString)).Password
mvn test
```
