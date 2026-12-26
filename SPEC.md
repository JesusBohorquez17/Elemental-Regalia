# SPEC.md — Elemental Regalia (Fabric 1.21.4)

## 1. Visión General
**Elemental Regalia** (`modid`: `elemental_regalia`) es un mod RPG de equipamiento elemental para **Minecraft 1.21.4 (Fabric)**. Cada set combina una armadura cultural/temática con su arma insignia y su propio **estilo de combate**: al equipar las **4 piezas de armadura junto con su arma correspondiente** (sinergia obligatoria) se desbloquea el ciclo completo de cargas, la **habilidad pasiva de set** y la **habilidad activa del arma**, creando un bucle de combate único por especialidad.

La arquitectura se construye sobre dos pilares modulares:
1. **`ElementalSetRegistry`**: Plantilla escalable para sets de armadura y sinergias elementales.
2. **`CombatStyleRegistry`**: Motor de combos, hitboxes direccionales, posturas y cadencias de ataque específicas según el arquetipo del arma (Samurái *Iaijutsu / Battōjutsu*, Vikingo *Berserker del Norte*, Lancero, Shinobi, etc.).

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
- **Referencias visuales:** Ubicadas en `docs/references/` (`wind_ronin/` y `storm_jarl/`), usadas por Blockbench MCP y generación de texturas.

### Reglas críticas de Minecraft 1.21.4
1. **Descriptores de ítems obligatorios:** Todo ítem registrado debe incluir su archivo JSON en `assets/elemental_regalia/items/<id>.json` apuntando al modelo correspondiente.
2. **Armaduras mediante `EquipmentAsset`:** Usar `ArmorMaterial` vinculado a un `ResourceKey<EquipmentAsset>` (en `assets/elemental_regalia/equipment/`) y `DataComponents.EQUIPPABLE`.
3. **Renderizado basado en `EntityRenderState`:** Extraer cualquier estado del jugador necesario para el render (cargas elementales, índice de combo, estado envainado/desenvainado para `katana_saya`, postura a dos manos) dentro de `extractRenderState()`, sin acceder directamente a `Player` durante `render()`.
4. **Recetas en 1.21.4:** Usar la carpeta en singular `data/elemental_regalia/recipe/` y el formato estricto de 1.21.4.

---

## 3. Arquitectura Modular del Mod
Paquete base: `com.elementalregalia`

- `registry/` — `ModItems`, `ModArmorMaterials`, `ModEntities` (VFX), `ModEffects` (estados como `electrified`), `ModCreativeTabs`, `ModParticles`, `ModAttachments`, `ModNetworking`.
- `core/set/` — `ElementalSet` (detección de set completo + arma, pasivas y validación de activas) y `SetTracker`.
- `core/combat/` — Motor de Estilos de Combate:
  - `CombatStyle` (postura en reposo/guardia, estado de envainado opcional, secuencia de `AttackStep`, ventana de reseteo de combo).
  - `AttackStep` (tipo de barrido, ángulo, alcance, multiplicador de daño/empuje, ángulo del arco VFX, sonido y pose).
  - `CombatStyleHandler` (detección de barrido en servidor por geometría de arco/cono y avance de combo sincronizado).
- `set/wind/` — **Set 1 (Viento / Ronin — Completado en v1.0.0):**
  - `WindRoninArmorItem`, `TyphoonWhisperItem`, `GaleCoreItem`.
  - `IaijutsuCombatStyle`, `WindRoninMechanics`, `CycloneSlashHandler`.
- `set/thunder/` — **Set 2 (Trueno / Vikingo — En desarrollo):**
  - `StormJarlArmorItem`, `ThunderfangAxeItem`, `StormCoreItem`.
  - `BerserkerCombatStyle`, `StormJarlMechanics`, `LightningJudgementHandler`.
- `client/` — Renderers de GeckoLib (armaduras, armas y entidades VFX), Mixins de pose en `PlayerModel` / `ItemInHandRenderer`, `ElementalHudOverlay` (adaptativo por set equipado) y sync de estado.
- `config/` — `ModConfig` (YACL + Mod Menu).

---

