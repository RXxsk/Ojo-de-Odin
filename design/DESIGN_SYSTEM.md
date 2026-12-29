# Ojo de Odín — sistema visual de interfaz

Este documento conserva las reglas visuales extraídas de `Home.html` y `Ajustes de IA local.html`. Es la fuente de verdad para las pantallas Android nativas; no se debe reinterpretar ni sustituir por un estilo distinto.

## Principios
- Implementación Android 100% nativa con Kotlin y Jetpack Compose. Prohibido usar WebView para estas pantallas.
- Priorizar fidelidad al HTML: jerarquía, contenido, proporciones, espaciado, estados, interacciones y movimiento.
- Interfaz oscura, minimalista, tecnológica y moderna; superficies sobrias con acentos vivos, sin decoración añadida.
- Chat y Ajustes comparten tokens, tipografía, radios, bordes, animaciones y tratamiento de superficies.
- El diseño base está optimizado para una superficie móvil de hasta 430 dp; en ventanas mayores se centra y conserva ese ancho máximo.
- Respetar status bars, navigation bars, teclado y safe areas sin superponer controles.

## Tokens de color
| Token | Valor |
|---|---|
| Fondo AMOLED | #000000 |
| Superficie 1 | #0F0F0F |
| Superficie 2 | #161616 |
| Superficie 3 | #1C1C1E |
| Borde | #222222 |
| Borde fuerte | #333333 |
| Texto principal | #FFFFFF |
| Texto secundario | #8E8E93 |
| Texto tenue | #5C5C60 |
| Violeta/acento inicial | #8B6CFF |
| Rosa | #FF5C8A |
| Turquesa | #00D1B2 |
| Ámbar | #FFB020 |
| Azul | #3EA6FF |
| Verde | #9BE15D |
| Rojo | #FF453A |

Tema oscuro alternativo: fondo #121214, superficies #1A1A1C / #222224 / #2A2A2C, bordes #2C2C2E / #3D3D40.

## Tipografía
- Familia principal del HTML: Inter; pesos 400, 500, 600, 700 y 800.
- Familia monoespaciada del HTML: JetBrains Mono; pesos 400 y 600.
- Si los archivos de fuente no están empaquetados en Android, usar sans-serif/monospace como fallback explícito; no afirmar que es Inter/JetBrains Mono real hasta incorporar sus archivos.
- Jerarquía: títulos 28–29 sp, encabezados de hoja 18 sp, títulos de tarjeta 14–18 sp, cuerpo 13.5–15 sp, metadatos 11–12.5 sp.

## Geometría y espaciado
- Ancho máximo de contenido: 430 dp, centrado en pantallas más anchas.
- Cabecera de Chat: padding superior 12 dp y laterales 14 dp; controles 44×44 dp; selector de modelo 44 dp de alto; separación 10 dp.
- Cabecera de Ajustes: laterales 16 dp, parte superior 16 dp; buscador 44 dp de alto y radio 14 dp.
- Tarjeta de estado: radio 22 dp, padding 18 dp, borde 1 dp; indicador gráfico de 54 dp; estadísticas en 3 columnas.
- Tarjetas y filas: radio general 18 dp; filas con padding vertical 13 dp y horizontal 14 dp; icono 36×36 dp con radio 11 dp; separadores alineados a 62 dp.
- Segmentos: radio exterior 14 dp, padding 3 dp; controles 38 dp de alto y radio 11 dp.
- Sugerencias: cuadrícula 2 columnas, gap 10 dp, mínimo 92 dp, padding 14 dp, radio 18 dp.
- Logo de bienvenida: `icon/ojo-de-odin-icono-animado.svg`, 104×104 dp; renderizado local en Android.
- Composer: radio 26 dp, padding 10 dp; botones circulares 40×40 dp; gap 8 dp.
- Hojas inferiores: radio superior 24 dp, máximo 86% de altura, padding horizontal 16 dp.
- Drawer de historial: ancho min(84%, 320 dp).

## Movimiento y estados
- Logo de bienvenida: movimiento nativo suave de rotación y pulso, sin depender de red ni WebView.
- Avatares de respuesta: 64×64 dp; cada `Mensaje` usa `AccionIa` para seleccionar una de las variantes de `character-crow`.
- Hojas y drawer: transición aproximada de 320 ms con curva de salida suave.
- Feedback de interacción: cambios sutiles de superficie/borde y escala al presionar; no añadir animaciones nuevas si no están en el diseño.
- El ajuste “Animaciones” debe desactivar los movimientos y transiciones decorativas.

## Reglas de fidelidad
1. No añadir barras, botones, etiquetas, chips ni encabezados que no existan en los HTML.
- El avatar de cada respuesta debe corresponder al estado real informado por el motor (`AccionIa`); no inferir que la IA está buscando, programando o calculando si el motor no lo reporta.
2. No cambiar el orden de secciones o controles.
3. Mantener los textos del diseño, salvo cuando una función real requiera un estado honesto y explícito.
4. Los valores de ejemplo del HTML son datos de maqueta; no presentarlos como telemetría real del dispositivo.
5. No simular operaciones de borrar, exportar, descargar, grabar o probar voz. Los controles sin backend deben quedar claramente identificados o deshabilitados hasta conectar su función.
6. Verificar visualmente en capturas Android a 360, 393 y 430 dp, con teclado abierto y cerrado, antes de declarar fidelidad completa.
