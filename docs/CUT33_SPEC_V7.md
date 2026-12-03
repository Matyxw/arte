# CUT 33 — Biblia Canónica de Identidad Visual y Sistema de Producto (v7.0 · Congelada)

> **Estatuto de este documento:** Única Fuente de Verdad normativa, empíricamente auditada y congelada —cero código, cero ambigüedad, decisiones cerradas al milímetro en todas sus secciones— para transformar el clon funcional de Spotify en **CUT 33** sobre **Android Nativo Moderno**.
>
> **Stack Técnico Objetivo:** Kotlin `2.1.10` (compilador K2, cero Java), Gradle Kotlin DSL (`build.gradle.kts`) + TOML (`libs.versions.toml`), Jetpack Compose (BOM 2026), Material Design 3 (`1.5+`), Coil 3 (`io.coil-kt.coil3`, `3.4+`), Coroutines + `Flow`/`StateFlow`, AndroidX Media3 (`1.11.1+`: ExoPlayer + `MediaLibraryService` + HLS/fMP4 + `CastPlayer`), Room (SQLite), Kotlinx Serialization, Retrofit2 + OkHttp3, Dagger Hilt + KSP, Clean Architecture (`domain / data / media / presentation`) + MVVM + UDF, `targetSdk 36` (Android 16). XML restringido únicamente a `AndroidManifest.xml`, política de red, `strings.xml`, `themes.xml`, `automotive_app_desc.xml`, ícono adaptativo y *Vector Drawables*.

---

## 0. Tesis Fundacional

CUT 33 existe para resolver la fractura estructural del streaming moderno uniendo tres propiedades que ningún competidor combina en un mismo producto:

1. **Gravedad Artística (*Cut*):** criterio editorial, respeto absoluto al oficio musical y autoridad cultural comparable a *Blue Note, 4AD, ECM Records, Factory Records, Criterion Collection, MUBI* y *A24*.
2. **Calidez Habitable (*Efecto Hogar*):** temperatura orgánica, intimidad y silencio visual que convierten la app en una sala de escucha cotidiana donde da gusto entrar diez veces al día, sin frialdad audiófila ni esnobismo.
3. **Fiabilidad y Velocidad de Reflejo (*Fricción Cero*):** inmediatez operativa de un toque, continuidad física a $60/120\text{ fps}$, modo *offline* inquebrantable, **Android Auto** y envío doméstico impecables que eliminan cualquier motivo para volver a Spotify.

---

## 1. El Código Axiomático de CUT 33 (Las 7 Leyes Inquebrantables)

Estas siete leyes forman la constitución cerrada del sistema. Cada ley gobierna un dominio único e irreductible (cero solapamientos, cero contradicciones) y concluye con una **Prueba de Ruptura** binaria para auditar cualquier pantalla antes de aprobarla.

### Ley I — Soberanía de la Obra
* **Axioma:** *La obra del artista jamás se recorta, redondea, obstruye ni subordina a la interfaz.*
* **Dominio exclusivo:** Geometría, preservación y jerarquía de la música grabada. Toda carátula se presenta en proporción estricta $1:1$ con radio $0\text{ dp}$ y una **guarda perimetral de contraste de $0.5\text{ dp}$** (`ink.primary` al $8\%$ en oscuro / $10\%$ en claro) para impedir que portadas negras o blancas desaparezcan en el lienzo. Quedan vetados los videos en bucle (*Canvas*), los botones flotantes sobre la imagen y el recorte circular de retratos. La secuencia autoral rige por defecto en álbumes, otorgando igual dignidad estructural a singles, playlists y repertorio clásico multimovimiento (`Compositor` $\to$ `Obra` $\to$ `Movimiento` $\to$ `Intérprete`).
* **Prueba de Ruptura:** Si un control invade $1\text{ px}$ de una portada, una esquina supera $0\text{ dp}$ o una carátula monocroma se funde con el fondo, la ley fue violada.

### Ley II — Arquitectura de Vacío y Luz
* **Axioma:** *La jerarquía espacial nace del espacio negativo, el plano tonal y la luz ambiental; nunca del encierro en cajas.*
* **Dominio exclusivo:** Composición, retícula y atmósfera. La estructura se apoya en una retícula estricta de $8\text{ dp}$ (micro-paso $4\text{ dp}$), márgenes laterales generosos de $20\text{ dp}$ en teléfono, cuatro planos tonales explícitos y luz radial *Ambient Bleed* con micro-grano táctil. Queda prohibido encerrar portadas o módulos editoriales en cajas con borde perimetral de $1\text{ dp}$; los filetes de $1\text{ dp}$ se restringen exclusivamente a divisores horizontales de tracklist y separación de grandes capítulos.
* **Prueba de Ruptura:** Si al ocultar todos los bordes decorativos de una vista la jerarquía colapsa, el diseño depende de cajas y viola la ley.

### Ley III — Disciplina de un Solo Voltaje y Confort Lumínico
* **Axioma:** *Más del $94\%$ de la sala permanece acromática y cálida para que un único voltaje bermellón señale exclusivamente vida activa, sin agredir jamás la adaptación ocular del oyente.*
* **Dominio exclusivo:** Sistema cromático, polaridad y accesibilidad. Se erradican el negro puro `#000000` (halación OLED) y el gris muerto `#121212` en favor de neutros micro-teñidos calibrados en espacio perceptual OKLCH/Oklab (*Listening Room* `#120F0C` y *Sleeve* `#F6F2EA`) con cumplimiento dual WCAG 2.1 ($\ge 4.5:1$ AA en **toda superficie activa**, incluida `bg.surface-2`) y APCA. El acento **Lathe Vermilion** se reserva exclusivamente al CTA principal de escucha, el cabezal de tiempo activo, la pista sonando y el segmento seccionado de la marca. Sobre botones bermellón en modo oscuro se exige tinta carbón `#120F0C` (jamás blanco ni hueso). Ninguna pantalla secundaria (incluido el Libreto) puede forzar un salto brusco a fondo claro durante una sesión nocturna sin consentimiento del usuario.
* **Prueba de Ruptura:** Si dos acentos saturados compiten en un mismo viewport, aparece texto claro sobre un botón bermellón oscuro, algún texto sobre `bg.surface-2` cae por debajo de $4.5:1$ o abrir el Libreto de noche deslumbra con fondo claro forzado, la ley fue violada.

### Ley IV — Las Tres Voces Tipográficas y Lectura Sin Fricción
* **Axioma:** *Cada familia tipográfica ejerce una única autoridad —herramienta, voz humana o archivo— y toda información primaria se compone para lectura horizontal inmediata.*
* **Dominio exclusivo:** Frontera tipográfica, orientación de lectura y escalado accesible. **Instrument Sans** rige la herramienta (navegación, títulos, pistas, botones); **Newsreader** rige exclusivamente la palabra humana (letras, notas de disco, reseñas curatoriales, Diario); **IBM Plex Mono** rige exclusivamente telemetría numérica y códigos reales (`03:42`, `1973`, `24/96`, `C33·0108`). Jamás se usa monoespaciada como adorno en encabezados o botones, y **jamás se rota a $90^\circ$ la información primaria** (título, artista o cita) en pantallas ni en tarjetas compartibles (la lectura vertical latina penaliza la velocidad en $42.9\%$ y anula la previsualización parafoveal).
* **Prueba de Ruptura:** Si un botón usa serif, un ensayo usa sans, un título decorativo usa monoespaciada o un título principal aparece rotado verticalmente, la ley fue violada.

### Ley V — Tactilidad de Instrumento Nativo
* **Axioma:** *La aplicación se siente como un instrumento acústico de precisión —nunca como una plantilla por defecto de sistema operativo ni como un juguete gomoso.*
* **Dominio exclusivo:** Controles propietarios, estados interactivos, accesibilidad táctil, continuidad física y respuesta sensorial. Se purgan los cinco delatores genéricos de Material 3 (píldora ovalada en `NavigationBar`, `Slider` con bolita redonda, `surfaceTint` automático, `Ripple` blanco expansivo y spinners giratorios), conservando intactos los cimientos semánticos de accesibilidad ($48 \times 48\text{ dp}$ táctil, foco teclado/D-pad, TalkBack, `sp` hasta $200\%$). Los reemplazan una barra inferior plana con micro-trazo bermellón, el scrubber propietario **El Surco** (área táctil invisible $\ge 48\text{ dp}$, expansión a $6\text{ dp}$ con píldora anti-oclusión y micro-onda *Seekprint* opcional), transiciones `SharedTransitionLayout` en contenedor raíz único, *Predictive Back* acotado, *Edge-to-Edge* nativo Android 16, resortes críticamente amortiguados ($\zeta \in [0.83, 0.93]$) y háptica seca con degradación por hardware.
* **Prueba de Ruptura:** Si una captura o video de tres segundos delata un componente estándar de Material 3, un control interactivo incumple $48 \times 48\text{ dp}$, un pulgar oculta la posición del scrubber o aparece un rebote elástico infantil, la ley fue violada.