## 4. Sistema de Estilos de Combate por Arma (`CombatStyleEngine`)

### 4.1 Mecánica Base del Motor
- **Cadena de Combos (`comboIndex`):** Al atacar dentro de la ventana de combo, avanza al siguiente `AttackStep`; si expira, reinicia al paso 0.
- **Geometría de Hitbox por Paso:**
  - `HORIZONTAL_SWEEP` / `DIAGONAL_SLASH`: Barrido en arco que golpea múltiples objetivos dentro del ángulo y alcance definidos.
  - `OVERHEAD_CLEAVE`: Corte vertical pesado/limpio con alto daño focalizado.
  - `THRUST`: Caja estrecha y larga de alta precisión.
- **Posturas y Animaciones (Cliente):** Mixins ligeros en `PlayerModel` e `ItemInHandRenderer` sincronizados con los VFX direccionales.

### 4.2 Estilo Set 1: Samurái — *Iaijutsu / Battōjutsu* (Una Sola Katana)
- **Ciclo de Envainado (*Nōtō* / *Battō*):** Tras `60 ticks` sin atacar, envaina la hoja en `katana_saya`. El primer golpe desde envainado activa **Desenvaine Relámpago (*Battō*)**: `+20%` daño, `+0.5` alcance extra y `+1` carga adicional de Ráfaga.
- **Postura:** Guardia media a dos manos (*Chūdan-no-kamae*) | **Ventana de combo:** `24 ticks (1.2s)`.
- **Secuencia de 4 golpes:**
  1. *Nukitsuke* (`1.0x` / `1.2x` *Battō*, arco `135°` horizontal).
  2. *Kesagiri* (`1.05x`, arco `120°` diagonal descendente).
  3. *Gyaku-Kesagiri* (`1.10x`, arco `120°` diagonal ascendente).
  4. *Kirioroshi* (`1.35x`, `OVERHEAD_CLEAVE` + onda frontal `+0.5` alcance y elevación `vy = 0.35`).

### 4.3 Estilo Set 2: Vikingo — *Berserker del Norte* (Gran Hacha a Dos Manos)
Inspirado en el combate pesado nórdico: en lugar de esquivar y cortar rápido como el Ronin, premia la **inercia de combate** y el **intercambio frontal** con golpes de área amplia, ruptura de escudos y arcos eléctricos 3D (`thunder_cleave_arc`).

- **Postura en combate:** Agarre pesado a dos manos en `PlayerModel` / `ItemInHandRenderer` cuando la `offhand` está libre. Sin estado de envainado.
  - **Regla de `offhand`:** La mano secundaria sigue libre para utilidad (comida, antorchas, tótem), pero **no permite bloquear con escudo** (o desactiva el bono de `+6%` daño/carga si llevas escudo equipado, reforzando el estilo agresivo de Berserker).
- **Mecánica firma — *Contraataque Trueno* (equivalente a *Battō*):**
  - Al recibir un golpe cuerpo a cuerpo llevando el set completo, se activa una ventana de `40 ticks (2.0s)` donde el siguiente ataque con `thunderfang_axe` se potencia automáticamente: **`+25%` de daño**, arco eléctrico 3D más ancho y empuje adicional (con sonido grave de trueno metálico).
- **Ventana de combo:** `30 ticks (1.5s)` (acorde a la cadencia pesada del hacha).
- **Secuencia de 3 golpes (con VFX 3D `thunder_cleave_arc` por paso):**
  1. **Paso 1 — *Barrido del Fiordo* (`HORIZONTAL_SWEEP`, `130°`):** `1.0x` daño | Hachazo horizontal amplio que golpea a múltiples enemigos frente al jugador con empuje lateral y arco dorado-ámbar grueso.
  2. **Paso 2 — *Gancho de Colmillo* (`DIAGONAL_SLASH`, `115°`):** `1.12x` daño | Corte diagonal ascendente pesado que desestabiliza, deshabilita escudos y libera chispas azules.
  3. **Paso 3 — *Hachazo del Jarl* (`OVERHEAD_CLEAVE` + mini impacto de suelo):** `1.40x` daño | Golpe vertical descendente a dos manos que crea un pequeño impacto eléctrico en el suelo frontal (radio `2.2` bloques), aplica **Lentitud II** (`12 ticks` / `0.6s`) y otorga **`+1` carga extra** de Sobrecarga Estática al conectar.

