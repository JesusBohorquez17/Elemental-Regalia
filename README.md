# Elemental Regalia `v1.1.0`

**Elemental Regalia** es un mod RPG de equipamiento elemental y estilos de combate para **Minecraft 1.21.4 (Fabric, Java 21)**. Cada set combina una armadura 3D temática (GeckoLib) con su arma insignia y un estilo de combate propio: equipar las **4 piezas de armadura junto con su arma correspondiente** desbloquea la sinergia completa del set (pasivas, recursos elementales y habilidad activa).

---

## Requisitos e Instalación

### Dependencias obligatorias
- **Minecraft:** `1.21.4`
- **Java:** `21` o superior
- **Fabric Loader:** `>= 0.16.10`
- **Fabric API:** `0.119.2+1.21.4` (o compatible con 1.21.4)
- **GeckoLib:** `4.8.5` (`>= 4.8.0`)
- **YetAnotherConfigLib (YACL):** `3.6.6+1.21.4-fabric` (`>= 3.6.0`)

### Opcional recomendado
- **Mod Menu** (`13.0.3` o compatible) para acceder a la pantalla de configuración de YACL dentro del juego.

### Pasos de instalación
1. Instala **Fabric Loader** para **Minecraft 1.21.4** usando **Java 21**.
2. Descarga **Fabric API**, **GeckoLib 4.8.5** y **YetAnotherConfigLib (YACL)** para Fabric 1.21.4.
3. Descarga `elemental_regalia-1.1.0.jar` desde la sección de [Releases](../../releases).
4. Coloca todos los `.jar` en la carpeta `mods/` de tu instancia e inicia el juego.

---

## Controles Unificados

Todos los sets comparten un esquema de control directo y consistente:

| Control | Acción | Requisitos |
| :--- | :--- | :--- |
| **Click Izquierdo** | Combate principal: encadena los pasos del combo del arma (*Iaijutsu*, *Berserker* o *Ráfaga de Caza*). En el arco *Colmillo de Ascua*, mantener **1.5s** (`30 ticks`) y soltar ejecuta el disparo cargado (*Flechas de Rastreo Térmico*). | Arma del set en mano principal |
| **Click Derecho** | Ejecuta la **Habilidad Activa** del set (*Tajo de Ciclón*, *Juicio del Relámpago* o *Marca de Presa*). | **Set completo (4/4 piezas)** + arma del set en mano principal |
| **Espacio en el aire** | **Doble Salto Aéreo** (solo *Ronin del Vendaval*, consume 1 Carga de Ráfaga). | Set completo *Ronin del Vendaval* + `>= 1` Carga de Ráfaga |

---

## Set 1 — Ronin del Vendaval (Viento / Samurái)

Perfil ágil de alta movilidad y daño explosivo centrado en el desenvaine (*Battōjutsu*), combos rápidos y control aéreo.

### Especificaciones de ítems

| Ítem | ID | Tipo / Slot | Defensa | Dureza | Durabilidad | Propiedades principales |
| :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| **Núcleo de Vendaval** | `gale_core` | Material | — | — | — | Rareza Rara; núcleo elemental para forjar el set |
| **Sombrero Kasa del Vendaval** | `wind_ronin_helmet` | Cabeza | `3` | `1.0` | `363` | Encantabilidad `15` |
| **Kimono de Combate** | `wind_ronin_chestplate` | Pecho | `7` | `1.0` | `528` | Funda 3D dinámica (`katana_saya`) sincronizada con *Nōtō / Battō* |
| **Hakama del Céfiro** | `wind_ronin_leggings` | Piernas | `5` | `1.0` | `495` | `+5%` velocidad de movimiento |
| **Sandalias Tabi del Vendaval** | `wind_ronin_boots` | Pies | `2` | `1.0` | `429` | `+5%` velocidad de movimiento |
| **Susurro de Tifón** | `typhoon_whisper` | Katana (Espada) | — | — | `1650` | Daño `7.5` · Vel. ataque `1.9` · Alcance `+0.5` · *Ejecución Aérea* (`+35%` daño contra enemigos en el aire) |

