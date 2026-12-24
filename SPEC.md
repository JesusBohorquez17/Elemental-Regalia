# SPEC.md — Elemental Regalia (Fabric 1.21.4)

## 1. Visión General
**Elemental Regalia** (`modid`: `elemental_regalia`) es un mod RPG de equipamiento elemental para **Minecraft 1.21.4 (Fabric)**. Cada set combina una armadura cultural/temática con su arma insignia y su propio **estilo de combate**: al equipar las 4 piezas se desbloquea una **habilidad pasiva de set** y se habilita la **habilidad activa del arma**, creando un bucle de combate único por especialidad.

La arquitectura se construye sobre dos pilares modulares:
1. **`ElementalSetRegistry`**: Plantilla escalable para sets de armadura y sinergias elementales.
2. **`CombatStyleRegistry`**: Motor de combos, hitboxes direccionales, posturas y cadencias de ataque específicas según el arquetipo del arma (Samurái *Iaijutsu / Battōjutsu*, Vikingo, Lancero, Shinobi, etc.).

---

## 2. Entorno Técnico y Dependencias
* **Minecraft:** `1.21.4`
* **Mod Loader:** Fabric Loader + Fabric API
* **Java:** JDK 21
* **Mappings:** Mojang Official Mappings (`loom.officialMojangMappings()`)
* **Dependencias obligatorias:**
  * **GeckoLib 4** (Fabric 1.21.4): Armadura 3D (`GeoArmorRenderer`), Armas 3D (`GeoItemRenderer`), capa emisiva (`AutoGlowingGeoLayer`) y entidades VFX (`GeoEntity`).
  * **YetAnotherConfigLib (YACL):** Configuración editable en juego (daño, cooldowns, evasión, combos, densidad de partículas).
* **Dependencia de desarrollo / opcional en runtime:**
  * **Mod Menu:** Acceso a la configuración de YACL.
* **Referencias visuales:** Ubicadas en `docs/references/` (usadas por Blockbench MCP y generación de texturas).

### Reglas críticas de Minecraft 1.21.4
1. **Descriptores de ítems obligatorios:** Todo ítem registrado debe incluir su archivo JSON en `assets/elemental_regalia/items/<id>.json` apuntando al modelo correspondiente.
2. **Armaduras mediante `EquipmentAsset`:** Usar `ArmorMaterial` vinculado a un `ResourceKey<EquipmentAsset>` (en `assets/elemental_regalia/equipment/`) y `DataComponents.EQUIPPABLE`.
3. **Renderizado basado en `EntityRenderState`:** Extraer cualquier estado del jugador necesario para el render (cargas de Ráfaga, índice de combo, estado envainado/desenvainado para `katana_saya`, postura de guardia) dentro de `extractRenderState()`, sin acceder directamente a `Player` durante `render()`.

---

## 3. Arquitectura Modular del Mod
Paquete base: `com.elementalregalia`

* `registry/` — `ModItems`, `ModArmorMaterials`, `ModEntities` (VFX), `ModCreativeTabs`, `ModParticles`, `ModAttachments`, `ModNetworking`.
* `core/set/` — `ElementalSet` (detección de set completo, pasivas y validación de activas) y `SetTracker`.
* `core/combat/` — Motor de Estilos de Combate:
  * `CombatStyle` (postura en reposo/guardia, estado de envainado opcional, secuencia de `AttackStep`, ventana de reseteo de combo).
  * `AttackStep` (tipo de barrido, ángulo, alcance, multiplicador de daño/empuje, ángulo del arco VFX, sonido y pose).
  * `CombatStyleHandler` (detección de barrido en servidor por geometría de arco/cono y avance de combo sincronizado).
* `set/wind/` — Primer set completo (Viento / Ronin):
  * `WindRoninArmorItem`, `TyphoonWhisperItem`, `GaleCoreItem`.
  * `IaijutsuCombatStyle` (implementación del estilo *Iaijutsu / Battōjutsu* de una sola katana).
  * `WindRoninMechanics` y `CycloneSlashHandler`.