### 4.4 Escalabilidad para Futuros Arquetipos
- **Monje Guerrero / Lancero (Naginata / Yari):** Alternancia entre `THRUST` de largo alcance y barridos amplios de control de espacio.
- **Shinobi (Dagas / Kunai):** Cadena rápida de corto alcance con desplazamiento lateral y críticos por la espalda.

---

## 5. Set 1 (Completado — v1.0.0): Atuendo del Ronin del Vendaval
- **Elemento:** Viento / Tempestad (*Kaze*).
- **Tier:** Diamante / Pre-Netherite (perfil ágil *Glass Cannon*).
- **Sinergia obligatoria:** Requiere las 4 piezas + `typhoon_whisper` para generar Cargas de Ráfaga, activar el doble salto y ejecutar *Tajo de Ciclón*.

### 5.1 Ítems y Estadísticas
- **Armadura (`WindRoninArmorItem`):** Defensa total `17` | Dureza `4.0` (`1.0`/pieza) | Resistencia al empuje `0.0` | Encantabilidad `15`.
  - `wind_ronin_helmet` (3, 363) | `wind_ronin_chestplate` (7, 528) | `wind_ronin_leggings` (5, 495, `+5%` vel.) | `wind_ronin_boots` (2, 429, `+5%` vel.).
- **Arma (`typhoon_whisper`):** Daño `7.5` | Vel. ataque `1.9` | Alcance `+0.5` | Durabilidad `1650` | Estilo `IaijutsuCombatStyle`.
- **Material (`gale_core`):** Núcleo de Vendaval.

### 5.2 Habilidades, VFX y HUD
- **Pasiva (*Flujo del Vendaval*):** `+15%` velocidad, inmunidad a caída, Cargas de Ráfaga (0–5) con `+8%` vel. ataque y `+5%` desvío *Ukenagashi* por carga, y doble salto aéreo validado por servidor (`AirJumpPayload`).
- **Activa (*Tajo de Ciclón*, CD 6s):** Postura *Iai* → Dash de 7 bloques con raycast seguro (`ClipContext.Block.COLLIDER`) → Estallido retardado con `cyclone_vortex` 3D y `Levitation III`.
- **Pasiva del Arma (*Ejecución Aérea*):** `+35%` daño contra objetivos en el aire.
- **VFX 3D:** `wind_slash_arc` y `cyclone_vortex` (interpolados con `partialTick` y fade suave).

---

## 6. Set 2 (En desarrollo — v1.1.0): Armadura del Jarl de la Tormenta
- **Elemento:** Trueno / Rayo (Tormenta Nórdica).
- **Paleta:** Hierro oscuro forjado, cuero marrón curtido, pieles de lobo blanco/gris y runas brillantes dorado-eléctrico / ámbar (con chispas azules intensas).
- **Tier:** Diamante / Pre-Netherite (perfil **Tanque / Berserker**: mayor armadura, dureza y resistencia al empuje que el Ronin, sin bonificación de velocidad).
- **Sinergia obligatoria:** Al igual que el Set 1, llevar las **4 piezas + `thunderfang_axe`** es obligatorio para acumular cargas de *Sobrecarga Estática* y activar *Juicio del Relámpago* (solo hacha no habilita pasivas ni activa; solo armadura no carga la barra con armas externas).

### 6.1 Ítems y Estadísticas

#### Armadura (`StormJarlArmorItem`)
- **Defensa total:** `20` | **Dureza:** `8.0` (`2.0` por pieza) | **Resistencia al empuje base:** `0.1` por pieza (`0.4` base, potenciada por la pasiva a `+50%` total) | **Encantabilidad:** `15`.