> **Totales de armadura:** Defensa `17` · Dureza `4.0` · Resistencia al empuje `0.0` · Bonificación base de velocidad `+10%` (`+5%` piernas y pies).

### Especificaciones de habilidades

- **Combo *Iaijutsu / Battōjutsu* (Click Izquierdo, ventana `24 ticks / 1.2s`):**
  1. **Nukitsuke:** Barrido horizontal `135°` · `1.00x` daño (`1.20x` desde envainado).
  2. **Kesagiri:** Corte diagonal descendente `120°` · `1.05x` daño.
  3. **Gyaku-Kesagiri:** Corte diagonal ascendente `120°` · `1.10x` daño (`1.05x` empuje).
  4. **Kirioroshi:** Corte vertical `60°` · `+0.5` alcance · `1.35x` daño · elevación `vy = 0.35` (prepara *Ejecución Aérea*).
- **Ciclo *Nōtō / Battō*:** La katana se envaina automáticamente tras `60 ticks (3.0s)` sin atacar. El primer golpe desde envainado activa **Desenvaine Relámpago (*Battō*)**: `+20%` daño, `+0.5` alcance extra y `+2` Cargas de Ráfaga al impactar (en vez de `+1`).
- **Pasiva de Set Completo (4/4) — *Flujo del Vendaval*:**
  - **Paso Ligero:** `+15%` velocidad de movimiento e inmunidad total al daño por caída.
  - **Cargas de Ráfaga (`0–5`):** Se gana `+1` carga por golpe cargado (`>= 75%`, o `+2` con *Battō*). Cada carga otorga `+8%` velocidad de ataque (máx. `+40%`). Decae `1` carga cada `40 ticks (2.0s)` tras `160 ticks (8.0s)` fuera de combate.
  - **Doble Salto Aéreo:** Consume `1` carga en el aire para saltar (`vy = 0.62`, impulso horizontal `+0.25`).
  - **Ukenagashi:** `5%` de probabilidad por carga (máx. `25%`) de desviar ataques físicos y proyectiles sin recibir daño.
- **Habilidad Activa (Click Derecho) — *Tajo de Ciclón*:**
  - **Cooldown:** `120 ticks (6.0s)` (configurable).
  - **Ejecución:** Preparación *Iai* (`4 ticks`, o `2 ticks` si ya está envainada) seguida de un dash recto seguro de `7.0` bloques en `3 ticks` con invulnerabilidad durante el dash + `5 ticks` adicionales. Golpea a enemigos en un radio de `1.8` bloques por `4.0` daño físico y elevación `vy = 0.35`.
  - **Estallido Retardado (`+10 ticks`):** Si tenías `N >= 1` Cargas de Ráfaga, consume todas y detona un vórtice 3D (`cyclone_vortex`) sobre los objetivos marcados infligiendo `2.5 × N` daño elemental (`50%` físico + `50%` perforante de armadura) y `Levitación III` durante `16 ticks (0.8s)`.

<details>
<summary>Ver recetas de elaboración</summary>

<table>
  <tr>
    <td><img src="docs/recipes/gale_core.png" width="380" alt="Núcleo de Vendaval" /></td>
    <td><img src="docs/recipes/typhoon_whisper.png" width="380" alt="Susurro de Tifón" /></td>
  </tr>
  <tr>
    <td><img src="docs/recipes/wind_ronin_helmet.png" width="380" alt="Sombrero Kasa del Vendaval" /></td>
    <td><img src="docs/recipes/wind_ronin_chestplate.png" width="380" alt="Kimono de Combate" /></td>
  </tr>
  <tr>
    <td><img src="docs/recipes/wind_ronin_leggings.png" width="380" alt="Hakama del Céfiro" /></td>
    <td><img src="docs/recipes/wind_ronin_boots.png" width="380" alt="Sandalias Tabi del Vendaval" /></td>
  </tr>
</table>

</details>

---

