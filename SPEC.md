# SPEC.md — Elemental Regalia (Fabric 1.21.4)

## 1. Visión General
**Elemental Regalia** (`modid`: `elemental_regalia`) es un mod RPG de equipamiento elemental para **Minecraft 1.21.4 (Fabric)**. Cada set combina una armadura cultural/temática con su arma insignia y su propio **estilo de combate**: al equipar las **4 piezas de armadura junto con su arma correspondiente** (sinergia obligatoria) se desbloquea el ciclo completo de cargas, la **habilidad pasiva de set** y la **habilidad activa del arma**, creando un bucle de combate único por especialidad.

La arquitectura se construye sobre dos pilares modulares:
1. **`ElementalSetRegistry`**: Plantilla escalable para sets de armadura y sinergias elementales.
2. **`CombatStyleRegistry`**: Motor de combos, hitboxes direccionales, posturas y cadencias de ataque específicas según el arquetipo del arma (Samurái *Iaijutsu / Battōjutsu*, Vikingo *Berserker del Norte*, Montaraz *Ráfaga de Caza*, etc.).

---

## 2. Entorno Técnico y Dependencias
- **Minecraft:** `1.21.4`
- **Mod Loader:** Fabric Loader + Fabric API
- **Java:** JDK 21
- **Mappings:** Mojang Official Mappings (`loom.officialMojangMappings()`)
- **Dependencias obligatorias:**
  - **GeckoLib 4 (`4.8.5`)** (Fabric 1.21.4): Armadura 3D (`GeoArmorRenderer`), Armas 3D (`GeoItemRenderer`), capa emisiva (`AutoGlowingGeoLayer`) y entidades VFX (`GeoEntity`).
  - **YetAnotherConfigLib (YACL):** Configuración editable en juego (daño, cooldowns, evasión, combos, densidad de partículas, HUD).
- **Dependencia de desarrollo / opcional en runtime:**
  - **Mod Menu:** Acceso a la configuración de YACL.
- **Referencias visuales:** Ubicadas en `docs/references/` (`wind_ronin/`, `storm_jarl/` y `ember_ranger/`), usadas por scripts Python, Blockbench y generación de texturas.

### Reglas críticas de Minecraft 1.21.4
1. **Descriptores de ítems obligatorios:** Todo ítem registrado debe incluir su archivo JSON en `assets/elemental_regalia/items/<id>.json` apuntando al modelo correspondiente.
2. **Armaduras mediante `EquipmentAsset`:** Usar `ArmorMaterial` vinculado a un `ResourceKey<EquipmentAsset>` (en `assets/elemental_regalia/equipment/`) y `DataComponents.EQUIPPABLE`.
3. **Renderizado basado en `EntityRenderState`:** Extraer cualquier estado del jugador necesario para el render (cargas elementales, índice de combo, estado envainado/desenvainado, postura a dos manos, tensado del arco) dentro de `extractRenderState()`, sin acceder directamente a `Player` durante `render()`.
4. **Recetas en 1.21.4:** Usar la carpeta en singular `data/elemental_regalia/recipe/` y el formato estricto de 1.21.4.

---

## 3. Arquitectura Modular del Mod
Paquete base: `com.elementalregalia`

- `registry/` — `ModItems`, `ModArmorMaterials`, `ModEntities` (proyectiles y VFX), `ModEffects` (`electrified`, `prey_mark`), `ModCreativeTabs`, `ModParticles`, `ModAttachments`, `ModNetworking`.
- `core/set/` — `ElementalSet` (detección de set completo + arma, pasivas y validación de activas) y `SetTracker`.
- `core/combat/` — Motor de Estilos de Combate:
  - `CombatStyle` (postura en reposo/guardia, estado de envainado opcional, secuencia de `AttackStep`, ventana de reseteo de combo).
  - `AttackStep` (tipo de barrido/disparo, ángulo, alcance, multiplicador de daño/empuje, ángulo del arco VFX, sonido y pose).
  - `CombatStyleHandler` (detección de barrido en servidor por geometría de arco/cono y avance de combo sincronizado).
- `set/wind/` — **Set 1 (Viento / Ronin — Completado en v1.0.0):**
  - `WindRoninArmorItem`, `TyphoonWhisperItem`, `GaleCoreItem`.
  - `IaijutsuCombatStyle`, `WindRoninMechanics`, `CycloneSlashHandler`.