| ID del ítem | Nombre | Slot | Defensa | Durabilidad | Detalle visual (Blockbench) |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `storm_jarl_helmet` | Yelmo del Jarl de la Tormenta | Cabeza | 3 | 407 | Yelmo Gjermundbu de hierro oscuro, borde de bronce y cuernos cortos curvados hacia adelante con runas doradas emisivas. |
| `storm_jarl_chestplate` | Cota de Hierro y Manto de Lobo | Pecho | 8 | 592 | Pechera de cuero oscuro y placas remachadas, manto/hombrera de piel de lobo gris-blanco y 2 broches dorados con nudos nórdicos. |
| `storm_jarl_leggings` | Faldón de Batalla y Cota de Malla | Piernas | 6 | 555 | Cinturón ancho con hebilla rúnica, tassets de cuero/hierro sobre pantalones con cota de malla. |
| `storm_jarl_boots` | Botas Pesadas de Piel y Acero | Pies | 3 | 481 | Botas altas con punteras de hierro oscuro, correas cruzadas y bordes gruesos de piel de lobo. |

#### Arma (`ThunderfangAxeItem`)
- **ID:** `thunderfang_axe` | **Nombre:** Gran Hacha Barbada *Colmillo de Trueno*
- **Tipo de empuñadura:** Arma pesada **a dos manos** (una sola arma con agarre bimano cuando la `offhand` está libre).
- **Estilo de combate:** `BerserkerCombatStyle` (hereda comportamiento de hacha para romper escudos).
- **Daño base:** `10.0` | **Velocidad de ataque:** `1.0` | **Alcance extra:** `+0.25` bloques | **Durabilidad:** `1850`.
- **Modelo 3D:** `26–30px` en Blockbench; mango largo de roble oscuro con cuero/bronce diseñado para agarre a dos manos, hoja barbada masiva de acero oscuro con grietas rúnicas dorado-eléctricas emisivas (`_glowmask.png`) y pomo en forma de cabeza de lobo/martillo.

#### Material clave (`StormCoreItem`)
- **ID:** `storm_core` | **Nombre:** Núcleo de Tormenta
- **Receta base:** 1 Diamante central + 4 Lingotes de Cobre en cruz + 2 Pararrayos (`lightning_rod`) arriba/abajo + 2 Polvos de Redstone en esquinas.

---

### 6.2 Habilidades y Sinergia de Combate

#### Pasiva del Set Completo (4/4 piezas): *Furia del Valhalla*
1. **Constitución del Norte:** Otorga `+50%` de Resistencia al Empuje total e **inmunidad completa al daño por rayos** (`DamageTypes.LIGHTNING_BOLT`). Si un rayo golpea al jugador (natural o de combate), lo cura `2 corazones (4.0 HP)` y le otorga **Fuerza I** durante `8s (160 ticks)`.
2. **Sobrecarga Estática (`overloadCharges`: 0 a 5 — requiere Set Completo + `thunderfang_axe`):**
   - Genera `+1` carga por cada golpe conectado con `thunderfang_axe` (ataque cargado `>= 75%`; `+2` en el remate *Hachazo del Jarl*) y `+1` carga por cada golpe cuerpo a cuerpo recibido (cooldown interno de `10 ticks` al recibir daño).
   - Decaimiento: tras `10s (200 ticks)` fuera de combate, pierde `1` carga cada `2.5s (50 ticks)`.
   - **Bono escalable:** `+6%` de Daño Físico por carga acumulada (hasta `+30%` a 5 cargas), reflejado visualmente con chispas dorado-eléctricas recorriendo las hombreras y pieles.
   - **Rayo en Cadena (a 5 cargas):** Cada ataque básico conectado con `thunderfang_axe` dispara un arco eléctrico (`chain_lightning_arc`) que salta hasta a `2` enemigos cercanos (radio `4.5` bloques), infligiendo `4.0` de daño eléctrico.