## Set 2 — Jarl de la Tormenta (Trueno / Vikingo)

Perfil tanque/berserker de alto impacto cuerpo a cuerpo, resistencia al empuje, contraataques y descargas eléctricas en área.

### Especificaciones de ítems

| Ítem | ID | Tipo / Slot | Defensa | Dureza | Durabilidad | Propiedades principales |
| :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| **Núcleo de Tormenta** | `storm_core` | Material | — | — | — | Rareza Rara; núcleo elemental para forjar el set |
| **Yelmo del Jarl de la Tormenta** | `storm_jarl_helmet` | Cabeza | `3` | `2.0` | `407` | Resistencia al empuje `0.1` · Encantabilidad `15` |
| **Cota de Hierro y Manto de Lobo** | `storm_jarl_chestplate` | Pecho | `8` | `2.0` | `592` | Resistencia al empuje `0.1` · Capa de piel de lobo animada |
| **Faldón de Batalla y Cota de Malla** | `storm_jarl_leggings` | Piernas | `6` | `2.0` | `555` | Resistencia al empuje `0.1` |
| **Botas Pesadas de Piel y Acero** | `storm_jarl_boots` | Pies | `3` | `2.0` | `481` | Resistencia al empuje `0.1` |
| **Colmillo de Trueno** | `thunderfang_axe` | Gran Hacha | — | — | `1850` | Daño `10.0` · Vel. ataque `1.0` · Alcance `+0.25` · *Remate Berserker* (`+30%` daño contra *Electrificados* + cura `2.0 HP`) |

> **Totales de armadura:** Defensa `20` · Dureza `8.0` · Resistencia al empuje `0.4` base (`0.5` / `50%` total con la pasiva de set).

### Especificaciones de habilidades

- **Combo *Berserker del Norte* (Click Izquierdo, ventana `30 ticks / 1.5s`):**
  1. **Barrido del Fiordo:** Barrido horizontal `100°` · `1.00x` daño · empuje `1.20x` + empuje lateral `0.42`.
  2. **Gancho de Colmillo:** Corte diagonal `90°` · `1.12x` daño · deshabilita escudos.
  3. **Hachazo del Jarl:** Golpe vertical `55°` · `1.40x` daño · impacto eléctrico frontal en radio `1.6` bloques (a `2.0` bloques al frente), aplica `Lentitud II` por `12 ticks (0.6s)` y genera `+2` cargas.
- **Contraataque Trueno:** Al recibir daño cuerpo a cuerpo con el set completo, abre una ventana de `40 ticks (2.0s)` que potencia el siguiente golpe de *Colmillo de Trueno* con `+25%` daño y `+0.55` empuje extra.
- **Pasiva de Set Completo (4/4) — *Furia del Valhalla*:**
  - **Constitución del Norte:** `+10%` resistencia adicional al empuje (`50%` total) e inmunidad total al daño por rayos, curando `4.0 HP` y otorgando `Fuerza I` durante `160 ticks (8.0s)` al recibir un rayo.
  - **Sobrecarga Estática (`0–5`):** Gana `+1` carga por golpe cargado (`>= 75%`, `+2` en *Hachazo del Jarl*) y `+1` al recibir daño cuerpo a cuerpo (ICD `10 ticks / 0.5s`). Otorga `+6%` daño físico por carga (máx. `+30%`, desactivado si llevas escudo en la mano secundaria). Decae `1` carga cada `50 ticks (2.5s)` tras `200 ticks (10.0s)` fuera de combate.
  - **Rayo en Cadena (5 cargas):** Al golpear con 5 cargas acumuladas, dispara un rayo 3D (`chain_lightning_arc`) hasta a `2` enemigos hostiles en un radio de `4.5` bloques infligiendo `4.0` daño eléctrico.