### Ley VI — Velocidad de Reflejo y Continuidad Sin Fisuras
* **Axioma:** *Ninguna decisión estética ni filosófica puede añadir un solo toque innecesario, latencia perceptible, pérdida de cola o ruptura entre teléfono, modo offline, automóvil y altavoces.*
* **Dominio exclusivo:** Ergonomía cotidiana, fiabilidad de reproducción, presupuestos de rendimiento y claridad lingüística. Reproducir desde *La Sala*, un *Álbum* o el *Mini-Reproductor* toma exactamente un toque; la gestión de cola es explícita y no destructiva; los gestos avanzados nunca son la única vía oculta para una acción esencial; las descargas *offline* son de primer nivel; la reproducción es *gapless* a nivel de muestra con normalización EBU R128 por álbum; y la experiencia viaja intacta a **Android Auto** y **Google Cast**.
* **Prueba de Ruptura:** Si iniciar un disco, encolar sin destruir la sesión, escuchar sin conexión o controlar la música en el coche exige más fricción que en Spotify, la ley fue violada.

### Ley VII — Procedencia Humana, Transparencia Acústica y Memoria Viva
* **Axioma:** *La plataforma celebra el oficio humano, declara honestamente cada transformación de la señal de audio y convierte la escucha atenta en memoria coleccionable sin gamificación tóxica.*
* **Dominio exclusivo:** Ética de producto, transparencia técnica, privacidad y rituales culturales. Se eliminan los contadores públicos de "oyentes mensuales" y rankings de vanidad; los créditos de estudio y colaboradores viven abiertos y clicables; el sello *Corte Directo* certifica autoría humana; la **Ruta de Señal** declara con transparencia si el audio sale *gapless*, normalizado, mezclado por el sistema o *bit-perfect* USB; el **Diario de Escucha** opera con modelo de dos capas inmune a ediciones *Deluxe* y con **Ghost Mode** por defecto; y el **Kit de Primera Tirada** abre herramientas profesionales de estreno a artistas desde $0$ oyentes.
* **Prueba de Ruptura:** Si la interfaz oculta a los creadores, miente sobre la ruta de audio, presiona al oyente con rachas artificiales o bloquea herramientas de estreno detrás de umbrales de popularidad, la ley fue violada.

---

## 2. Identidad Visual y Arquitectura del Logotipo (Rediseño Forense v7.0)

### 2.1 Prohibición Estructural (Caja Cuadrada Cortada)
Queda **prohibido** usar un cuadrado $1:1$ con la esquina superior derecha cortada y triángulo suelto:
1. Colisiona preatentivamente con el pictograma universal de archivo/documento (*dog-ear*) y tarjeta SD/SIM (especialmente en modos monocromos Android `<monochrome>` / iOS Clear y Tinted).
2. En cultura del vinilo, cercenar diagonalmente la esquina de una funda cuadrada $1:1$ marca literalmente un disco **cut-out** (excedente invendible liquidado de saldo).
3. También quedan prohibidos notas musicales, auriculares, ondas genéricas, discos literales y casetes.

### 2.2 Sistema Cerrado de 2 Expresiones Únicas (Sin Caja Exterior)
Todo el sistema rescata el ángulo exacto de $33.00^\circ$ ($\tan 33^\circ = 0.6494$, homenaje a $33\tfrac{1}{3}\text{ RPM}$) y lo traslada **al interior del propio numeral**:

1. **Expresión A — El Sello Maestro (`Monograma Estructural 33` sin caja):**
   * **Construcción sin contenedor:** Numeral **`33`** dibujado a medida (derivado arquitectónicamente de **Instrument Sans** peso `700` con remates terminales cortados con precisión geométrica, contraformas abiertas y proporción compacta de bloque horizontal $1.18 : 1$ dentro de una retícula modular $24u \times 24u$).
   * **La Incisión Maestra a $33.00^\circ$ (Regla Anti-Zarpazo / Anti-Fracción):** Una **única incisión recta de bordes estrictamente paralelos** (canal negativo/*kerf* de ancho constante $k = 1.40u$, terminaciones planas al ras del contorno del glifo —**PROHIBIDAS** puntas afiladas sobresalientes que parezcan un rasguño o una barra de fracción `3/3`—) atraviesa limpiamente el hombro superior derecho del segundo `3` (y opcionalmente muerde el remate superior derecho del primer `3` sobre la misma recta continua a $33.00^\circ$ sobre la horizontal).
   * **Desplazamiento táctil y voltaje cromático:** El segmento superior derecho desprendido por la incisión se desplaza exactamente $+0.45u$ a lo largo del eje de $33^\circ$ y adopta **Lathe Vermilion** (`#F26537` en oscuro / `#BB310E` en papel), mientras el cuerpo principal del `33` permanece sólido en tinta hueso (`#EDE9E1`) o carbón (`#181410`).

2. **Expresión B — El Wordmark Editorial (`CUT 33`):**
   * **Composición pura (cero barra `/`):** **`CUT`** en **Instrument Sans** SemiBold (`600`, tracking `-0.03 em`) + espacio arquitectónico de $0.34\text{ em}$ + **`33`** en el trazo del Monograma Estructural (mismo corte diagonal limpio a $33^\circ$ con el segmento superior derecho en Bermellón sobre el último `3`, manteniendo la línea de base y altura de mayúsculas exactamente niveladas).
   * **Regla de no-duplicación:** En cabeceras compactas y prensa, el Wordmark `CUT 33` funciona de forma autónoma sin anteponer otro ícono; el corte a $33^\circ$ ocurre exactamente una vez por firma.

### 2.3 Las 3 Tallas Ópticas Dedicadas (Cero Micro-Ícono sin Dígitos)

| Talla Óptica | Rango de Uso Exacto | Construcción Vectorial | Comportamiento Color y Monocromo 1-Bit |
| :--- | :--- | :--- | :--- |
| **`Master`** | $\ge 48\text{ dp}$ (App Icon, Splash, Tarjeta Obi, Escenario) | Numeral `33` a medida con incisión exacta a $\theta = 33.00^\circ$, *kerf* paralelo constante $k = 1.40u$ y desplazamiento del segmento bermellón de $+0.45u$. | Máxima precisión editorial; el espacio negativo del corte mantiene intacta la identidad incluso sin color. |
| **`Compact`** | $20\text{--}47\text{ dp}$ y capa `<monochrome>` ($60\text{ dp}$) | Pendiente entera $3:2$ ($\arctan(2/3) = 33.69^\circ$) alineada a rejilla de píxeles + *kerf* ensanchado a $k = 1.75u$ + contraformas ligeramente más abiertas. | Cero empaste en cabeceras, widgets, Android Auto y Android Themed Icons. |
| **`Micro`** | $16\text{--}19\text{ dp}$ (Favicon, barra de estado Android `ic_stat_cut33`) | Numeral **`33` simplificado de trazo firme y contraformas abiertas** atravesado por la incisión en pendiente $3:2$ con *kerf* de $2.0u$ alineado a píxeles enteros. | Inconfundible como `33` en $16 \times 16\text{ px}$ monocromo puro; nunca parece un archivo. |

### 2.4 Ícono de App Android Adaptive ($108 \times 108\text{ dp}$)
* **Versión Oficial Única (*Listening Room*):**
  * `ic_launcher_background`: Carbón cálido `#120F0C` con gradiente radial central ultra-sutil hacia `#1E1914`.
  * `ic_launcher_foreground`: **Monograma Estructural `33` (`Master`)** en tinta hueso `#EDE9E1` con su segmento superior derecho en **Lathe Vermilion** `#F26537`, centrado dentro de la **zona segura circular de $66\text{ dp}$** (ocupando $\sim 56\text{ dp}$ de ancho óptico).
  * `<monochrome>` (Android 13+): Talla óptica **`Compact`** en sólido 1-bit centrada dentro de $60\text{ dp}$.
  * `ic_stat_cut33` (Notificación Media3, $24 \times 24\text{ dp}$): Talla óptica **`Micro`** en blanco puro 1-bit.
  * **Alternativo en Ajustes (*Sleeve Edition*):** Fondo papel algodón `#F6F2EA`, cuerpo del `33` en carbón `#181410` y segmento cortado en `#BB310E`.

---

## 3. Sistema Cromático OKLCH/Oklab y Luz Ambiental Viva

### 3.1 Implementación Perceptual en Jetpack Compose
* Los 30 tokens estáticos se declaran mediante sus valores **HEX sRGB exactos** ($100\%$ dentro del gamut sRGB) y se exponen vía `staticCompositionLocalOf`.
* Toda matemática dinámica (*Ambient Bleed*) se ejecuta nativamente sobre **`ColorSpaces.Oklab`** en `androidx.compose.ui.graphics.colorspace` ($C = \sqrt{a^2 + b^2}$ y $H = \operatorname{atan2}(b, a)$).
* Se **desactiva el color dinámico del fondo de pantalla** y se **anula `surfaceTint`** de Material 3 en todos los contenedores.

### 3.2 Modo 1 — *Listening Room* (Oscuro Cálido · Por Defecto)

| Token Semántico | Fórmula OKLCH | HEX (sRGB) | Contraste vs. Canvas (WCAG / APCA) | Rol Exacto en Jetpack Compose |
| :--- | :--- | :--- | :--- | :--- |
| `bg.canvas` | `oklch(0.172 0.008 68)` | `#120F0C` | Base | Lienzo raíz *edge-to-edge* |
| `bg.surface-1` | `oklch(0.212 0.009 68)` | `#1C1814` | Plano $+1$ | Bloques editoriales suaves sin borde, panel lateral |
| `bg.surface-2` | `oklch(0.254 0.010 68)` | `#26221E` | Plano $+2$ | Estado presionado, buscador, controles secundarios |
| `bg.elevated` | `oklch(0.292 0.011 68)` | `#302B26` | Plano $+3$ | Mini-reproductor acoplado, Bottom Sheets, menús |
| `border.subtle` | `oklch(0.325 0.010 68)` | `#38332F` | Filete $1\text{ dp}$ | Solo divisores horizontales de tracklist y capítulos |
| `border.strong` | `oklch(0.445 0.012 68)` | `#58534D` | Foco / Guía | Foco accesible y guía estructural de Faja Obi |
| `ink.primary` | `oklch(0.935 0.012 82)` | `#EDE9E1` | `15.78:1` AAA / `Lc -93.3` | Títulos, pistas y cuerpo principal (jamás `#FFFFFF`) |
| `ink.secondary` | `oklch(0.785 0.013 76)` | `#BEB8B0` | `9.71:1` AAA / `Lc -64.0` | Artistas, créditos, subtítulos, íconos en reposo |
| `ink.muted` | `oklch(0.675 0.012 74)` | `#9B968F` | `6.51:1` AA / `Lc -45.5` | Códigos `C33`, tiempos, años, metadatos ($\ge 5.1:1$ en `surface-2`) |
| `accent.vermilion` | `oklch(0.678 0.184 38)` | `#F26537` | `6.09:1` AA (con `#120F0C`) | CTA primario, cabezal de progreso, segmento cortado del `33` |
| `accent.vermilion.tx` | `oklch(0.720 0.170 40)` | `#FB794A` | `7.22:1` AAA / `Lc -50.6` | Título de pista activa y enlaces sobre carbón |
| `ink.onAccent` | `oklch(0.172 0.008 68)` | `#120F0C` | `6.09:1` AA / `Lc +45.9` | **OBLIGATORIO** sobre botones Bermellón, Latón o Salvia |
| `accent.brass` | `oklch(0.790 0.115 76)` | `#E5B061` | `9.75:1` AAA / `Lc -64.4` | Insignia discreta `FLAC` / `24-BIT` y Ruta de Señal |
| `semantic.human` | `oklch(0.765 0.112 148)` | `#7FC68A` | `9.41:1` AAA / `Lc -62.6` | Sello **Corte Directo** y señal *bit-perfect* activa |
| `semantic.warning` | `oklch(0.815 0.140 82)` | `#EFB949` | `10.65:1` AAA / `Lc -69.2` | Aviso de red degradada o mezcla OS / Cast sin *gapless* |
| `semantic.danger` | `oklch(0.700 0.175 26)` | `#F86B62` | `6.61:1` AA / `Lc -47.0` | Error de señal o borrado irreversible |

### 3.3 Modo 2 — *Sleeve / Papel* (Claro Editorial · Diurno y Lectura Opcional)

| Token Semántico | Fórmula OKLCH | HEX (sRGB) | Contraste vs. Canvas (WCAG / APCA) | Rol Exacto en Jetpack Compose |
| :--- | :--- | :--- | :--- | :--- |
| `bg.canvas` | `oklch(0.962 0.011 84)` | `#F6F2EA` | Base | Papel algodón $300\text{ g}$ sin blanquear |
| `bg.surface-1` | `oklch(0.934 0.013 82)` | `#EEE9E0` | Plano $+1$ | Bloques editoriales, Faja Obi |
| `bg.surface-2` | `oklch(0.896 0.014 80)` | `#E2DCD3` | Plano $+2$ | Estado presionado, buscador, acciones secundarias |
| `bg.elevated` | `oklch(0.985 0.006 84)` | `#FCFAF6` | Plano $+3$ | Tarjeta White-Label, Bottom Sheets, mini-player |
| `border.subtle` | `oklch(0.845 0.014 78)` | `#D1CBC2` | Filete $1\text{ dp}$ | Divisores horizontales de tracklist |
| `border.strong` | `oklch(0.680 0.015 75)` | `#9E978E` | Foco / Guía | Foco y márgenes de ficha |
| `ink.primary` | `oklch(0.195 0.010 65)` | `#181410` | `16.41:1` AAA / `Lc +97.4` | Títulos, letras, ensayos largos |
| `ink.secondary` | `oklch(0.410 0.012 68)` | `#4F4944` | `7.94:1` AAA / `Lc +82.8` | Artistas, créditos, subtítulos y **metadatos sobre `surface-2`** (`6.52:1`) |
| `ink.muted` | `oklch(0.505 0.012 70)` | `#69645D` | `5.25:1` AA / `Lc +71.8` | Códigos y tiempos **exclusivamente sobre `canvas`, `surface-1` o `elevated`** |
| `accent.vermilion` | `oklch(0.525 0.180 34)` | `#BB310E` | `5.29:1` AA / `Lc +70.5` | Relleno CTA primario (texto `#FCFAF6` encima: `5.66:1`) |
| `accent.vermilion.tx` | `oklch(0.495 0.168 33)` | `#AD2D13` | `5.95:1` AA / `Lc +73.9` | Pista activa y enlaces sobre papel |
| `ink.onAccent` | `oklch(0.985 0.006 84)` | `#FCFAF6` | `5.66:1` AA / `Lc -80.2` | Tinta sobre botones rellenos en modo claro |
| `accent.brass` | `oklch(0.505 0.102 72)` | `#885A10` | `5.35:1` AA / `Lc +72.0` | Insignia Lossless sobre papel |
| `semantic.human` | `oklch(0.475 0.102 150)` | `#296C3C` | `5.69:1` AA / `Lc +73.8` | Sello Corte Directo sobre papel |
| `semantic.warning` | `oklch(0.510 0.102 72)` | `#8A5B12` | `5.24:1` AA / `Lc +71.5` | Aviso editorial |
| `semantic.danger` | `oklch(0.500 0.185 25)` | `#B51E26` | `5.92:1` AA / `Lc +73.3` | Error o borrado |

> **Regla de Seguridad en Modo Papel:** Queda prohibido colocar `ink.muted` (`#69645D`) sobre `bg.surface-2` (`#E2DCD3`, contraste $4.31:1 < 4.5:1$). Sobre `bg.surface-2` en modo claro se promueve obligatoriamente a `ink.secondary` (`#4F4944`, $6.52:1$ AA).

### 3.4 Motor *Ambient Bleed* de 3 Capas (Coil 3 Hardware-Safe + `ColorSpaces.Oklab`)
1. **Solicitud auxiliar dedicada ($64 \times 64\text{ px}$):** La UI mantiene *Hardware Bitmaps* activados en todo momento; la extracción cromática lanza una solicitud Coil 3 diminuta de $64 \times 64\text{ px}$ con `allowHardware = false` en `Dispatchers.Default` (cacheada por `albumId`).
2. **Guarda Acromática y Acotamiento Perceptual:** Convertir el color dominante a `Oklab`/OKLCH ($L_{\text{src}}, C_{\text{src}}, H_{\text{src}}$). Si $C_{\text{src}} < 0.025$ (portadas blancas, negras o grises), devolver `oklch(0.212 0.012 68)` en *Listening Room* o `oklch(0.930 0.012 82)` en *Sleeve*. En portadas cromáticas:
   * En **Listening Room:**
     $$L_d = \operatorname{clamp}(0.195 + 0.037 \cdot L_{\text{src}},\ 0.195,\ 0.232), \qquad C_d = \operatorname{clamp}(0.28 \cdot C_{\text{src}},\ 0.018,\ 0.046)$$
   * En **Sleeve:**
     $$L_l = \operatorname{clamp}(0.918 + 0.024 \cdot L_{\text{src}},\ 0.918,\ 0.942), \qquad C_l = \operatorname{clamp}(0.15 \cdot C_{\text{src}},\ 0.012,\ 0.028)$$
3. **Renderizado Atmosférico:** Base `bg.canvas` *edge-to-edge* + **halo radial asimétrico suave** centrado detrás del cuadrante superior de la portada (crossfade de $650\text{ ms}$) + en *El Escenario*, textura cacheada de **micro-grano monocromo** al $2\%$–$3\%$ de opacidad para eliminar *banding* OLED.

---

## 4. Arquitectura Tipográfica, Escalado Android 16 y Repertorio Complejo

* **Stack *Ship-Today* (`res/font`, $100\%$ SIL OFL 1.1):** **Instrument Sans** (`400`, `500`, `600`, `700`; español completo, `tnum`, `case`) + **Newsreader** (`400`, `500` y cursivas reales con eje óptico `opsz`) + **IBM Plex Mono** (`400`, `500` desde GitHub oficial; cero barrado `0` y `tnum`). Prohibidas `Inter + Playfair`, `Roboto`, `Montserrat`, `Poppins` y fuentes de licencia cerrada que impiden *subsetting* (`Satoshi`, `Switzer`).
* **Equivalente comercial futuro (reemplazo $1:1$):** **Söhne** + **Tiempos Text** + **Söhne Mono** (Klim Type Foundry).

| Nivel | Familia | Peso | Tamaño / Interlínea | Tracking | Uso Estricto |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `DisplayHero` | Instrument Sans | 600 | `32 sp` / `34 sp` | `-0.03 em` | Onboarding, Anuario, Portadas editoriales |
| `AlbumTitle` | Instrument Sans | 600 | `24 sp` / `28 sp` | `-0.022 em` | Título de Álbum / Single / Obra y Artista |
| `SectionTitle` | Instrument Sans | 600 | `18 sp` / `23 sp` | `-0.015 em` | Cabeceras de bloque en *La Sala* y *Tu Estante* |
| `TrackTitle` | Instrument Sans | 500 | `15 sp` / `20 sp` | `-0.005 em` | Nombres de pistas, movimientos y CTA principal |
| `BodyUI` | Instrument Sans | 400 | `14 sp` / `20 sp` | `0 em` | Subtítulos, artistas en filas, menús y ajustes |
| `LabelUI` | Instrument Sans | 600 | `11 sp` / `14 sp` | `+0.06 em` (UPPER) | Separadores `CARA A`, pestañas, navegación |
| `EditorialLead` | Newsreader | 400 | `19 sp` / `28 sp` | `0 em` | Entradillas de notas de álbum y *Selección de la Casa* |
| `EditorialBody` | Newsreader | 400 | `16.5 sp` / `27 sp` | `0 em` | Letras, libretos, biografías y notas del Diario |
| `ArchiveMono` | IBM Plex Mono | 400–500 | `11.5 sp` / `15 sp` | `+0.04 em` (`tnum`) | Exclusivamente `03:42`, `1973`, `24/96`, `C33·0108` |

### Escalado de Fuente Android 16 (hasta $200\%$), Diacríticos y Repertorio Clásico
* **Validación de diacríticos en API 36:** Dado que Android 16 desactiva el respaldo heredado de `elegantTextHeight`, todas las alturas de línea y contenedores de texto deben validarse explícitamente con mayúsculas acentuadas y signos españoles/europeos (`Á, É, Í, Ó, Ú, Ñ, Ü, ¿, ¡`) al $100\%$ y al $200\%$ sin recorte vertical.
* **Escalado dinámico (`sp` hasta $2.0\times$):** Filas de tracklist con altura mínima $56\text{ dp}$ y crecimiento vertical fluido; en la barra inferior de $4$ pestañas, sobre $1.35\times$ se limita a $1$ línea ajustada y sobre $1.6\times$ conmuta a modo solo-ícono con descripciones TalkBack completas; la **Faja Obi horizontal** en móvil respeta un techo de $56\text{--}64\text{ dp}$ al $100\%$ y envuelve limpiamente en $2$ líneas hasta $200\%$ sin scroll horizontal interno jamás.
* **Soporte de Repertorio Clásico y Obras Multimovimiento:** En discos clásicos o suites extensas, el tracklist agrupa visualmente los movimientos bajo una cabecera de **Obra** (`Compositor · Número de Opus/Catálogo · Obra`) con acción de $1$ toque para reproducir o añadir a la cola la obra completa, permitiendo explorar grabaciones alternativas sin truncar títulos largos.

---

## 5. Instrumento Nativo: Controles Propietarios, Gestión de Colas e Iconografía

### 5.1 Controles de Firma (Purga de Material 3 por Defecto)
* **Radios exactos (retícula $4/8\text{ dp}$):** Portadas y retratos $0\text{ dp}$; botones, buscador y chips $4\text{ dp}$; Bottom Sheets y menús contextuales **$8\text{ dp}$** solo en bordes superiores.
* **Reemplazo oficial de Ripple:** En Material 3 `1.5+`, anular el *ripple* circular expansivo mediante `LocalRippleConfiguration` / `LocalRippleThemeConfiguration` en favor de compresión mecánica seca + transición tonal cálida.
* **Barra de Navegación Inferior (4 Pestañas):** Altura mínima $58\text{ dp}$ sobre `bg.canvas` con filete superior de $0.5\text{ dp}$ (`border.subtle`). **Cero píldora ovalada.** El tab activo se marca con tinta `ink.primary` y un micro-trazo superior de $2 \times 14\text{ dp}$ en **Lathe Vermilion**. **Regla obligatoria de estado:** cada una de las 4 pestañas preserva su propia pila de navegación y posición de scroll; retocar la pestaña activa devuelve a su raíz o sube al inicio.
* **Scrubber Propietario — *El Surco* (Anti-Oclusión + *Seekprint* Opcional):**
  * **En reposo:** Riel fino de $2\text{ dp}$ (`border.strong` sin reproducir, `accent.vermilion` reproducido) con cabezal vertical afilado de $2.5 \times 14\text{ dp}$ en **Lathe Vermilion** y **área táctil invisible obligatoria de $48\text{ dp}$ de alto** a todo lo ancho.
  * **Al arrastrar:** El riel se expande a **$6\text{ dp}$** y emerge una **píldora flotante elevada por encima del pulgar** mostrando el código de tiempo exacto en **IBM Plex Mono** (nunca tapado por el dedo).
  * **Precisión en piezas largas:** Doble toque discreto en los tercios laterales de *El Escenario* o micro-gesto de salto $\pm 10\text{ s}$.
  * **Modo *Seekprint* (Opcional en Ajustes):** Sustituye el riel lineal por una **micro-forma de onda de baja altura** que revela la arquitectura dinámica del corte pintada en `border.strong` / `accent.vermilion`.
  * **Estado *Buffering*:** Pulso cálido translúcido (`accent.vermilion` al $35\%$) recorriendo el riel. Cero spinners giratorios.

### 5.2 Higiene de Cola No Destructiva y Cero Gestos Ocultos
* **Tres acciones inequívocas de reproducción:** `Reproducir ahora` (inmediato), `Reproducir a continuación` (*Play Next*, inserta justo después del corte actual) y `Añadir al final` (*Add to Queue*, al final de la sesión).
* **Protección de sesión manual:** Si el oyente armó una cola manual activa y toca iniciar un disco distinto o un *Hilo de Estudio*, ofrecer confirmación breve o guardado automático de la cola previa.
* **Descubribilidad visible:** Todo gesto rápido (*swipe-to-queue*, gesto horizontal en el Mini-Player) tiene siempre su equivalente explícito a la vista en la **Hoja de Acciones (`•••`)**.
* **Higiene de Playlists:** Búsqueda interna dentro de cada playlist, ordenamiento rápido (fecha, artista, álbum, duración) e **indicador visual discreto** que avisa si un corte ya pertenece a esa playlist antes de duplicarlo.

### 5.3 Matriz Completa de Estados Interactivos

| Estado | Botón Primario (Bermellón) | Botón Secundario / Fila | Navegación / Íconos |
| :--- | :--- | :--- | :--- |
| **`Default`** | Fondo `accent.vermilion`, tinta `ink.onAccent` (`#120F0C` oscuro / `#FCFAF6` claro). | Fondo transparente o `bg.surface-1`, tinta `ink.primary`. | Tinta `ink.secondary`. |
| **`Pressed`** | Contracción `scale 0.975` + oscurecimiento sutil ($-6\%$ en Oklab). Cero `Ripple` blanco. | Transición cálida a `bg.surface-2` ($120\text{ ms}$). | Relleno suave rectangular $4\text{ dp}$ en `bg.surface-2`. |
| **`Focused`** *(Teclado / D-Pad / TalkBack)* | Anillo exterior nítido de $2\text{ dp}$ en `border.strong` (separación $2\text{ dp}$). | Anillo exterior de $2\text{ dp}$ en `border.strong`. | Anillo de foco de $2\text{ dp}$ en `border.strong`. |
| **`Disabled`** | Fondo `bg.surface-2`, tinta `ink.muted`. | Tinta `ink.muted` al $55\%$, sin háptica. | Tinta `ink.muted` al $45\%$. |
| **`Loading / Buffering`** | Pulso horizontal cálido dentro del botón o *El Surco* (cero spinner). | Esqueleto tonal cálido respirando entre `surface-1` y `surface-2`. | Transición sin saltos de layout. |
| **`Active / Selected`** | — | Pista sonando: título en `accent.vermilion.tx` + micro-barra izquierda $2\text{ dp}$ Bermellón. | Tinta `ink.primary` + micro-trazo Bermellón. |

### 5.4 Los 10 Íconos Propios ($24 \times 24\text{ dp}$ Vector Drawables)
Trazo constante de $1.75\text{ dp}$, remates rectos (`square`) y vértices nítidos (`miter`), heredando el ángulo de $33^\circ$ donde corresponde. Prohibido dibujar casetes, vinilos o notas musicales:
1. **Escuchar (Play)** · 2. **Pausa** (barras de magnetófono) · 3. **Guardar en Estante** (repisa con discos; erradica el corazón) · 4. **A Continuación** (tres trazos con indicador de turno) · 5. **Repetir** (bucle rectangular) · 6. **Aleatorio** (cruce a $33^\circ$) · 7. **Libreto & Letras** (funda desplegable) · 8. **Ruta de Señal / Lossless** (pulso limpio de rango dinámico) · 9. **Compartir (Tarjeta Obi)** (cuadrado con faja lateral y flecha de salida) · 10. **Corte Directo** (octógono verificado en salvia).

---

## 6. Identidad Verbal Calibrada y Diccionario Bilingüe (`strings.xml`)

**Voz y tono:** Anfitrión sereno de una sala de escucha + editor conciso de *MUBI Notebook*. Segunda persona clara, cero signos de exclamación promocionales, cero adulación algorítmica y cero etiquetas ambiguas (`Anotar escucha` en lugar de `Log`).

### 6.1 Tabla de Traducción de Interfaz (ES / EN)

| En Spotify (Eliminar) | En CUT 33 (Español) | En CUT 33 (Inglés) | Función en Producto |
| :--- | :--- | :--- | :--- |
| Home | **La Sala** | **The Room** | Pestaña 1 (paridad Android Auto) |
| Search / Browse | **Catálogo** | **Catalog** | Pestaña 2 |
| Your Library | **Tu Estante** | **Your Shelf** | Pestaña 3 (paridad Android Auto) |
| Recently Played | **Diario** *(Diario de Escucha)* | **Diary** *(Listening Diary)* | Pestaña 4 (paridad Android Auto) |
| Log *(ambiguo)* | **Anotar escucha** | **Note Listen** | Acción explícita en Diario (cero confusión con *Rate*) |
| Made For You / Daily Mix | **Selección de la Casa** | **House Selection** | Siempre firmada por un humano real |
| Liked Songs | **Cortes Guardados** | **Saved Cuts** | Colección rápida de canciones sueltas |
| Playlist | **Playlists** *(modo opcional: Secuencia)* | **Playlists** *(optional: Sequence)* | Libre por defecto; Cara A/B opcional |
| Album | **Álbum** *(código `C33·0001` en ficha)* | **Album** *(code `C33·0001` in strip)* | Natural al hablar; densidad en el detalle |
| Song / Track | **Corte** | **Cut** | Conecta el habla diaria con la marca |
| Play (Album CTA) | **Escuchar Álbum** *(o **Escuchar**)* | **Play Album** *(or **Play**)* | Claro, cálido y directo en $1$ toque |
| Queue / Up Next | **A Continuación** | **Up Next** | Cola explícita no destructiva |
| Artist Page | **Artista** | **Artist** | Sin títulos burocráticos |
| Monthly Listeners | **Discografía · En Estantes** *(discreto)* | **Discography · Shelved** *(subtle)* | Cero vanidad numérica |
| Verified Artist | **Corte Directo** | **Direct Press** | Procedencia humana verificada |
| Show Credits | **Créditos** | **Credits** | Abiertos en primer plano y clicables |
| Canvas + Lyrics | **Libreto & Letras** | **Liner Notes & Lyrics** | Hereda polaridad nocturna + toggle papel |
| Share | **Compartir** *(despliega Tarjeta Obi)* | **Share** *(opens Obi Card)* | Acción obvia, artefacto inolvidable |
| Song Radio / Autoplay | **Hilo de Estudio** | **Studio Thread** | Vínculos reales + *Guest Mix* no destructivo |
| Audio Quality Badge | **Ruta de Señal** | **Signal Path** | Transparencia total del flujo hasta el DAC |
| Countdown Page (3k gate) | **Primera Tirada** | **First Pressing** | Kit de estreno abierto desde $0$ oyentes |
| Wrapped | **Anuario de Estante** + **Resumen Semanal** | **Shelf Almanac** + **Weekly Recap** | Editorial coleccionable sin gamificación |

### 6.2 Microcopy Completo de Producción (Bilingüe ES + EN)

| Contexto Real | Copy Oficial (Español) | Copy Oficial (Inglés) |
| :--- | :--- | :--- |
| **Onboarding 1** | *Música entera, sin ruido alrededor.* — Escucha discos de principio a fin, conoce a quienes los hicieron y guarda solo lo que merece quedarse en tu estante. | *Whole records, without the noise.* — Listen to albums front to back, see who made them, and keep only what belongs on your shelf. |
| **Onboarding 2** | *Curado por personas con nombre.* — Detrás de cada selección hay un músico, un productor o una disquería. Cero relleno sintético. | *Curated by named people.* — Behind every pick is a musician, producer, or record shop. Zero synthetic filler. |
| **Onboarding 3** | *Elige cuatro discos para tu atril.* — Así empieza tu sala. Puedes rotarlos cuando quieras. | *Place four records on your stand.* — That is how your room begins. Swap them anytime. |
| **Placeholders de búsqueda** | `Busca un álbum, sello, productor o año…` / `Prueba "Blue Note", "Nigel Godrich" o "1973"…` / `¿Quién tocó la batería en ese disco?` | `Search an album, label, producer, or year…` / `Try "Blue Note", "Nigel Godrich", or "1973"…` / `Who played drums on that record?` |
| **Estado vacío — Estante** | *Tu estante está vacío.* — Guarda tu primer álbum o abre el Catálogo para empezar tu colección. | *Your shelf is empty.* — Save your first album or open the Catalog to begin your collection. |
| **Estado vacío — Diario** | *Todavía no hay discos en tu diario.* — Completa un álbum o anota una escucha en vinilo o concierto para empezar tu archivo personal. | *No records in your diary yet.* — Finish an album or note a vinyl or live listen to start your personal archive. |
| **Búsqueda sin resultados** | *No encontramos «{query}» en el catálogo.* — Prueba buscar por sello discográfico, productor o año de edición. | *No match for "{query}" in the catalog.* — Try searching by record label, producer, or release year. |
| **Sin conexión / Offline** | *Señal interrumpida.* — Tus discos descargados siguen listos en Tu Estante. Reintentando en silencio. | *Signal interrupted.* — Your downloaded records remain ready on Your Shelf. Reconnecting quietly. |
| **Buffering en red lenta** | *Cargando audio íntegro…* | *Loading lossless stream…* |
| **Bluetooth / Auriculares desconectados** | *Salida de audio desconectada. Reproducción en pausa.* | *Audio output disconnected. Playback paused.* |
| **Pista no disponible (derechos)** | *Este corte no está disponible en tu región por licencia del titular.* | *This cut is unavailable in your region under rights-holder licensing.* |
| **Descarga Offline** | *Guardando en tu dispositivo ({percent}%)* $\to$ *Disponible sin conexión.* | *Saving to device ({percent}%)* $\to$ *Available offline.* |
| **Confirmación de cola activa** | *Tienes {n} cortes en A Continuación.* — ¿Reemplazar la cola actual o reproducir después? | *You have {n} cuts in Up Next.* — Replace current queue or play next? |
| **Aviso Ruta de Señal (Cast)** | *Enviando vía Google Cast ($\le$ 24-bit/96 kHz). La reproducción gapless y EBU R128 se desactivan en el receptor.* | *Casting via Google Cast ($\le$ 24-bit/96 kHz). Native gapless and EBU R128 are bypassed on the receiver.* |
| **Notificaciones** | *Solo lanzamientos nuevos de artistas que sigues (y tu Resumen Semanal opcional cada lunes).* — Cero rachas, cero anuncios. | *Only new releases from artists you follow (plus your optional Monday Weekly Recap).* — Zero streaks, zero promos. |

---

## 7. Rituales Propietarios, Viralidad Calibrada y Retención (v7.0)

1. **Tarjeta Obi v7.0 (Jerarquía Horizontal en Stories + Web Listening Card):**
   * **Lienzo exacto:** Exportación nativa $9:16$ ($1080 \times 1920\text{ px}$) con todo contenido esencial inscrito en la **zona segura central del $60\%$** (dejando $\sim 250\text{ px}$ libres arriba y abajo para la UI de Instagram Stories) y variante $4:5$ para feed. Exportación en Android mediante `FileProvider` + `ShareSheet`.
   * **Orientación respaldada por seguimiento ocular:** La **banda Obi vertical izquierda** sobrevive exclusivamente como firma gráfica y soporte de metadatos periféricos ultra-breves en mayúsculas (`CAT. 042 · 1973 · FLAC`). **TODA la jerarquía primaria** —carátula $1:1$ intacta ($0\text{ dp}$), **Título del Álbum**, **Artista**, **cita de $1$ línea del Diario o verso de letra** (hasta $140$ caracteres en **Newsreader**) y **Monograma `33`**— se compone al **$100\%$ en horizontal ($0^\circ$)**.
   * **Puente sin registro (*Web Listening Card*):** Todo enlace compartido abre una página ligera sin login con **previsualización real de audio de $30\text{ s}$**, créditos completos y apertura directa al segundo exacto si se compartió un verso.
2. **Diario de Escucha — Modelo de Dos Capas + Físico + *Ghost Mode*:**
   * **Capa 1 (Telemetría de Corte):** Un corte cuenta como escuchado si dura $> 30\text{ s}$ y se reproduce $\ge 50\%$ o $4\text{ minutos}$ (lo que ocurra antes).
   * **Capa 2 (Asiento Automático de Álbum):** Un álbum se registra automáticamente en el Diario al completar **$\ge 70\%$ de las pistas elegibles o duración de su *Edición Canónica*** (ignorando discos extra *Deluxe / Super Deluxe*) dentro de una **ventana móvil de $24\text{ horas}$**.
   * **Cero interrupción + Escucha Física + Privacidad:** Al completarse, la entrada aparece silenciosamente lista en *Diario* (sin pop-ups sobre el silencio final del disco) con el botón **`Anotar escucha`**. Admite registro manual con sello de formato (**Vinilo / CD / En vivo**) y **Ghost Mode / privacidad activada por defecto**.
3. **Kit de Primera Tirada (*First Pressing Kit* — Abierto desde $0$ Oyentes):**
   * *Tarjeta de Aviso de Prensado ($9:16$ + Web Card):* fragmento real de $30\text{ s}$ del máster elegido por el autor (jamás clip mudo), nota autoral ($\le 140$ caracteres) y reserva en $1$ toque a *Tu Estante*.
   * *Tarjeta de Créditos Compartible ($9:16$):* pone en tipografía protagonista a productores, ingenieros, diseñador de portada, estudio y músicos de sesión.
   * *Sello Numerado de Primera Tirada (primeras $72\text{ h}$):* timbre editorial permanente (`PRIMERA TIRADA #047`) para oyentes verificados en las primeras $72\text{ horas}$ del estreno.
4. **Resumen Semanal (*Top 6 Álbumes*) + Anuario de Estante:** Lámina editorial $9:16$ semanal con notificación escalonada opt-in los lunes, consolidada anualmente en el **Anuario de Estante**.
5. **El Atril de Cuatro:** Tus $4$ discos en rotación presiden *La Sala* y tu perfil en grilla $2 \times 2$ sin cajas, reproducibles en $1$ toque.
6. **Créditos Navegables + El Armario de 5 Cortes:** Productores, ingenieros y músicos clicables al pie de cada disco + $5$ discos elegidos a mano por cada artista en su perfil.
7. **Prueba de Imprenta (*White-Label*):** Demos y tomas alternativas bajo funda `#FCFAF6` numerada (`TP·019/250`) + **Curación "Omakase" Humana** (sesiones continuas firmadas por residentes y disquerías).

---

## 8. Plano Completo de Pantallas y Superficies (Teléfono, Acciones, Ajustes y $\ge 600\text{ dp}$)

Navegación fija de **4 destinos** (`La Sala` · `Catálogo` · `Tu Estante` · `Diario`) con pilas independientes, paridad $1:1$ con `NavigationRail` y Android Auto, y **Mini-Reproductor** acoplado encima (`bg.elevated`, portada $44 \times 44\text{ dp}$ a $0\text{ dp}$ + guarda $0.5\text{ dp}$, línea bermellón de $2\text{ dp}$ arriba, botón Play/Pausa $48 \times 48\text{ dp}$ y gesto horizontal sobre el título). **Regla de insets:** el relleno inferior de las listas jamás depende de la presencia condicional del Mini-Player.

### 8.1 `La Sala` (Inicio)
* *Eliminar:* carruseles algorítmicos infinitos, rectángulos redondeados, botones verdes flotantes y píldoras de filtro.
* *Construir:* cabecera tranquila con **Wordmark `CUT 33`** + **Ajustes** y conmutador rápido *Sala / Papel*; Bloque 1 **"En tu Atril"** ($2 \times 2$ sin cajas, portadas $0\text{ dp}$ + guarda $0.5\text{ dp}$, botón Play de $1$ toque debajo de cada funda); Bloque 2 **"Selección de la Casa"** (un álbum curado sobre `bg.surface-1` sin borde con $2$ líneas en **Newsreader** firmadas por su curador); Bloque 3 **"Recién Publicados"** (cronológico puro de artistas seguidos) y acceso sobrio a **Sesiones Humanas / Mixtapes de Residentes**.

### 8.2 `Álbum` (Faja Obi Horizontal Acotada + Repertorio Clásico)
* *Eliminar:* degradado chillón, Shuffle dominante, conteo de reproducciones y créditos escondidos.
* *Construir:* halo *Ambient Bleed* *edge-to-edge*; en teléfonos ($< 600\text{ dp}$), portada $1:1$ protagonista + **Faja Obi horizontal limpia al ras del borde inferior** con **tope estricto de $56\text{--}64\text{ dp}$ al $100\%$** (salto limpio a $2$ líneas al $200\%$, cero scroll horizontal interno) llevando trazo bermellón izquierdo + `C33·0108 · 1973 · SELLO · 24/96`; barra de acción con CTA **Escuchar Álbum** (o **Escuchar** en single) en Bermellón `#F26537` + tinta `#120F0C` y acciones secundarias (*Estante, Compartir, Descargar, `•••`*); tracklist con filas $\ge 56\text{ dp}$, divisores `CARA A / CARA B` en LPs o agrupación `Obra / Movimientos` en clásica, indicador de pertenencia a playlist y bloque abierto de **Créditos clicables** al pie.

### 8.3 `El Escenario` (Now Playing Full-Screen + Polaridad Inteligente en Libreto)
* *Eliminar:* *Canvas* en bucle, tarjetas promocionales, `Slider` redondo y salto forzado a fondo blanco de noche.
* *Construir:* atmósfera viva de $3$ capas (*Ambient Bleed* + micro-grano $2\%$–$3\%$); portada $1:1$ conectada desde el Mini-Reproductor vía `SharedTransitionLayout` raíz (con `placeholderMemoryCacheKey` en Coil 3) y *Predictive Back* acotado; cabecera limpia (`Colapsar` · nombre del álbum · insignia clicable **Ruta de Señal** `FLAC 24/96` en `accent.brass` · `•••`); scrubber **El Surco** ($2\text{ dp} \to 6\text{ dp}$, hitbox $48\text{ dp}$, píldora flotante anti-oclusión, $\pm 10\text{ s}$ y opción *Seekprint*); controles limpios (`Aleatorio · Anterior · Play/Pausa 4 dp Bermellón · Siguiente · Repetir` + botón **Cast / Output Switcher** integrado vía `MediaRouteButton`); selector inferior de $3$ modos: **`Atril`** · **`Libreto & Letras`** (hereda la polaridad activa —*Tinta Nocturna* en sesión oscura o *Papel Algodón* en sesión clara— con **interruptor persistente de $1$ toque en cabecera** y transición suave de $250\text{--}300\text{ ms}$ actualizando `WindowInsetsControllerCompat`) · **`A Continuación`** (cola reordenable, transparente y no destructiva).

### 8.4 `Artista`
* Retrato editorial rectangular ($0\text{ dp}$), sello salvia `CORTE DIRECTO`, botón **Seguir Obra**, metadatos sobrios sin "oyentes mensuales", **Discografía Cronológica de Álbumes** al frente (pestañas secundarias: *Singles y EPs*, *Pruebas de Imprenta*, *Créditos* y *Primera Tirada* activa si hay estreno), más **El Armario del Artista** ($5$ discos elegidos a mano). Desambiguación estricta de artistas homónimos.

### 8.5 `Catálogo` (Búsqueda + Exploración Humana)
* Buscador instantáneo de foco inmediato arriba agrupando **Álbumes · Obras Clásicas · Artistas · Cortes · Sellos · Créditos**, seguido por **Sellos de Culto**, **Décadas**, **Hilos de Estudio** y **Residentes / Disquerías**.

### 8.6 `Tu Estante` + `Diario`
* En **Tu Estante:** pestañas limpias (`Álbumes · Cortes Guardados · Playlists · Descargados`) con **gestor de descargas *offline* de primera clase** (progreso real, estado de verificación local, filtro instantáneo sin red), búsqueda y ordenamiento dentro de playlists, y conmutador **Vista Portadas / Vista Lomos**.
* En **Diario:** línea temporal mes a mes de álbumes completados (Modelo de Dos Capas) + botón explícito **`Anotar escucha`** (para discos físicos Vinilo/CD o conciertos), acceso al **Resumen Semanal (*Top 6*)** e indicador discreto de estado **Ghost Mode**.

### 8.7 Hoja de Acciones / Menú Contextual (`•••`)
Modal Bottom Sheet sobre `bg.elevated` con bordes superiores de **$8\text{ dp}$**, asa $32 \times 3\text{ dp}$ en `border.strong`, cabecera compacta ($40 \times 40\text{ dp}$ + código `C33`) y filas de $52\text{ dp}$ en $3$ grupos separados por filetes `border.subtle`:
1. *Reproducción (No Destructiva):* `Reproducir a continuación` · `Añadir al final de A Continuación` · `Iniciar Hilo de Estudio`.
2. *Colección y Memoria:* `Guardar en Tu Estante` · `Añadir a Playlist` *(muestra si ya está)* · `Descargar sin conexión` · `Anotar escucha en Diario`.
3. *Obra y Salida:* `Ir al Álbum` · `Ir al Artista` · `Ver Créditos` · `Ruta de Señal` · `Compartir (Tarjeta Obi)`.

### 8.8 Pantalla de Ajustes (Control de Estudio)
Lista limpia sobre `bg.canvas` en $5$ capítulos:
1. **Apariencia y Lectura:** Tema (`Listening Room` / `Sleeve Papel` / `Seguir sistema`) · Polaridad de Libreto (`Heredar tema` / `Siempre Papel` / `Siempre Nocturno`) · Ícono de app (`Oscuro` / `Sleeve Edition`) · Atmósfera (*Ambient Bleed* y micro-grano).
2. **Audio y Reproducción:** Calidad Wi-Fi / Datos (`FLAC 24/96`, `FLAC 16/44.1`, `AAC 320`) · Reproducción *Gapless* (siempre activa en álbumes) · Normalización EBU R128 (`Por Álbum` / `Por Corte` / `Desactivada`) · **Sweet Fades** (opcional solo para Playlists y Radios, $5\text{--}30\text{ s}$ por envolvente de sonoridad; jamás en álbumes) · **Modo Directo USB (Android 14+ opt-in)** con vista de **Ruta de Señal** · Scrubber **Seekprint** (micro-onda opcional) · *Sonic Logo* (*Opt-In*).
3. **Privacidad y Diario:** **Ghost Mode** (activo por defecto) · Registro automático de álbumes ($\ge 70\%$ Edición Canónica en $24\text{ h}$) · Notificación de **Resumen Semanal** (lunes, opt-in).
4. **Colección y Offline:** Gestión transparente de descargas *offline*, límite de caché y **Exportar Tu Estante y Diario** (JSON/CSV en $1$ toque).
5. **Notificaciones:** Interruptor único `Lanzamientos nuevos de artistas que sigues` (cero promociones).

### 8.9 Diseño Adaptativo Obligatorio Android 16 (`targetSdk 36`, $\ge 600\text{ dp}$)
En Android 16 el sistema ignora bloqueos de orientación y `resizeableActivity = false` en toda pantalla $\ge 600\text{ dp}$. La app implementa nativamente `WindowSizeClass`:
* **`Compact` ($< 600\text{ dp}$):** `NavigationSuiteScaffold` en barra inferior de $58\text{ dp}$ + Faja Obi horizontal + *El Escenario* vertical.
* **`Medium` ($600\text{--}839\text{ dp}$, Landscape / Foldables):** Conmutación automática a **`NavigationRail` vertical de $72\text{ dp}$** (micro-trazo Bermellón vertical izquierdo, cero píldora); *El Escenario* en $2$ columnas (portada $1:1$ + controles/Libreto a la derecha), verificando que ningún control cruce la bisagra en plegables.
* **`Expanded` ($\ge 840\text{ dp}$, Tablets / Escritorio):** `NavigationRail` + `NavigableListDetailPaneScaffold` (o `ListDetailSceneStrategy` en Navigation 3) con vista de *Álbum* en $2$ paneles fijos y panel derecho opcional para *A Continuación* o *Libreto*.

---

## 9. Ingeniería Android 16, Audio Media3 `1.11.1+`, Android Auto, Cast y Física

### 9.1 Guardrails Críticos de Compose, Navigation, Coil 3 y Edge-to-Edge (`targetSdk 36`)
* **Edge-to-Edge sin escape (Android 16):** Centralizar `WindowInsets` emparejando siempre el consumo (`consumeWindowInsets` o `WindowInsetsRulers`) para impedir doble padding con teclado (`imePadding`) en buscador y Diario; aplicar insets a listas mediante `contentPadding`; validar navegación por gestos y barra clásica de 3 botones; actualizar iconos de barra de estado vía `WindowInsetsControllerCompat` al alternar tema oscuro/papel.
* **`SharedTransitionLayout` + *Predictive Back* sin fallos:** Colocar un **único `SharedTransitionLayout` envolviendo el contenedor raíz** (nunca dentro de grafos anidados); aplicar `skipToLookaheadSize` en títulos compartidos; aplicar `clip` siempre *después* del modificador compartido; elevar barras persistentes con `renderInSharedTransitionScopeOverlay`; jamás colocar `sharedBounds` en el título de una `CenterAlignedTopAppBar`; condicionar todo *pop* programático al estado `Lifecycle.State.RESUMED`; acotar `PredictiveBackHandler` exclusivamente a *El Escenario* y borradores abiertos del Diario; evaluar **Jetpack Navigation 3 (`NavDisplay`)**.
* **Coil 3 (`io.coil-kt.coil3`, v3.4+):** Enlazar obligatoriamente `placeholderMemoryCacheKey` entre miniaturas de grilla/Mini-Player y la portada en alta resolución para eliminar destellos en blanco.

### 9.2 Ingeniería de Audio Nivel Audiófilo sobre AndroidX Media3 `1.11.1+`
* **Gapless Real al Nivel de Muestra:** Fijar compilación **Media3 `1.11.1+`** (incluye el parche `32194bf` / issue `#3489` corrigiendo los $\sim 23\text{ ms}$ de relleno AAC/MP4 multiplexados por FFmpeg y el recorte LAME/Xing en MP3). Empaquetar streaming HLS/DASH exclusivamente en **fMP4 / CMAF** con `#EXT-X-INDEPENDENT-SEGMENTS` (descartar MPEG-TS y ADTS crudo), entregar *Lossless* en **FLAC**, validar alineamiento PCM con `TeeAudioProcessor` y acoplar **`DefaultPreloadManager`** compartiendo `SimpleCache`, `LoadControl` y `TrackSelector`.
* **Normalización EBU R128 Real (Sin `LoudnessEnhancer`):** Descartar `LoudnessEnhancer` y no depender solo de `LoudnessCodecController` (`#1806`). Implementar un **`BaseAudioProcessor` propio en PCM flotante de 32 bits** dentro de `DefaultRenderersFactory`, alimentado por metadatos ITU-R BS.1770-4 / EBU R128 (techo máximo $-1.0\text{ dBTP}$): aplica **Ganancia de Álbum** en discos completos, **Ganancia de Corte** en playlists/radios y se puentea automáticamente en Modo Directo USB.
* **Salida USB-DAC Directa Honesta (Android 14–16):** Modo opt-in que consulta `AudioManager.getSupportedMixerAttributes` y solicita `MIXER_BEHAVIOR_BIT_PERFECT` cuando el HAL AIDL del fabricante lo soporta, negocia frecuencia nativa mediante atributos preferidos en el resto de equipos, libera limpiamente el DAC al pausar o perder foco de audio y muestra siempre el estado real en **Ruta de Señal** (*Bit-Perfect USB* vs. *Mezclador OS*).

### 9.3 Android Auto y Conectividad Doméstica
* **Android Auto y AAOS (`MediaLibraryService`):** Promover `MediaSessionService` a **`MediaLibraryService`** con `automotive_app_desc.xml`:
  1. Árbol raíz espejo de **exactamente $4$ pestañas** (`La Sala`, `Tu Estante`, `Diario/Playlists`, `Descargas`) con íconos monocromos, servido **instantáneamente desde Room sin bloqueo de red** (`#2550`), usando `GRID_ITEM` para álbumes y `LIST_ITEM` para cortes.
  2. Acciones de voz estructuradas (**VC-1**) resolviendo `EXTRA_MEDIA_ALBUM`, `EXTRA_MEDIA_ARTIST`, `EXTRA_MEDIA_GENRE`, `EXTRA_MEDIA_PLAYLIST` y `EXTRA_MEDIA_TITLE` con tolerancia a errores.
  3. Salvaguardas contra distracción (**DD-1/DD-2**) detectando proyección vehicular vía `CarConnection` (`CONNECTION_TYPE_PROJECTION`) para bloquear reproducciones automáticas/alarmas y pausar al activar el micrófono.
  4. **Acción de $1$ toque en pantalla de conducción** vía `CommandButton` para guardar el álbum en *Tu Estante* o marcarlo para el Diario.
* **Conectividad Doméstica:**
  * **Fase 1 (MVP):** **`CastPlayer` unificado de Media3 `1.11+`** + **`CastParams`** conectado al **SystemUI Output Switcher** + **`MediaRouteButton`** en Compose, avisando honestamente en *Ruta de Señal* cuando Cast delega la reproducción ($\le 24\text{-bit}/96\text{ kHz}$, sin *gapless* ni DSP local).
  * **Fase 2 (Post-MVP):** **CUT 33 Cloud Session Sync** — sincronización en la nube de cola y posición activa entre Android, Web y Desktop.

### 9.4 Coreografía Física (`SpringSpec`), Háptica en 3 Niveles y *Sonic Logo*
* **6 Presets Amortiguados ($\zeta \in [0.83, 0.93]$, cero rebotes gomosos):**
  * `SwitchDetent` (Play/Guardar): `stiffness 520f`, `dampingRatio 0.84f` ($\sim 180\text{ ms}$).
  * `TabSnap` (Pestaña/Filtro): `stiffness 420f`, `dampingRatio 0.86f` ($\sim 220\text{ ms}$).
  * `StageSheet` (Abrir *El Escenario*): `stiffness 300f`, `dampingRatio 0.90f` ($\sim 320\text{ ms}$).
  * `ObiReveal` (Libreto/Menú/Obi): `stiffness 260f`, `dampingRatio 0.90f` ($\sim 360\text{ ms}$).
  * `FaderScrub` (*El Surco*): `stiffness 600f`, `dampingRatio 0.92f` ($\sim 140\text{ ms}$).
  * `AmbientFade` (*Ambient Bleed*): *FastOutSlowIn* ($650\text{ ms}$).
  *(Con animaciones del sistema desactivadas, sustituir toda traslación por fundido limpio de $120\text{ ms}$.)*
* **Háptica Nativa en 3 Niveles (consultando `VibratorManager` / `areAllPrimitivesSupported`):**
  * *Nivel 1 (Android 12+ LRA):* `PRIMITIVE_CLICK` ($0.75$) en Play/Pausa; doble pulso `PRIMITIVE_LOW_TICK` + `PRIMITIVE_TICK` ($+45\text{ ms}$) al Guardar; `PRIMITIVE_TICK` ($0.35$) en *El Surco*; `PRIMITIVE_THUD` ($0.55$) en Cara A $\to$ B; `PRIMITIVE_QUICK_RISE` ($0.40$) al abrir Libreto/Obi.
  * *Nivel 2 (Android 10–11 o sin primitivas):* degradar a `EFFECT_CLICK` y `EFFECT_TICK` vía `HapticFeedbackConstants`.
  * *Nivel 3 (motores ERM antiguos):* pulso breve solo en Play/Pausa y **silencio háptico total en scrubbing y transiciones**.
* **Superficies de Sistema y *Sonic Logo*:** Notificación/Lock Screen Media3 con portada limpia e ícono `Micro` (`33`); Widget Glance $4 \times 2$ (*Reproductor* o *Atril de Cuatro*); *Sonic Logo* acústico de $1.35\text{ s}$ estrictamente *opt-in* (micro-relé $1.8\text{ kHz}$ + quinta abierta `A2`/`E3` en piano de fieltro real + cola natural en madera a $-18.0\text{ LUFS}$, $\le -1.5\text{ dBTP}$).

---

## 10. Plan de Ejecución, Presupuestos de Rendimiento y Auditoría Final

### 10.1 Guardrails Arquitectónicos (Clean Architecture + Hilt + UDF)
* Preservar intactos `Retrofit2`, `OkHttp3` y el núcleo de dominio, promoviendo `MediaSessionService` a `MediaLibraryService` sobre **Media3 `1.11.1+`** con `BaseAudioProcessor` EBU R128, `DefaultPreloadManager` y `CastPlayer`.
* Toda lógica nueva (*Ambient Bleed*, Diario de Dos Capas, *Atril de Cuatro*, *Primera Tirada*, Ajustes) respeta estrictamente `domain / data / media / presentation` exponiendo `StateFlow` inmutables.
* XML restringido exclusivamente a ícono adaptativo (`background`, `foreground`, `monochrome`), `ic_stat_cut33` (`Micro`), `automotive_app_desc.xml`, `strings.xml` (ES/EN), `themes.xml` (`#120F0C`) y *Vector Drawables*.

### 10.2 Presupuestos de Rendimiento Innegociables
* **Arranque en frío (*Cold Start*):** $< 500\text{ ms}$ hasta el primer frame interactivo de *La Sala* en gama media.
* **Fluidez:** $0$ frames janky en `SharedTransitionLayout`, *Predictive Back* y scroll ($< 8.3\text{ ms}$ en $120\text{ Hz}$ / $< 16.6\text{ ms}$ en $60\text{ Hz}$).
* **Motor *Ambient Bleed*:** $< 12\text{ ms}$ por portada en `Dispatchers.Default` (solicitud Coil 3 $64 \times 64\text{ px}$ `allowHardware = false`) con caché LRU por `albumId`.
* **Memoria y caché Coil 3:** Tope de RAM del $20\%$–$25\%$ del heap, caché de disco de $250\text{ MB}$ y precarga de las siguientes $2$ portadas + `placeholderMemoryCacheKey` enlazado.
* **Respuesta de $1$ toque:** Feedback visual/háptico $< 80\text{ ms}$ e inicio de audio $< 250\text{ ms}$ sobre caché/preload caliente.

### 10.3 Migración en 4 Fases
1. **Fase 1 — Cimientos Android 16 y Purga:** `targetSdk 36`, *Edge-to-Edge* centralizado (`consumeWindowInsets` / `WindowInsetsRulers`), temas HEX/`Oklab` sin `surfaceTint` ni color dinámico OS, fuentes SIL OFL 1.1 en `res/font` validadas hasta $200\%$ y con diacríticos API 36, **Monograma Estructural `33` sin caja** + Wordmark ($3$ tallas ópticas), ícono adaptativo y `<monochrome>`, 10 íconos propios, `strings.xml` bilingüe v7.0 y componentes propietarios (Barra 4 tabs sin píldora, *El Surco* $2\text{ dp} \to 6\text{ dp}$ con hitbox $48\text{ dp}$ y píldora anti-oclusión, Portada con guarda $0.5\text{ dp}$, Matriz de estados).
2. **Fase 2 — Audio de Precisión, Luz Viva y Núcleo de Escucha:** Media3 `1.11.1+` (*gapless* fMP4/FLAC + `DefaultPreloadManager` + `BaseAudioProcessor` EBU R128 + Modo Directo USB opt-in + Ruta de Señal), *Ambient Bleed* Coil 3 hardware-safe, `SharedTransitionLayout` raíz único + `placeholderMemoryCacheKey` + *Predictive Back* acotado, refactorización de **`La Sala`**, **`Álbum`** (Faja Obi horizontal $\le 64\text{ dp}$ + obras clásicas), **`El Escenario`** (Libreto heredando polaridad + toggle papel $250\text{--}300\text{ ms}$), **Hoja de Acciones (`•••`)**, cola no destructiva, $6$ `SpringSpec` y háptica en $3$ niveles.
3. **Fase 3 — Exploración, Offline Sólido, Ajustes y Adaptatividad ($\ge 600\text{ dp}$):** **`Artista`**, **`Catálogo`**, **`Tu Estante`** (*Portadas / Lomos* + descargas *offline* sólidas + búsqueda/orden en playlists), **`Ajustes`** completos y adaptatividad `WindowSizeClass` (`NavigationSuiteScaffold` + `NavigableListDetailPaneScaffold`, seguro en bisagras de plegables).
4. **Fase 4 — Rituales Virales, Android Auto y Google Cast:** Entidades Room para **Diario de Dos Capas** (Edición Canónica $\ge 70\%$ en $24\text{ h}$ + manual físico + *Ghost Mode*) y **Atril de Cuatro**; **Tarjeta Obi v7.0** (horizontal $0^\circ$ en zona segura $60\%$ de $1080 \times 1920\text{ px}$ + *Web Listening Card* $30\text{ s}$); **Kit de Primera Tirada** desde $0$ oyentes + **Resumen Semanal (*Top 6*)**; promoción a **`MediaLibraryService`** para **Android Auto** ($4$ pestañas Room + voz VC-1 + `CarConnection` + guardado $1$ toque); **Media3 `CastPlayer` + Output Switcher** (Fase 1) y preparación de *Cloud Session Sync* (Fase 2); Widget Glance.

### 10.4 Auditoría Final en Dispositivo OLED Real (Mapeada $1$-a-$1$ a las 7 Leyes)
Antes de aprobar producción, prueba en un teléfono OLED con Android 15/16 (noche, sol directo, navegación de 3 botones y gestos, texto al $200\%$, teclado abierto, modo avión y rotación/tablet $\ge 600\text{ dp}$) y exige $7/7$:

1. **Test Ley I:** ¿Alguna portada tiene borde redondeado, control encima o se funde siendo negra/blanca? ¿Se truncan mal obras clásicas multimovimiento? $\to$ *Rechazar.*
2. **Test Ley II:** ¿Sobreviven cajas con bordes $1\text{ dp}$ rodeando discos o falla el *edge-to-edge* con doble padding sobre el teclado o bajo la barra de 3 botones? $\to$ *Rechazar.*
3. **Test Ley III:** ¿Aparece texto claro sobre Bermellón en oscuro, `ink.muted` sobre `surface-2` en Papel, o abrir el Libreto de noche dispara fondo claro sin pedirlo? $\to$ *Rechazar.*
4. **Test Ley IV:** ¿Se viola la frontera Sans/Serif/Mono, se cortan diacríticos al $200\%$, o aparece el título/artista rotado $90^\circ$ en la Tarjeta Obi? $\to$ *Rechazar.*
5. **Test Ley V:** ¿Queda rastro de píldora Material 3, `Slider` redondo, *ripple* blanco, pulgar tapando *El Surco*, parpadeo en `SharedTransitionLayout` ni un micro-ícono que parezca un documento doblado? $\to$ *Rechazar.*
6. **Test Ley VI:** ¿Hay saltos de $\sim 23\text{ ms}$ en discos *gapless*, se borra una cola manual sin aviso, falla la reproducción en modo avión o falla Android Auto / Cast? $\to$ *Rechazar.*
7. **Test Ley VII:** ¿Aparecen "oyentes mensuales" en cabecera, miente la *Ruta de Señal*, se omite un álbum *Deluxe* en el Diario o está desactivado *Ghost Mode* por defecto? $\to$ *Rechazar.*