#### Activa del Arma (Click Derecho): *Juicio del Relámpago*
- **Requisitos:** Set completo del Jarl equipado + `thunderfang_axe` en mano principal.
- **Cooldown:** `8s (160 ticks)` (configurable en YACL).
- **Ejecución:** El jugador da un salto corto hacia adelante/arriba (`vy = 0.38`) y azota el suelo con el hacha al aterrizar (o tras un breve retardo de impacto de `6 ticks`), liberando la entidad 3D `thunder_shockwave` (onda expansiva de runas doradas + esquirlas de piedra/bloque).
- **Efecto según cargas de *Sobrecarga Estática*:**
  - **Sin cargas (`0`):** La onda expansiva empuja y aplica **Lentitud I** (`1.5s` / `30 ticks`) a enemigos en un radio de `4` bloques (`4.0` daño base).
  - **Con cargas (`1` a `5`):** Consume todas las cargas (`N`). Por cada carga consumida, cae un rayo real del cielo sobre hasta `N` enemigos distintos en un radio de `6` bloques usando `LightningBolt` en modo **solo visual** (`setVisualOnly(true)` — **sin romper bloques, sin prender fuego ni transformar entidades**), aplicando `6.0` de daño eléctrico controlado, **Lentitud III** (`1.2s` / `24 ticks`) y el efecto personalizado **`Electrificado`** durante `4s (80 ticks)`.

#### Estado Personalizado (`ModEffects.ELECTRIFIED`) y Remate Berserker
- **`Electrificado` (`electrified`):** Efecto negativo de `4s` con partículas de chispa dorada/azul sobre el objetivo afectado.
- **Remate Berserker:** Al golpear con `thunderfang_axe` a un enemigo con `Electrificado` (llevando el set completo), infliges **`+30%` de daño extra** y recuperas **`1 corazón (2.0 HP)`** por golpe (*robo de vida estático*).

---

### 6.3 Estado del Jugador, Networking, VFX y HUD Adaptativo
- **Attachment (`StormJarlPlayerData` o extensión modular de `ElementalPlayerData`):** `overloadCharges`, `lastOverloadTick`, `lastHitChargeTick`, `counterWindowTicks`, `comboIndex`, `lastAttackTick`, `slamPendingTicks`.
- **Paquetes (`CustomPacketPayload`):**
  - `SyncStormStatePayload` (S2C): Sincroniza cargas de Sobrecarga (0–5), paso de combo (0–2), ventana de *Contraataque Trueno* y estado de *Juicio del Relámpago*.
  - `SpawnThunderVfxPayload` (S2C): Dispara `thunder_cleave_arc` (por golpe del combo), `thunder_shockwave` (al impactar el suelo) y `chain_lightning_arc` (entre objetivos a 5 cargas).
- **VFX 3D (`GeoEntity` / renderer dedicado):**
  - `thunder_cleave_arc`: Arcos de corte gruesos y dentados en dorado-ámbar con chispas azules, orientables según cada uno de los 3 pasos del combo *Berserker del Norte*.
  - `thunder_shockwave`: Anillo rúnico dorado emisivo que se expande a ras del suelo con interpolación `partialTick` y fade-out suave.
  - `chain_lightning_arc`: Arcos quebrados dorado-azules entre el objetivo principal y los 2 objetivos secundarios.
- **HUD (`ElementalHudOverlay` adaptativo):** Detecta qué set lleva equipado el jugador:
  - **Ronin:** 5 rombos cian/dorado + combo *Iaijutsu* + indicador *Battō*.
  - **Jarl:** 5 runas nórdicas ámbar/dorado (chispean al llegar a 5 cargas) + barra de combo *Berserker* + brillo de *Contraataque Trueno* + indicador de cooldown de *Juicio del Relámpago*.
- **Recetas de Supervivencia (1.21.4 `data/elemental_regalia/recipe/`):**
  - `storm_core`: 1 diamante, 4 lingotes de cobre, 2 pararrayos, 2 polvo de redstone.
  - `storm_jarl_helmet`: 3 lingotes de hierro, 2 lingotes de cobre, 1 `storm_core`.
  - `storm_jarl_chestplate`: 2 lana blanca/gris, 2 cuero, 3 hierro (o peto de diamante), 1 `storm_core`.
  - `storm_jarl_leggings`: 2 cadenas, 3 cuero, 2 hierro/diamante, 1 `storm_core`.
  - `storm_jarl_boots`: 2 lana blanca/gris, 2 hierro, 2 cuero, 1 `storm_core`.
  - `thunderfang_axe`: 3 diamantes, 2 palos/troncos de roble oscuro, 1 lingote de cobre, 1 `storm_core`.