* `client/` — Renderers de GeckoLib (`WindRoninArmorRenderer`, `TyphoonWhisperRenderer`, `CycloneVfxRenderer`), Mixins de pose en `PlayerModel` / `ItemInHandRenderer`, `ElementalHudOverlay` y sync de estado.
* `config/` — `ModConfig` (YACL + Mod Menu).

---

## 4. Sistema de Estilos de Combate por Arma (`CombatStyleEngine`)

### 4.1 Mecánica Base del Motor
* **Cadena de Combos (`comboIndex`):** Al atacar dentro de la ventana de combo (`24 ticks` / `1.2s`), avanza al siguiente `AttackStep`; si expira, reinicia al paso 0.
* **Geometría de Hitbox por Paso:**
  * `HORIZONTAL_SWEEP` / `DIAGONAL_SLASH`: Barrido en arco que golpea múltiples objetivos dentro del ángulo y alcance definidos.
  * `OVERHEAD_CLEAVE`: Corte vertical pesado/limpio con alto daño focalizado.
  * `THRUST`: Caja estrecha y larga de alta precisión.
* **Posturas y Animaciones (Cliente):** Mixins ligeros en `PlayerModel` e `ItemInHandRenderer` para reflejar la guardia a dos manos y el ángulo de cada corte, sincronizados con el arco VFX direccional.

### 4.2 Estilo del MVP: Samurái — *Iaijutsu / Battōjutsu* (Una Sola Katana)
Inspirado en la tradición clásica japonesa (*Musō Jikiden Eishin-ryū*): precisión letal al desenvainar y cortes fluidos a dos manos (*Chūdan-no-kamae*).

* **Ciclo de Envainado (*Nōtō* / *Battō*):**
  * Tras `3 segundos (60 ticks)` fuera de combate sin atacar (o al cambiar a la katana), el personaje realiza una breve sacudida de hoja (*Chiburi*) y **envaina la katana en la funda `katana_saya`** de la cintura.
  * Mientras está envainada, el modelo en mano se oculta (la mano reposa cerca de la empuñadura en la cintura) y la empuñadura aparece dentro de `katana_saya`.
  * El primer ataque ejecutado desde el estado envainado activa **Desenvaine Relámpago (*Battō*)**: `+20%` de daño, `+0.5` bloques de alcance extra y genera `+1` carga adicional de Ráfaga si impacta.
* **Postura en combate:** Agarre a dos manos en guardia media (*Chūdan-no-kamae*) mientras la katana está desenvainada.
* **Ventana de combo:** `24 ticks (1.2s)`.
* **Secuencia de 4 golpes:**
  1. **Paso 1 — *Nukitsuke* (Corte Horizontal de Apertura / Desenvaine):** `1.0x` daño (`1.2x` si sale desde envainado *Battō*) | Arco `135°` | Corte horizontal veloz de izquierda a derecha que abre el combate.
  2. **Paso 2 — *Kesagiri* (Corte Diagonal Descendente):** `1.05x` daño | Arco `120°` | Corte diagonal limpio de hombro derecho a cadera izquierda.
  3. **Paso 3 — *Gyaku-Kesagiri* (Corte Diagonal Ascendente):** `1.10x` daño | Arco `120°` | Corte ascendente inverso que mantiene el impulso y desestabiliza.
  4. **Paso 4 — *Kirioroshi* (Corte Vertical / Remate de Viento):** `1.35x` daño | `OVERHEAD_CLEAVE` + onda de aire frontal (`+0.5` alcance) | Corte vertical descendente con ráfaga ascendente (`vy = 0.35`) que eleva a los objetivos para encadenar *Ejecución Aérea*.

