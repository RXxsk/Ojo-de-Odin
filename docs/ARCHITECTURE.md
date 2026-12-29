# Arquitectura de Fase 0

La aplicación separa interfaz Compose, módulos Android y un núcleo Rust opcional comunicado por JNI. La UI no debe acoplarse directamente a almacenamiento, red ni modelos.

`OFFLINE` es el modo inicial. `ONLINE` permite servicios remotos únicamente con conectividad. El permiso INTERNET no autoriza a transmitir contenido del usuario: `ModePolicy.canTransmitLocalData` requiere consentimiento explícito.

Esta fase entrega estructura y contratos iniciales. No incluye motor LLM, gestor de modelos, base vectorial, autenticación remota ni auditoría completa; se implementarán y probarán en fases posteriores.
