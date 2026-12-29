# Arquitectura de Ojo de Odin

## Modos
- `ExecutionMode.OFFLINE`: no habilita servicios remotos ni fallback remoto.
- `ExecutionMode.ONLINE`: habilita servicios remotos solo con conectividad.
- `ModePolicy.canTransmitLocalData`: exige consentimiento explícito separado para transmitir datos locales.
- Si se pierde Internet, los servicios remotos quedan indisponibles; la preferencia seleccionada no se modifica silenciosamente.

## Principio de privacidad
La selección Online no implica consentimiento para subir datos. Cada proveedor o herramienta debe comprobar la política antes de transmitir contexto local.

## Implementación progresiva
Esta entrega establece el contrato de política. El selector visual, la detección de conectividad y los adaptadores de inferencia local/remota se implementarán y probarán en sus fases correspondientes.