- `set/thunder/` — **Set 2 (Trueno / Vikingo — Completado en v1.1.0):**
  - `StormJarlArmorItem`, `ThunderfangAxeItem`, `StormCoreItem`.
  - `BerserkerCombatStyle`, `StormJarlMechanics`, `LightningJudgementHandler`.
- `set/ember/` — **Set 3 (Fuego / Montaraz — Completado en v1.1.0):**
  - `EmberRangerArmorItem`, `EmberRecurveBowItem`, `EmberCoreItem`.
  - `EmberArrowEntity`, `EmberRangerMechanics`, `PreyMarkHandler`.
- `client/` — Renderers de GeckoLib (armaduras, armas y entidades VFX/proyectiles), Mixins de pose y animación en `PlayerModel` / `ItemInHandRenderer`, `ElementalHudOverlay` (adaptativo por set equipado) y sync de estado.
- `config/` — `ModConfig` (YACL + Mod Menu).

---

## 4. Sistema de Estilos de Combate por Arma (`CombatStyleEngine`)

### 4.1 Mecánica Base del Motor
- **Cadena de Combos (`comboIndex`):** Al atacar dentro de la ventana de combo, avanza al siguiente `AttackStep`; si expira, reinicia al paso 0.
- **Geometría de Hitbox por Paso:**
  - `HORIZONTAL_SWEEP` / `DIAGONAL_SLASH`: Barrido en arco que golpea múltiples objetivos dentro del ángulo (`angle / 2`) y alcance esférico real (`distanceToSqr`).
  - `OVERHEAD_CLEAVE`: Corte vertical pesado/limpio con alto daño focalizado.
  - `THRUST`: Caja estrecha y larga de alta precisión.
- **Posturas y Animaciones (Cliente):** Mixins en `PlayerModel` e `ItemInHandRenderer` sincronizados con los VFX direccionales.

### 4.2 Estilo Set 1: Samurái — *Iaijutsu / Battōjutsu* (Una Sola Katana)
- **Ciclo de Envainado (*Nōtō* / *Battō*):** Tras `60 ticks` sin atacar, envaina la hoja en `katana_saya`. El primer golpe desde envainado activa **Desenvaine Relámpago (*Battō*)**: `+20%` daño, `+0.5` alcance extra y `+1` carga adicional de Ráfaga.
- **Postura:** Guardia media a dos manos (*Chūdan-no-kamae*) | **Ventana de combo:** `24 ticks (1.2s)`.
- **Secuencia de 4 golpes:** *Nukitsuke* (`1.0x`/`1.2x`), *Kesagiri* (`1.05x`), *Gyaku-Kesagiri* (`1.10x`), *Kirioroshi* (`1.35x` + elevación).

### 4.3 Estilo Set 2: Vikingo — *Berserker del Norte* (Gran Hacha a Dos Manos)
- **Postura en combate:** Agarre pesado a dos manos cuando la `offhand` está libre (llevar escudo desactiva el bono de `+6%` daño/carga).
- **Mecánica firma — *Contraataque Trueno*:** Al recibir daño cuerpo a cuerpo llevando el set completo, abre ventana de `40 ticks (2.0s)` que potencia el siguiente golpe con `+25%` daño, empuje adicional y SFX grave de trueno metálico.
- **Ventana de combo:** `30 ticks (1.5s)`.
- **Secuencia de 3 golpes:**
  1. *Barrido del Fiordo* (`1.0x`, `HORIZONTAL_SWEEP`).
  2. *Gancho de Colmillo* (`1.12x`, `DIAGONAL_SLASH`, deshabilita escudos).
  3. *Hachazo del Jarl* (`1.40x`, `OVERHEAD_CLEAVE` + mini impacto eléctrico frontal, `Slowness II` y `+1` carga extra).