### 4.3 Escalabilidad para Futuros Arquetipos (Referencia de Diseño)
* **Vikingo (Hacha de Guerra / Doble Hacha):** Combos pesados con `OVERHEAD_CLEAVE`, ruptura de escudos y empuje brutal.
* **Monje Guerrero / Lancero (Naginata / Yari):** Alternancia entre `THRUST` de largo alcance y barridos amplios de control de espacio.
* **Shinobi (Dagas / Kunai):** Cadena rápida de corto alcance con desplazamiento lateral y críticos por la espalda.

---

## 5. Primer Set (MVP): Atuendo del Ronin del Vendaval
* **Elemento:** Viento / Tempestad (*Kaze*).
* **Tier de progresión:** Equivalente a Diamante / Pre-Netherite (perfil ágil *Glass Cannon*).

### 5.1 Ítems y Estadísticas

#### Armadura (`WindRoninArmorItem`)
* **Defensa total:** `17` | **Dureza:** `1.0` por pieza (`4.0` total) | **Resistencia al empuje:** `0.0` | **Encantabilidad:** `15`.

| ID del ítem | Nombre | Slot | Defensa | Durabilidad | Atributo base extra |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `wind_ronin_helmet` | Sombrero Kasa del Vendaval | Cabeza | 3 | 363 | — |
| `wind_ronin_chestplate` | Kimono de Combate | Pecho | 7 | 528 | — |
| `wind_ronin_leggings` | Hakama del Céfiro | Piernas | 5 | 495 | `+5%` Velocidad de movimiento |
| `wind_ronin_boots` | Sandalias Tabi del Vendaval | Pies | 2 | 429 | `+5%` Velocidad de movimiento |

#### Arma (`TyphoonWhisperItem`)
* **ID:** `typhoon_whisper` | **Nombre:** Katana *Susurro de Tifón*
* **Estilo de combate:** `IaijutsuCombatStyle`
* **Daño base:** `7.5` | **Velocidad de ataque:** `1.9` | **Alcance extra:** `+0.5` bloques (`ENTITY_INTERACTION_RANGE`) | **Durabilidad:** `1650`.

#### Material clave (`GaleCoreItem`)
* **ID:** `gale_core` | **Nombre:** Núcleo de Vendaval
* **Receta base:** 1 Diamante central + 4 Varas de Breeze (`breeze_rod`) en cruz + 4 Cargas de Viento (`wind_charge`) en esquinas.

---

### 5.2 Habilidades y Sinergia de Combate

#### Pasiva del Set Completo (4/4 piezas): *Flujo del Vendaval*
1. **Paso Ligero:** Modificador `+15%` `movement_speed` + inmunidad total a `DamageTypes.FALL` (si `fallDistance > 3.5f`, dispara anillo de partículas blancas y SFX de viento).
2. **Cargas de Ráfaga (`gustCharges`: 0 a 5):**
   * `+1` carga por golpe certero con `typhoon_whisper` (ataque cargado `>= 75%`; `+2` si el impacto proviene de un desenvaine *Battō*).
   * Decaimiento: tras `8s (160 ticks)` sin golpear, pierde `1` carga cada `2s (40 ticks)`.
   * Bonos: `+8%` velocidad de ataque por carga (máx. `+40%`) y `+5%` probabilidad de desvío/esquiva (*Ukenagashi*) por carga (máx. `25%`, solo daño físico y proyectiles). Al activarse, anula daño y empuje con chispa cian y SFX de ráfaga metálica.
3. **Salto en el Aire (Doble Salto):** Al pulsar `Jump` en el aire, consume `1` carga vía `AirJumpPayload` (C2S), reinicia `fallDistance = 0` e impulsa (`vy = 0.62`, empuje horizontal `0.25`).