- **Habilidad Activa (Click Derecho) — *Juicio del Relámpago*:**
  - **Cooldown:** `160 ticks (8.0s)` (configurable).
  - **Ejecución:** Salto frontal (`vy = 0.38`, avance `0.44`) seguido de un impacto al aterrizar (o tras `6 ticks`).
  - **Sin cargas (`0`):** Onda expansiva en radio `4.0` bloques (`4.0` daño físico, empuje radial y `Lentitud I` durante `30 ticks / 1.5s`).
  - **Con cargas (`1–5`):** Consume todas (`N`) e invoca rayos sobre hasta `N` enemigos distintos en un radio de `6.0` bloques, infligiendo `6.0` daño eléctrico a cada uno, `Lentitud III` (`24 ticks / 1.2s`) y estado **`Electrificado`** durante `80 ticks (4.0s)` (además de la onda base de `4.0` bloques al resto de objetivos cercanos).

<details>
<summary>Ver recetas de elaboración</summary>

<table>
  <tr>
    <td><img src="docs/recipes/storm_core.png" width="380" alt="Núcleo de Tormenta" /></td>
    <td><img src="docs/recipes/thunderfang_axe.png" width="380" alt="Colmillo de Trueno" /></td>
  </tr>
  <tr>
    <td><img src="docs/recipes/storm_jarl_helmet.png" width="380" alt="Yelmo del Jarl de la Tormenta" /></td>
    <td><img src="docs/recipes/storm_jarl_chestplate.png" width="380" alt="Cota de Hierro y Manto de Lobo" /></td>
  </tr>
  <tr>
    <td><img src="docs/recipes/storm_jarl_leggings.png" width="380" alt="Faldón de Batalla y Cota de Malla" /></td>
    <td><img src="docs/recipes/storm_jarl_boots.png" width="380" alt="Botas Pesadas de Piel y Acero" /></td>
  </tr>
</table>

</details>

---

## Set 3 — Montaraz de la Brasa (Fuego / Arquero Rastreador)

Perfil de arquero hiper-móvil con disparos en ráfaga sin pérdida de velocidad, flechas guiadas térmicas y detonaciones en cadena por marcas.

### Especificaciones de ítems

| Ítem | ID | Tipo / Slot | Defensa | Dureza | Durabilidad | Propiedades principales |
| :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| **Núcleo de Brasa** | `ember_core` | Material | — | — | — | Rareza Rara; núcleo elemental para forjar el set |
| **Capucha de Montaraz de la Brasa** | `ember_ranger_helmet` | Cabeza | `3` | `1.0` | `363` | Encantabilidad `15` |
| **Abrigo de Cazador y Carcaj** | `ember_ranger_chestplate` | Pecho | `6` | `1.0` | `528` | Media capa animada y carcaj 3D con flechas emisivas |
| **Pantalones de Rastreador** | `ember_ranger_leggings` | Piernas | `5` | `1.0` | `495` | Cinturón con frasco de aceite incendiario emisivo |
| **Botas Altas de Explorador** | `ember_ranger_boots` | Pies | `2` | `1.0` | `429` | Encantabilidad `15` |
| **Arco Recurvo Colmillo de Ascua** | `ember_recurve_bow` | Arco Recurvo | — | — | `1650` | Munición de brasa propia (no consume flechas del inventario; `1` durabilidad/disparo) · Gravedad reducida (`0.02`) · Sin penalización de movimiento |

> **Totales de armadura:** Defensa `16` · Dureza `4.0` · Resistencia al empuje `0.0` · Encantabilidad `15`.

### Especificaciones de habilidades

- **Combo *Ráfaga de Caza* (Click Izquierdo rápido, cadencia mín. `6 ticks`, ventana `30 ticks / 1.5s`):**
  - **Pasos 1 y 4:** Dispara `2` flechas rápidas ligeramente juntas (`3.5` daño c/u).
  - **Pasos 2 y 3:** Dispara `1` flecha de precisión (`4.5` daño).
  - **Paso 5 (Remate incendiario):** Dispara `1` flecha explosiva (`6.5` daño, quemadura `3s`, chispas sin romper bloques) que activa **Puntas Encendidas** por `120 ticks (6.0s)` con el set completo.