### 4.4 Estilo Set 3: Montaraz — *Ráfaga de Caza y Rastreo Térmico* (Arco Recurvo Ágil)
Combate a distancia hiper-móvil que rompe por completo el ritmo lento del arco vanilla unificando disparos en Click Izquierdo y reservando Click Derecho para la activa:
- **Click Izquierdo (clic rápido semiautomático tipo FPS, soltar antes de `1.5s`) — *Ráfaga de Caza*:**
  - Bloquea el minado de bloques y el ataque cuerpo a cuerpo vanilla mientras sostienes `ember_recurve_bow`. Cadencia mínima de `6–7 ticks` (sin auto-disparo al mantener) en un combo continuo de **5 disparos rápidos** con trayectoria tensa (gravedad reducida `~0.02`) y **cero penalización de velocidad de movimiento**.
  - **Pasos 1 y 4 (`comboIndex == 0` y `3`):** Sueltan **2 flechas `QUICK`** ligeramente juntas (`3.5` daño c/u).
  - **Pasos 2 y 3 (`comboIndex == 1` y `2`):** Sueltan **1 flecha `QUICK`** de precisión (`4.5` daño).
  - **Paso 5 (`comboIndex == 4`, Remate):** Suelta **1 flecha `INCENDIARY_FINISHER`** (`6.5` daño) que estalla en chispas/ceniza al impactar (sin romper bloques) y, con el set completo (4/4), activa *Puntas Encendidas* por `120 ticks (6s)`.
  - Ventana de combo: `30 ticks (1.5s)` entre disparos antes de reiniciar el contador `0–4`.
- **Click Izquierdo (mantener `1.5s` / `30 ticks` y soltar) — *Flechas de Rastreo Térmico*:**
  - Al mantener Click Izquierdo a partir de `6 ticks`, entra en carga térmica hasta `30 ticks (1.5s)` emitiendo un aviso sutil de sonido y chispas al completarse (soltar entre `6` y `29 ticks` ejecuta un disparo normal de *Ráfaga de Caza* para no desperdiciar el clic).
  - Al soltar con carga completa (`>= 30 ticks`), dispara **1 Flecha Principal** (`9.0` daño, recta y veloz) + **3 Flechas `THERMAL_HOMING`** (`4.0` daño c/u) en ligero abanico que se curvan suavemente en el aire buscando enemigos hostiles cercanos y aplicando **Quemadura (`4s`)**.
- **Click Derecho — Activa *Marca de Presa*:** Reservado exclusivamente para la habilidad activa *Marca de Presa* (requiere set completo; implementación en Hito 10).

### 4.5 Escalabilidad para Futuros Arquetipos
- **Monje Guerrero / Lancero (Naginata / Yari):** Alternancia entre `THRUST` de largo alcance y barridos amplios de control de espacio.
- **Shinobi (Dagas / Kunai):** Cadena rápida de corto alcance con desplazamiento lateral y críticos por la espalda.

---

## 5. Set 1 (Completado — v1.0.0): Atuendo del Ronin del Vendaval
- **Elemento:** Viento / Tempestad (*Kaze*).
- **Tier:** Diamante / Pre-Netherite (perfil ágil *Glass Cannon*).
- **Sinergia obligatoria:** 4 piezas `wind_ronin_*` + `typhoon_whisper`.
- **Armadura:** Defensa total `17` | Dureza `4.0` | Vel. `+5%` en grebas y botas.
- **Arma (`typhoon_whisper`):** Daño `7.5` | Vel. `1.9` | Alcance `+0.5` | Durabilidad `1650`.
- **Habilidades:** Pasiva *Flujo del Vendaval* (cargas 0–5, doble salto, *Ukenagashi*) + Activa *Tajo de Ciclón* (CD 6s) + *Ejecución Aérea* (`+35%` en el aire).

---

## 6. Set 2 (Completado — v1.1.0): Armadura del Jarl de la Tormenta
- **Elemento:** Trueno / Rayo (Tormenta Nórdica).
- **Tier:** Diamante / Pre-Netherite (perfil **Tanque / Berserker**).
- **Sinergia obligatoria:** 4 piezas `storm_jarl_*` + `thunderfang_axe`.
- **Armadura:** Defensa total `20` | Dureza `8.0` | Resistencia al empuje `+50%` total | Inmunidad y curación por rayos.
- **Arma (`thunderfang_axe`):** Daño `10.0` | Vel. `1.0` | Alcance `+0.25` | Durabilidad `1850`.
- **Habilidades:** Pasiva *Furia del Valhalla* (Sobrecarga Estática 0–5, `+6%` daño/carga, Rayo en Cadena a 5 cargas) + Activa *Juicio del Relámpago* (CD 8s, zigzag 3D, `Electrificado` + remate con `+30%` daño y robo de vida).

---