#### Activa del Arma (Click Derecho): *Tajo de Ciclón*
* **Requisitos:** Set completo equipado + `typhoon_whisper` en mano principal.
* **Cooldown:** `6s (120 ticks)` (configurable en YACL).
* **Fases:**
  1. **Postura *Iai* (`0–4 ticks` / `0.2s`):** El jugador envaina la hoja en `katana_saya` (si ya estaba envainada, el tiempo de preparación se reduce a `2 ticks` / `0.1s`), se ralentiza brevemente y emite el chasquido metálico de la guarda (*Koiguchi*).
  2. **Dash (`4–7 ticks` / `0.15s`):** Desenvaine y desplazamiento de `7` bloques en línea recta con raycast seguro (`ClipContext`), invulnerabilidad durante el dash + `5 ticks` extra, atravesando entidades en radio `1.8` (`4.0` daño físico + `vy = 0.35`).
  3. **Estallido Retardado (`+10 ticks` / `0.5s` si tenía `N >= 1` cargas):** Consume todas las cargas (`N`), invoca `cyclone_tornado` y cortes `wind_slash_arc` a lo largo de la trayectoria, inflige `2.5 * N` de daño elemental y aplica `Levitation III` por `16 ticks (0.8s)`.

#### Pasiva del Arma: *Ejecución Aérea*
* `+35%` de daño final contra enemigos en el aire (`!target.onGround() && !target.isInWater()`).

---

### 5.3 Estado del Jugador y Networking
* **Attachment (`RoninPlayerData`):** `gustCharges`, `lastCombatTick`, `comboIndex`, `lastAttackTick`, `isSheathed`, `sheathingTicks`, `dashTicksRemaining`, `invulnerableTicks`.
* **Paquetes (`CustomPacketPayload`):**
  * `SyncCombatStatePayload` (S2C): Sincroniza cargas, paso de combo (0–3), estado envainado (`isSheathed`), preparación *Iai* y dash.
  * `AirJumpPayload` (C2S): Solicita doble salto aéreo.
  * `SpawnWindSlashVfxPayload` (S2C): Dispara arcos de corte direccionales (horizontal, diagonal, vertical) y chispa de desvío *Ukenagashi*.

---

## 6. Arte 3D, Animaciones (Blockbench MCP + GeckoLib), SFX y Recetas
* **Armadura (`wind_ronin_armor.geo.json`):** Sombrero *kasa* escalonado + cintas animadas (`ribbon_left/right`), kimono azul índigo + faja turquesa + funda `katana_saya` en la cintura izquierda (**regla visual:** muestra la empuñadura dentro de la funda cuando `isSheathed == true` o cuando el jugador no lleva la katana en mano; oculta la empuñadura cuando la hoja está desenvainada), hombrera asimétrica `sode_pauldron`, *hakama* ancho con nubes blancas y sandalias *tabi/waraji*.
* **Katana (`typhoon_whisper.geo.json`):** `26px` de largo (empuñadura `6px`, guarda circular dorada `3x3px`, hoja curva `19px`) + textura emisiva `typhoon_whisper_glowmask.png` (`AutoGlowingGeoLayer`).
* **VFX (`GeoEntity` sin colisión):** `cyclone_tornado` y `wind_slash_arc` (orientable según el `AttackStep`: horizontal, diagonal derecha, diagonal izquierda o vertical).
* **HUD (`ElementalHudOverlay`):** 5 remolinos cian encima de la barra de experiencia + indicador compacto de los 4 pasos del combo *Iaijutsu* (brilla con un borde cian cuando *Battō* está listo desde envainado).
* **Recetas:** Kasa (5 bambú, 2 hilo, 1 tinte cian, 1 `gale_core`), Kimono (4 lana azul, 2 hierro, 1 diamante, 1 `gale_core`), Hakama (5 lana gris, 1 diamante, 1 `gale_core`), Tabi (2 trigo, 2 lana blanca, 1 `gale_core`), Katana *Susurro de Tifón* (2 diamantes, 1 vara de breeze, 1 lingote de oro, 1 `gale_core`).

---

## 7. Configuración de Antigravity (`.agents/`: Skills, Subagentes y Hooks)