- **Ataque Cargado — *Flechas de Rastreo Térmico* (mantener Click Izquierdo `30 ticks / 1.5s` y soltar, CD `20 ticks / 1.0s`):**
  - Dispara `1` flecha principal recta y veloz (`9.0` daño) + `3` flechas guiadas (`4.0` daño c/u) en abanico que se curvan en el aire buscando enemigos hostiles en un radio de `14.0` bloques y aplican quemadura (`4s`).
- **Pasiva de Set Completo (4/4) — *Instinto de Brasa*:**
  - **Resistencia y Movilidad:** Inmunidad total al daño por fuego propio/ambiental (`ON_FIRE`, `IN_FIRE`, `HOT_FLOOR`) y `+15%` velocidad de movimiento durante `15 ticks` tras disparar o mientras cargas el arco.
  - **Sentido de Rastreador:** El último enemigo dañado recibe efecto `Glowing` durante `80 ticks (4.0s)` junto con partículas de ceniza naranja.
  - **Puntas Encendidas (`120 ticks / 6.0s` tras el 5º disparo):** Todas tus flechas infligen `+2.0` daño extra de fuego, ignoran `20%` de la armadura del objetivo y provocan una mini explosión de brasa al impactar (radio `2.0` bloques, `2.5` daño de fuego, quemadura `2s`, sin destruir bloques).
- **Habilidad Activa (Click Derecho) — *Marca de Presa*:**
  - **Cooldown:** `200 ticks (10.0s)` (configurable).
  - **Ejecución:** Salto evasivo hacia atrás (impulso `0.85`, `vy = 0.42`, protegido contra daño por caída) disparando una flecha de señalización que estalla al impactar (o tras `12 ticks`), aplicando **`Marca de Presa`** durante `160 ticks (8.0s)` a enemigos hostiles en un radio de `8.0` bloques.
  - **Detonaciones:** Golpear con flechas a un enemigo marcado desata una explosión de fuego en área (radio `3.0` bloques, `4.5` daño de fuego, quemadura `2.5s`, sin romper bloques) con un ICD de `16 ticks (0.8s)` por objetivo.
  - **Propagación de Cacería:** Si un enemigo muere estando marcado, `Marca de Presa` salta automáticamente al enemigo hostil más cercano en un radio de `8.0` bloques con la duración restante (mínimo `80 ticks / 4.0s`).

<details>
<summary>Ver recetas de elaboración</summary>

<table>
  <tr>
    <td><img src="docs/recipes/ember_core.png" width="380" alt="Núcleo de Brasa" /></td>
    <td><img src="docs/recipes/ember_recurve_bow.png" width="380" alt="Arco Recurvo Colmillo de Ascua" /></td>
  </tr>
  <tr>
    <td><img src="docs/recipes/ember_ranger_helmet.png" width="380" alt="Capucha de Montaraz de la Brasa" /></td>
    <td><img src="docs/recipes/ember_ranger_chestplate.png" width="380" alt="Abrigo de Cazador y Carcaj" /></td>
  </tr>
  <tr>
    <td><img src="docs/recipes/ember_ranger_leggings.png" width="380" alt="Pantalones de Rastreador" /></td>
    <td><img src="docs/recipes/ember_ranger_boots.png" width="380" alt="Botas Altas de Explorador" /></td>
  </tr>
</table>

</details>

---

## Configuración (YACL) y HUD Adaptativo

El archivo de configuración se guarda en `config/elemental_regalia.json` y puede editarse en tiempo real desde **Mod Menu → Elemental Regalia**.

### HUD Adaptativo
El HUD (`RoninHudOverlay`) cambia automáticamente de tema y widgets según el set o arma equipada:
- **Ronin del Vendaval:** 5 diamantes cian/dorados de *Cargas de Ráfaga*, insignia *Battō* cuando la katana está envainada y 4 indicadores de combo *Iaijutsu*.
- **Jarl de la Tormenta:** 5 runas nórdicas de *Sobrecarga Estática* (acero forjado y dorado eléctrico), estado/enfriamiento de *Juicio del Relámpago*, temporizador breve de *Contraataque Trueno* y 3 indicadores de combo *Berserker*.
- **Montaraz de la Brasa:** 5 puntas de flecha de *Ráfaga de Caza* (musgo oscuro, bronce y naranja brasa), barra de duración de *Puntas Encendidas* (`6s`), arco de carga térmica (`0–1.5s`) e indicador/enfriamiento de *Marca de Presa*.