## 7. Set 3 (Completado — v1.1.0): Atuendo del Montaraz de la Brasa
- **Elemento:** Fuego / Brasas Salvajes (Fuego de Campamento / Ascua).
- **Paleta:** Verde musgo oscuro (`#2E3B2B` / `#44563B`), cuero marrón curtido (`#5C3A21` / `#7C4D2B`), gris carbón (`#2C3034`) y acentos emisivos naranja brasa / ámbar incandescente (`#FF6B1A`, `#FFB830`, `#FFF0CC`).
- **Tier:** Diamante / Pre-Netherite (perfil **Arquero / Rastreador móvil**: defensa ligera compensada por movilidad constante, rastreo y daño en área por marcas).
- **Sinergia obligatoria:** Llevar las **4 piezas `ember_ranger_*` + `ember_recurve_bow`** es obligatorio para activar *Instinto de Brasa* (*Sentido de Rastreador* y *Puntas Encendidas*) y habilitar la activa *Marca de Presa*.

### 7.1 Ítems y Estadísticas

#### Armadura (`EmberRangerArmorItem`)
- **Defensa total:** `16` | **Dureza:** `4.0` (`1.0` por pieza) | **Resistencia al empuje:** `0.0` | **Encantabilidad:** `15`.

| ID del ítem | Nombre | Slot | Defensa | Durabilidad | Detalle visual (Python / Blockbench) |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `ember_ranger_helmet` | Capucha de Montaraz de la Brasa | Cabeza | 3 | 363 | Capucha profunda de tela verde musgo oscuro (con holgura `>= 9.6px` para evitar clipping de pelo), hebilla de bronce y pañuelo/máscara oscura cubriendo boca y cuello. |
| `ember_ranger_chestplate` | Abrigo de Cazador y Carcaj | Pecho | 6 | 528 | Pechera de cuero curtido con correas cruzadas, media capa desgarrada verde musgo sobre el hombro izquierdo, brazalete de arquero y **carcaj 3D en la espalda** con flechas de puntas naranja brasa emisivas. |
| `ember_ranger_leggings` | Pantalones de Rastreador | Piernas | 5 | 495 | Pantalones gris carbón/oliva con rodilleras de cuero, cinturón de explorador con bolsas, cuerda enrollada y **frasco de aceite incendiario** brillando en ámbar en la cadera. |
| `ember_ranger_boots` | Botas Altas de Explorador | Pies | 2 | 429 | Botas altas de cuero marrón oscuro con suelas gruesas, hebillas metálicas y correas cruzadas. |

#### Arma (`EmberRecurveBowItem`)
- **ID:** `ember_recurve_bow` | **Nombre:** Arco Recurvo de Caza *Colmillo de Ascua*
- **Tipo de arma:** Arco recurvo compuesto 3D (GeckoLib 4.8.5), con munición de brasa propia (no consume flechas del inventario al disparar con el set completo; o consume durabilidad reducida).
- **Daño por flecha:** Ráfaga base `4.5` (doble tiro `3.5 × 2`, 5º tiro incendiario `6.5`) | Cargado principal `9.0` + `3 × 4.0` guiadas | **Durabilidad:** `1650`.
- **Modelo 3D:** Madera oscura tallada con refuerzos de hueso/cuerno y anillas de bronce; palas con grietas de roca volcánica/brasa naranja emisiva (`_glowmask.png`) y **cuerda caliente emisiva** con chispas 3D que se tensa en animación al cargar Click Derecho.

#### Material clave (`EmberCoreItem`)
- **ID:** `ember_core` | **Nombre:** Núcleo de Brasa
- **Receta base:** 1 Diamante central + 4 Polvos de Blaze en cruz + 2 Bloques de Magma arriba/abajo + 2 Carbón/Carbón vegetal en esquinas.

---

### 7.2 Habilidades y Sinergia de Combate

#### Pasiva del Set Completo (4/4 piezas + arco): *Instinto de Brasa*
1. **Resistencia y Movilidad:** Inmunidad completa al daño por fuego/quemaduras propias (`ON_FIRE`, `IN_FIRE`, `HOT_FLOOR`) y **`+15%` de Velocidad de Movimiento** mientras disparas ráfagas o tensas el arco.
2. **Sentido de Rastreador:** El último enemigo al que dañaste queda rodeado de partículas de ceniza naranja y recibe efecto **`Glowing`** durante `4s (80 ticks)` para rastrearlo incluso en cuevas oscuras o bosques densos.
3. **Puntas Encendidas:** Al completar un combo de **5 disparos rápidos**, tu arco se enciende durante **`6s (120 ticks)`**. Durante ese tiempo todas tus flechas se convierten en **Flechas de Ascua**: infligen `+2.0` daño extra de fuego, ignoran `20%` de la armadura del objetivo y provocan una mini explosión de brasas al impactar (sin destruir bloques).