### 7.1 Skills (`.agents/skills/`)
1. **`fabric-1214-conventions/SKILL.md`** — Reglas estrictas de Fabric 1.21.4 + Mojmaps (`items/*.json`, `EquipmentAsset`, `EntityRenderState`, `AttachmentType`, `CustomPacketPayload`).
2. **`geckolib-blockbench-pipeline/SKILL.md`** — Pivotes `biped*`, flujo `.geo.json` / `.animation.json`, visibilidad dinámica de `katana_saya` según `isSheathed`, texturas base + `_glowmask.png` con Python (`Pillow`).
3. **`combat-style-architect/SKILL.md`** — Guía para añadir nuevos sets elementales y estilos de combate (`ElementalSet` + `CombatStyle` + `AttackStep` + estado de envainado/postura + YACL).

### 7.2 Subagentes (`.agents/agents/`)
1. **`blockbench-artist.md`** — Modelado 3D vía Blockbench MCP (katana de 26px, armadura con funda dinámica `katana_saya`, entidades VFX), texturas emisivas y animaciones.
2. **`combat-engineer.md`** — Implementación Java 21 de `CombatStyleEngine`, `IaijutsuCombatStyle`, ciclo *Nōtō/Battō*, Mixins de postura en `PlayerModel` / `ItemInHandRenderer`, networking y `CycloneSlashHandler`.
3. **`qa-verifier.md`** — Validación automática de assets 1.21.4, integridad de JSONs de GeckoLib y compilación Gradle (`./gradlew build`).

### 7.3 Hooks y Scripts de Validación (`.agents/hooks/` y `scripts/`)
1. **`check_1214_items.py`** — Verifica que cada ítem en `ModItems.java` tenga su descriptor en `assets/elemental_regalia/items/`, modelo y traducciones (`es_es` / `en_us`).
2. **`validate_geckolib_assets.py`** — Valida sintaxis `.geo.json` / `.animation.json`, huesos `biped*` y pares `_glowmask.png`.
3. **`preview_geo.py`** — Renderiza vistas rápidas (frontal/lateral/isométrica) de los modelos GeckoLib antes de abrir Minecraft.
4. **`compile_gate`** — Corre `./gradlew compileJava` tras cambios de código y `./gradlew build` al cerrar cada hito.

---

## 8. Roadmap de Implementación por Hitos

* **Hito 0 — Infraestructura de Antigravity (`.agents/`):** Crear las 3 Skills, los 3 Subagentes y los scripts/hooks en `.agents/` y `scripts/`.
* **Hito 1 — Esqueleto 1.21.4, Dependencias y Registros:** Configurar Gradle, Fabric Loom, JDK 21, Mojmaps, Fabric API, GeckoLib 4, YACL y Mod Menu; registrar `ElementalSet`, `CombatStyle`, `ModConfig`, `EquipmentAsset`, los 4 ítems del set, `typhoon_whisper`, `gale_core` y sus JSON en `assets/elemental_regalia/items/`. Validar con `check_1214_items.py` y `./gradlew build`.
* **Hito 2 — Modelos 3D, Texturas Emisivas y Animaciones (`blockbench-artist`):** Construir `typhoon_whisper` (26px + `_glowmask.png`), luego `wind_ronin_armor` (con cintas animadas y funda `katana_saya` vinculada a `isSheathed`). Validar con `validate_geckolib_assets.py` y `preview_geo.py`.
* **Hito 3 — Motor de Combate *Iaijutsu* + Mecánicas Core (`combat-engineer`):** Implementar `CombatStyleEngine`, el ciclo *Nōtō/Battō* y los 4 golpes *Iaijutsu* (con pose *Chūdan-no-kamae* en `PlayerModel`), *Flujo del Vendaval*, desvío *Ukenagashi*, doble salto, *Tajo de Ciclón* y *Ejecución Aérea*.
* **Hito 4 — VFX 3D, HUD, Audio y Progresión (Todos los subagentes + `qa-verifier`):** Entidades GeckoLib `cyclone_tornado` y `wind_slash_arc`, partículas orbitales, HUD (5 remolinos + indicador de combo y estado *Battō*), SFX combinados y recetas de crafteo.