### Opciones de `ModConfig`

| Categoría / Grupo | Clave (`elemental_regalia.json`) | Valor por defecto | Rango YACL | Descripción |
| :--- | :--- | :---: | :---: | :--- |
| **Combate / Iaijutsu** | `comboWindowTicks` | `24` | `10 – 60` | Ventana en ticks para encadenar el siguiente golpe *Iaijutsu*. |
| **Combate / Iaijutsu** | `autoSheathDelayTicks` | `60` | `20 – 200` | Ticks fuera de combate antes del envainado automático (*Nōtō*). |
| **Combate / Iaijutsu** | `battoDamageBonus` | `0.20` | `0.00 – 1.00` | Bono multiplicativo de daño en el desenvaine *Battō* (`+20%`). |
| **Combate / Iaijutsu** | `battoBonusReach` *(JSON)* | `0.50` | — | Alcance extra en bloques en el primer golpe *Battō*. |
| **Combate / Ronin** | `cycloneSlashCooldownTicks` | `120` | `40 – 400` | Enfriamiento de *Tajo de Ciclón* en ticks (`6.0s`). |
| **Combate / Ronin** | `cycloneDashDistance` | `7.0` | `3.0 – 14.0` | Distancia máxima del dash en bloques. |
| **Combate / Ronin** | `cycloneDashDamage` | `4.0` | `1.0 – 15.0` | Daño físico a entidades atravesadas durante el dash. |
| **Combate / Ronin** | `cycloneBurstDamagePerCharge` | `2.5` | `0.5 – 10.0` | Daño elemental por carga consumida en el estallido retardado. |
| **Combate / Ronin** | `aerialExecutionBonus` | `0.35` | `0.00 – 1.00` | Bono de daño final contra objetivos en el aire (`+35%`). |
| **Combate / Ronin** | `ukenagashiChancePerCharge` | `0.05` | `0.00 – 0.15` | Probabilidad de desvío *Ukenagashi* por carga (`5%`, máx. `25%`). |
| **Combate / Jarl** | `lightningJudgementCooldownTicks` | `160` | `60 – 400` | Enfriamiento de *Juicio del Relámpago* en ticks (`8.0s`). |
| **Combate / Jarl** | `lightningJudgementBaseDamage` *(JSON)* | `4.0` | — | Daño físico base de la onda expansiva de `4.0` bloques. |
| **Combate / Jarl** | `lightningJudgementBoltDamage` | `6.0` | `2.0 – 16.0` | Daño eléctrico por rayo invocado al consumir cargas. |
| **Combate / Jarl** | `electrifiedExecuteBonus` | `0.30` | `0.00 – 1.00` | Bono de daño contra enemigos *Electrificados* (`+30%`). |
| **Combate / Montaraz** | `preyMarkCooldownTicks` | `200` | `60 – 400` | Enfriamiento de *Marca de Presa* en ticks (`10.0s`). |
| **Combate / Montaraz** | `preyMarkDurationTicks` | `160` | `80 – 320` | Duración del estado *Marca de Presa* en ticks (`8.0s`). |
| **Combate / Montaraz** | `preyMarkDetonationDamage` | `4.5` | `1.5 – 12.0` | Daño de fuego en área (`3.0` bloques) al detonar una marca. |
| **Efectos Visuales** | `showRoninHud` | `true` | `true / false` | Muestra u oculta el HUD elemental adaptativo en pantalla. |
| **Efectos Visuales** | `particleDensity` | `1.0` | `0.0 – 2.0` | Multiplicador de densidad de partículas VFX. |

---

## Licencia

Distribuido bajo licencia **MIT**.
