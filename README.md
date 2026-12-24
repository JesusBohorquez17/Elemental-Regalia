# Elemental Regalia `v1.0.0`

**Elemental Regalia** es un mod de equipamiento RPG elemental y estilos de combate para **Minecraft 1.21.4 (Fabric, Java 21)**. Esta primera versión (`v1.0.0 — El Ronin del Vendaval`) introduce el set completo **Atuendo del Ronin del Vendaval** junto con la katana 3D **Susurro de Tifón**, combinando animaciones GeckoLib, efectos visuales 3D dedicados y un sistema de combate *Iaijutsu* con sinergia estricta entre armadura y arma.

---

## Sinergia Obligatoria del Set

Para aprovechar al máximo el poder elemental del vendaval, el arma y las cuatro piezas de la armadura deben equiparse en conjunto:

| Equipamiento equipado | Combo *Iaijutsu* (4 pasos) | HUD elemental | Pasiva de velocidad | Cargas de Ráfaga (0–5) | Doble salto (validado por servidor) | *Tajo de Ciclón* |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Solo katana** (*Susurro de Tifón*) | ✅ Sí | ✅ Sí | ❌ No | ❌ No | ❌ No | ❌ No |
| **Solo armadura** (4 piezas del *Ronin del Vendaval*) | ❌ No | ✅ Sí | ✅ Sí | ❌ No *(otras armas no generan cargas)* | ❌ No *(requiere cargas)* | ❌ No |
| **Set completo** (4 piezas + *Susurro de Tifón*) | ✅ Sí | ✅ Sí | ✅ Sí | ✅ Sí | ✅ Sí | ✅ Sí |

---

## Mecánicas y VFX

- **Combo *Iaijutsu* de 4 pasos:** Encadena ataques consecutivos con *Susurro de Tifón* a través de cuatro cortes estilizados:
  1. **Nukitsuke** (desenvaine veloz)
  2. **Kesagiri** (corte diagonal descendente)
  3. **Gyaku-Kesagiri** (corte diagonal ascendente)
  4. **Kirioroshi** (remate vertical pesado)
  Cada tajo proyecta arcos cortantes 3D (`wind_slash_arc`) con iluminación emisiva.
- **Ciclo *Nōtō / Battō*:** Gestión dinámica del envaine y desenvaine de la katana, sincronizada con la funda (*saya*) integrada en el modelo 3D de la armadura.
- **Cargas de Ráfaga (0–5) y Doble Salto:** Con el set completo equipado, acertar golpes con *Susurro de Tifón* acumula Cargas de Ráfaga visualizadas mediante **partículas orbitales** alrededor del jugador y en el HUD. Estas cargas alimentan el **doble salto validado por servidor** y potencian la habilidad especial.
- **Dash *Tajo de Ciclón*:** Embiste a gran velocidad atravesando enemigos y desatando un **vórtice 3D retardado (`cyclone_vortex`)** que concentra la energía del vendaval en el punto de impacto.
- **HUD Configurable con YACL:** Personaliza la posición, visibilidad y comportamiento del HUD elemental desde la pantalla de configuración de YetAnotherConfigLib (accesible mediante Mod Menu).

---

## Recetas de Elaboración

Todas las recetas se elaboran en una **Mesa de Crafteo** estándar.

### 1. Núcleo de Vendaval (`elemental_regalia:gale_core`)

![Receta de Núcleo de Vendaval](docs/recipes/gale_core.png)

| Izquierda | Centro | Derecha |
| :---: | :---: | :---: |
| Carga de viento (`minecraft:wind_charge`) | Vara de Breeze (`minecraft:breeze_rod`) | Carga de viento (`minecraft:wind_charge`) |
| Vara de Breeze (`minecraft:breeze_rod`) | Diamante (`minecraft:diamond`) | Vara de Breeze (`minecraft:breeze_rod`) |
| Carga de viento (`minecraft:wind_charge`) | Vara de Breeze (`minecraft:breeze_rod`) | Carga de viento (`minecraft:wind_charge`) |

---

### 2. Susurro de Tifón (`elemental_regalia:typhoon_whisper`)

![Receta de Susurro de Tifón](docs/recipes/typhoon_whisper.png)