#### Activa del Arma (`R` / `Shift + Click Derecho`): *Marca de Presa*
- **Requisitos:** Set completo del Montaraz (`4/4`) + `ember_recurve_bow` en mano principal.
- **Cooldown:** `10s (200 ticks)` (configurable en YACL).
- **Ejecución:** El jugador realiza un **salto evasivo hacia atrás** (`impulso horizontal -0.85`, `vy = 0.36`, seguro contra colisiones) mientras dispara una flecha de señalización al frente que estalla en una nube de humo y brasas, aplicando el estado **`Marca de Presa` (`ModEffects.PREY_MARK`)** a todos los enemigos hostiles en un **radio de `8` bloques durante `8s (160 ticks)`**.
- **Sinergia de Detonaciones:**
  - Cada vez que golpeas a un enemigo con `prey_mark` (tanto con *Ráfaga de Caza* como con *Flechas de Rastreo Térmico*), la marca detona una **explosión de brasa en área** (radio `3.0` bloques, `4.5` daño de fuego, sin romper bloques) con un cooldown interno de **`0.8s (16 ticks)`** por objetivo.
  - **Propagación de Cacería:** Si un enemigo muere mientras tiene `prey_mark`, la marca **salta automáticamente** al enemigo hostil más cercano en un radio de `8` bloques (con su duración restante o mínimo `4s`) trazando un rastro de brasas hasta la nueva presa.

---

### 7.3 Estado del Jugador, Networking, VFX y HUD Adaptativo
- **Attachment (`EmberRangerPlayerData`):** `shotComboIndex` (`0–4`), `lastShotTick`, `ignitedTipsTicks` (`0–120`), `thermalChargeTicks` (`0–30`), `abilityCooldownTicks`, `trackedTargetId`.
- **Entidades:**
  - `EmberArrowEntity`: Proyectil personalizado con 4 modos (`QUICK`, `INCENDIARY_FINISHER`, `THERMAL_HOMING`, `SIGNAL_FLARE`), estela de brasas/ceniza, sin caída excesiva y auto-limpieza tras impactar.
- **Paquetes (`CustomPacketPayload`):**
  - `EmberQuickShotPayload` (C2S): Dispara ráfaga rápida desde Click Izquierdo sin romper bloques.
  - `EmberAbilityPayload` (C2S): Dispara *Marca de Presa* (o integrado al payload global de activa del mod).
  - `SyncEmberStatePayload` (S2C): Sincroniza contador de ráfaga (`0–5`), tiempo restante de *Puntas Encendidas*, carga térmica y cooldown de *Marca de Presa*.
  - `SpawnEmberVfxPayload` (S2C): Dispara explosiones de brasa 3D, nubes de humo/ceniza, sigilo naranja sobre enemigos marcados y rastro de transferencia de marca.
- **VFX 3D y Animaciones 1P/3P:**
  - **Primera/Tercera persona:** Pose lateral de arquero ágil al disparar en ráfaga (retroceso rápido del arco en cada disparo), animación de tensado progresivo con brillo creciente en Click Derecho y retroceso acrobático en *Marca de Presa*.
  - **VFX en mundo:** Sigilo/diana rúnica naranja 3D sobre el pecho/cabeza de enemigos con `prey_mark`, rastro curvado de brasas en las flechas guiadas y estallidos limpios de chispas/humo (sin cegar la cámara).
- **HUD (`ElementalHudOverlay` adaptativo — Tema Montaraz):**
  - 5 puntas de flecha / diamantes de combo (`0–5`) que se iluminan en ámbar y brillan en fuego continuo mientras dura *Puntas Encendidas* (con barra de duración de `6s`).
  - Arco/barra sutil de carga térmica (`0–1.5s`) al mantener Click Derecho.
  - Indicador de estado/cooldown de *Marca de Presa* (`10s`).