---

## 7. Configuración de Antigravity (`.agents/`: Skills, Subagentes y Hooks)

### 7.1 Skills (`.agents/skills/`)
1. **`fabric-1214-conventions/SKILL.md`** — Reglas estrictas de Fabric 1.21.4 + Mojmaps (`items/*.json`, `EquipmentAsset`, `EntityRenderState`, `AttachmentType`, `CustomPacketPayload`, `recipe/`).
2. **`geckolib-blockbench-pipeline/SKILL.md`** — Pivotes `biped*`, flujo `.geo.json` / `.animation.json`, capas emisivas `_glowmask.png` con Python (`Pillow`).
3. **`combat-style-architect/SKILL.md`** — Guía para añadir nuevos sets elementales y estilos de combate (`ElementalSet` + `CombatStyle` + `AttackStep` + YACL).

### 7.2 Subagentes y Scripts de Validación
- Subagentes: `blockbench-artist.md`, `combat-engineer.md`, `qa-verifier.md`.
- Scripts: `check_1214_items.py`, `validate_geckolib_assets.py`, `preview_geo.py`, `generate_recipe_cards.py`.

---

## 8. Roadmap de Implementación por Hitos

### Fase 1 — Set 1: Ronin del Vendaval (`v1.0.0` — Completado)
- [x] **Hito 0:** Infraestructura de Antigravity (`.agents/`).
- [x] **Hito 1:** Esqueleto 1.21.4, dependencias, registros y `EquipmentAsset`.
- [x] **Hito 2:** Modelos 3D GeckoLib, texturas emisivas y animaciones del Ronin y *Susurro de Tifón*.
- [x] **Hito 3:** Motor *Iaijutsu*, ciclo *Nōtō/Battō*, pasiva, doble salto y *Tajo de Ciclón*.
- [x] **Hito 4:** VFX 3D (`wind_slash_arc`, `cyclone_vortex`), HUD, recetas 1.21.4 y release `v1.0.0`.

### Fase 2 — Set 2: Jarl de la Tormenta (`v1.1.0` — En curso)
- [ ] **Hito 5A — Esqueleto 1.21.4 del Set 2 (bajo consumo):** Registrar `ModEffects.ELECTRIFIED`, `EquipmentAsset` del Jarl, `StormJarlArmorItem`, `ThunderfangAxeItem`, `StormCoreItem`, pestaña creativa, traducciones (`es_es`/`en_us`), descriptores `assets/elemental_regalia/items/*.json`, íconos 16×16 y las 6 recetas en `data/elemental_regalia/recipe/`.
- [ ] **Hito 5B — Modelos 3D, Texturas Emisivas y Animaciones (`blockbench-artist`):** Modelar `thunderfang_axe.geo.json` (`26–30px` + `_glowmask.png`) y `storm_jarl_armor.geo.json` (yelmo Gjermundbu con cuernos rúnicos, manto de lobo en 3 huesos, faldón/tassets y botas) tomando como referencia `docs/references/storm_jarl/`.
- [ ] **Hito 6 — Combate *Berserker del Norte* y Pasiva *Furia del Valhalla* (`combat-engineer`):** Implementar `BerserkerCombatStyle` (postura a dos manos, *Contraataque Trueno* y combo de 3 pasos con *Barrido del Fiordo*, *Gancho de Colmillo* y *Hachazo del Jarl*), `StormJarlMechanics` (`+50%` knockback resistance, inmunidad/curación por rayo, cargas 0–5 por golpe dado/recibido, `+6%` daño/carga y Rayo en Cadena a 5 cargas).
- [ ] **Hito 7 — Activa *Juicio del Relámpago*, VFX 3D y HUD Nórdico (`qa-verifier`):** Implementar `LightningJudgementHandler` (salto + impacto + rayos `visualOnly` + estado `Electrificado` + remate con `+30%` daño y robo de vida), entidades VFX 3D (`thunder_cleave_arc`, `thunder_shockwave`, `chain_lightning_arc`), tema nórdico en `ElementalHudOverlay` y pruebas finales para `v1.1.0`.