| Izquierda | Centro | Derecha |
| :---: | :---: | :---: |
| *(vacío)* | *(vacío)* | Diamante (`minecraft:diamond`) |
| *(vacío)* | Diamante (`minecraft:diamond`) | Núcleo de Vendaval (`elemental_regalia:gale_core`) |
| Vara de Breeze (`minecraft:breeze_rod`) | Lingote de oro (`minecraft:gold_ingot`) | *(vacío)* |

---

### 3. Kasa del Ronin del Vendaval (`elemental_regalia:wind_ronin_helmet`)

![Receta de Kasa del Ronin del Vendaval](docs/recipes/wind_ronin_helmet.png)

| Izquierda | Centro | Derecha |
| :---: | :---: | :---: |
| Bambú (`minecraft:bamboo`) | Bambú (`minecraft:bamboo`) | Bambú (`minecraft:bamboo`) |
| Bambú (`minecraft:bamboo`) | Núcleo de Vendaval (`elemental_regalia:gale_core`) | Bambú (`minecraft:bamboo`) |
| Lana cian (`minecraft:cyan_wool`) | Lingote de oro (`minecraft:gold_ingot`) | Lana cian (`minecraft:cyan_wool`) |

---

### 4. Haori del Ronin del Vendaval (`elemental_regalia:wind_ronin_chestplate`)

![Receta de Haori del Ronin del Vendaval](docs/recipes/wind_ronin_chestplate.png)

| Izquierda | Centro | Derecha |
| :---: | :---: | :---: |
| Membrana de fantasma (`minecraft:phantom_membrane`) | *(vacío)* | Membrana de fantasma (`minecraft:phantom_membrane`) |
| Lana azul (`minecraft:blue_wool`) | Núcleo de Vendaval (`elemental_regalia:gale_core`) | Lana azul (`minecraft:blue_wool`) |
| Lana azul (`minecraft:blue_wool`) | Diamante (`minecraft:diamond`) | Lana azul (`minecraft:blue_wool`) |

---

### 5. Hakama del Ronin del Vendaval (`elemental_regalia:wind_ronin_leggings`)

![Receta de Hakama del Ronin del Vendaval](docs/recipes/wind_ronin_leggings.png)

| Izquierda | Centro | Derecha |
| :---: | :---: | :---: |
| Diamante (`minecraft:diamond`) | Núcleo de Vendaval (`elemental_regalia:gale_core`) | Diamante (`minecraft:diamond`) |
| Lana gris (`minecraft:gray_wool`) | *(vacío)* | Lana gris (`minecraft:gray_wool`) |
| Membrana de fantasma (`minecraft:phantom_membrane`) | *(vacío)* | Membrana de fantasma (`minecraft:phantom_membrane`) |

---

### 6. Tabi del Ronin del Vendaval (`elemental_regalia:wind_ronin_boots`)

![Receta de Tabi del Ronin del Vendaval](docs/recipes/wind_ronin_boots.png)

| Izquierda | Centro | Derecha |
| :---: | :---: | :---: |
| Pluma (`minecraft:feather`) | *(vacío)* | Pluma (`minecraft:feather`) |
| Lana blanca (`minecraft:white_wool`) | *(vacío)* | Lana blanca (`minecraft:white_wool`) |
| Bambú (`minecraft:bamboo`) | Núcleo de Vendaval (`elemental_regalia:gale_core`) | Bambú (`minecraft:bamboo`) |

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
- **Mod Menu** (`13.0.3` o compatible) para abrir la pantalla de configuración de YACL dentro del juego.

### Pasos de instalación
1. Instala **Fabric Loader** para Minecraft **1.21.4** con **Java 21**.
2. Descarga **Fabric API**, **GeckoLib 4.8.5** y **YetAnotherConfigLib (YACL)** para Fabric 1.21.4.
3. Descarga el archivo `.jar` de **Elemental Regalia v1.0.0** desde la sección de [Releases](../../releases).
4. Coloca todos los `.jar` en la carpeta `mods/` de tu instancia de Minecraft e inicia el juego.

---

## Licencia

Distribuido bajo licencia **MIT**.