- **Recetas de Supervivencia (1.21.4 `data/elemental_regalia/recipe/`):**
  - `ember_core`: 1 diamante, 4 polvo de blaze, 2 bloques de magma, 2 carbón.
  - `ember_ranger_helmet`: 3 lana verde (o musgo/cuero), 2 cuero, 1 `ember_core`.
  - `ember_ranger_chestplate`: 4 cuero, 2 lana verde, 1 flecha/carcaj (flechas), 1 `ember_core`.
  - `ember_ranger_leggings`: 4 cuero, 2 lingotes de hierro/cobre, 1 `ember_core`.
  - `ember_ranger_boots`: 4 cuero, 2 cuerda/hierro, 1 `ember_core`.
  - `ember_recurve_bow`: 2 palos/madera oscura, 2 huesos, 2 cuerda, 1 `ember_core`.

---

## 8. Configuración de Antigravity (`.agents/`: Skills, Subagentes y Hooks)
1. **Skills:** `fabric-1214-conventions`, `geckolib-blockbench-pipeline`, `combat-style-architect`.
2. **Subagentes y Scripts:** `blockbench-artist.md`, `combat-engineer.md`, `qa-verifier.md`; scripts `check_1214_items.py`, `validate_geckolib_assets.py`, `preview_geo.py`, `generate_recipe_cards.py`.

---

## 9. Roadmap de Implementación por Hitos

### Fase 1 — Set 1: Ronin del Vendaval (`v1.0.0` — Completado)
- [x] **Hitos 0–4:** Infraestructura, modelos 3D, *Iaijutsu*, VFX 3D, HUD, recetas 1.21.4 y release `v1.0.0`.

### Fase 2 — Set 2: Jarl de la Tormenta (`v1.1.0` — Completado)
- [x] **Hito 5A:** Esqueleto 1.21.4, `ModEffects.ELECTRIFIED`, ítems, íconos y recetas del Jarl.
- [x] **Hito 5B:** Modelos 3D AAA en Python de `thunderfang_axe` y `storm_jarl_armor` con `_glowmask.png` y sin clipping.
- [x] **Hito 6:** Combate *Berserker del Norte*, *Contraataque Trueno* y pasiva *Furia del Valhalla*.
- [x] **Hito 7:** Activa *Juicio del Relámpago*, animaciones 1P/3P, VFX 3D (arcos en media luna + rayo zigzag + corona expansiva), hitbox ajustada y HUD nórdico.

### Fase 3 — Set 3: Montaraz de la Brasa (`v1.1.0` — Completado)
- [x] **Hito 8A — Esqueleto 1.21.4 del Set 3 (bajo consumo):** Registrar `ModEffects.PREY_MARK`, `EquipmentAsset` del Montaraz, `EmberRangerArmorItem`, `EmberRecurveBowItem`, `EmberCoreItem`, pestaña creativa, traducciones (`es_es`/`en_us`), descriptores `assets/elemental_regalia/items/*.json`, íconos 16×16 y las 6 recetas en `data/elemental_regalia/recipe/`.
- [x] **Hito 8B — Modelo 3D AAA del Arco (`ember_recurve_bow`):** Script Python + GeckoLib 4.8.5 con madera tallada, refuerzos de hueso, grietas volcánicas/cuerda emisiva (`_glowmask.png`), animación de tensado y vistas 1P/3P.
- [x] **Hito 8C — Armadura 3D AAA del Montaraz (`ember_ranger_armor`):** Script Python + GeckoLib 4.8.5 usando `docs/references/ember_ranger/` (capucha holgada `>= 9.6px` + pañuelo, abrigo de cuero con media capa y carcaj 3D de flechas emisivas, pantalones con frasco de aceite luminoso y botas altas).
- [x] **Hito 9 — Combate de Arco y Pasiva *Instinto de Brasa*:** `EmberArrowEntity`, *Ráfaga de Caza* en Click Izquierdo (combo de 5 disparos sin pérdida de velocidad, 1º y 4º dobles, 5º explosivo), *Flechas de Rastreo Térmico* en Click Izquierdo mantenido 1.5s, *Sentido de Rastreador* y *Puntas Encendidas*.
- [x] **Hito 10 — Activa *Marca de Presa*, VFX 3D, Animaciones 1P/3P, HUD y cierre `v1.1.0`:** Salto evasivo + nube de humo/brasas + detonaciones con ICD `0.8s` + propagación al morir, sigilos 3D sobre enemigos marcados, animaciones 1P/3P del arco, tema Montaraz en `RoninHudOverlay`, advancements 1.21.4, tarjetas visuales de recetas y empaquetado final de `v1.1.0`.