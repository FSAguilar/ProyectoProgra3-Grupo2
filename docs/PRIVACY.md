# VamosPues — privacidad y datos tratados

## Alcance

Este documento describe los datos que la aplicación puede procesar en la versión 0.2.5 durante la distribución privada mediante Firebase App Distribution. No es una política legal independiente; debe revisarlo el responsable del proyecto antes de compartirlo con usuarios externos.

## Datos de cuenta y perfil

- Firebase Authentication procesa el correo y la contraseña de la cuenta. La contraseña no se envía a SQLite Cloud ni se guarda en Room.
- La aplicación recibe de Firebase el UID y el correo de la sesión. El ID token se usa temporalmente para autenticar solicitudes a las Edge Functions y no se persiste ni se escribe en logs.
- SQLite Cloud conserva el perfil asociado al UID: nombre, correo, reputación, estado de cuenta y rol.
- El rol y el estado son autoridad del backend; la aplicación solo muestra el resultado recibido.

## Datos de VamosPues

SQLite Cloud puede procesar categorías, lobbies, solicitudes de participación, participaciones y estados de moderación necesarios para las funciones de la aplicación. Las operaciones protegidas se envían a Edge Functions con el ID token vigente.

Room almacena únicamente las cachés locales definidas por la aplicación. No almacena contraseñas ni ID tokens. La desinstalación de Android puede eliminar esos datos locales; el perfil remoto permanece hasta que un administrador aplique el procedimiento de eliminación autorizado.

Las bases Room están excluidas de las copias cloud y de transferencia de dispositivo mediante las reglas de backup del APK. Esto evita transferir datos locales de perfil, lobbies, participaciones, ubicación, feriados o clima fuera del dispositivo; esas cachés se reconstruyen después de una restauración.

## Proveedores externos

- Firebase Authentication: identidad y sesión.
- SQLite Cloud: perfil y datos de negocio de VamosPues.
- Geoapify: búsquedas de ubicación enviadas desde la función de mapas cuando el usuario las solicita.
- Calendarific: consultas de feriados realizadas por la aplicación.
- El proveedor QR recibe únicamente las solicitudes permitidas por el código QR; la aplicación rechaza enviar tokens o contraseñas a ese proveedor.

Las claves de Geoapify y Calendarific son claves de cliente incluidas en el APK mediante `BuildConfig`; pueden extraerse. No son credenciales administrativas. Deben restringirse en los paneles de cada proveedor por cuota, APIs habilitadas y uso esperado.

## Seguridad operativa

- No incluir cuentas de servicio, API keys de SQLite Cloud, contraseñas ni keystores en el APK o repositorio.
- No pegar tokens Firebase en capturas, logs, documentación o tickets.
- Usar cuentas y datos ficticios en staging.
- Deshabilitar o eliminar las Edge Functions de staging cuando terminen las pruebas.

## Solicitudes y eliminación

Para corregir o eliminar un perfil remoto, el equipo debe identificar el UID y aplicar el procedimiento administrativo autorizado sobre SQLite Cloud y Firebase. No existe en la aplicación un formulario de autopromoción ni un borrado administrativo general.

El equipo debe confirmar antes de la distribución quién recibe estas solicitudes y cuál es el plazo de atención; ese dato no se inventa en esta documentación.
