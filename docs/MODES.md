# Modos Offline y Online

Ojo de Odin define dos modos explícitos:

- **Offline:** solo capacidades locales; no se permite fallback remoto.
- **Online:** permite proveedores y herramientas remotas cuando hay conexión.

La selección Online no constituye consentimiento para transmitir datos locales. Conversaciones, archivos y memoria requieren autorización explícita por flujo. Si se pierde Internet, se bloquean los servicios remotos y la app puede continuar con capacidades locales sin cambiar silenciosamente la preferencia seleccionada.

La política compartida se implementa en `core-mode` (`ExecutionMode` y `ModePolicy`). El selector interactivo y los adaptadores de inferencia se implementarán en fases posteriores.