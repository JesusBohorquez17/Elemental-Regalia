# Changelog — Elemental Regalia

Todos los cambios relevantes de **Elemental Regalia** (Fabric 1.21.4) se documentan en este archivo.

## [1.1.0] — 2026-12-26

### Añadido
- **Set 2 — Jarl de la Tormenta (Trueno / Vikingo):**
  - Armadura 3D GeckoLib (`storm_jarl_helmet`, `storm_jarl_chestplate`, `storm_jarl_leggings`, `storm_jarl_boots`), material de forja (`storm_core`) y Gran Hacha 3D (`thunderfang_axe`, *Colmillo de Trueno*) con texturas emisivas `_glowmask.png`.
  - Estilo de combate *Berserker del Norte* (combo de 3 golpes: *Barrido del Fiordo*, *Gancho de Colmillo*, *Hachazo del Jarl*) y *Contraataque Trueno* (`+25%` daño y empuje extra tras recibir daño cuerpo a cuerpo).
  - Pasiva de set completo *Furia del Valhalla*: *Constitución del Norte* (`50%` resistencia total al empuje e inmunidad/curación por rayos), *Sobrecarga Estática* (`0–5` cargas, `+6%` daño por carga) y *Rayo en Cadena* a 5 cargas.
  - Habilidad activa *Juicio del Relámpago* (Click Derecho): salto e impacto con onda de choque 3D (`thunder_shockwave`), rayos en zigzag (`chain_lightning_arc`), estado `Electrificado` (`elemental_regalia:electrified`) y *Remate Berserker* (`+30%` daño y robo de vida).
- **Set 3 — Montaraz de la Brasa (Fuego / Arquero Rastreador):**
  - Armadura 3D GeckoLib (`ember_ranger_helmet`, `ember_ranger_chestplate`, `ember_ranger_leggings`, `ember_ranger_boots`), material de forja (`ember_core`) y Arco Recurvo 3D (`ember_recurve_bow`, *Arco Recurvo Colmillo de Ascua*) con grietas volcánicas y cuerda emisiva.
  - Combate ágil unificado en Click Izquierdo: *Ráfaga de Caza* (combo de 5 disparos rápidos sin pérdida de velocidad ni consumo de flechas) y *Flechas de Rastreo Térmico* (mantener `1.5s` para disparar 1 flecha principal + 3 flechas guiadas).
  - Pasiva de set completo *Instinto de Brasa*: inmunidad a fuego propio/ambiental, `+15%` velocidad de movimiento al disparar/cargar, *Sentido de Rastreador* (`Glowing` 4s) y *Puntas Encendidas* (6s tras el 5º disparo con `+2.0` daño de fuego, `20%` penetración de armadura y mini explosión de brasa).
  - Habilidad activa *Marca de Presa* (Click Derecho): salto evasivo seguro hacia atrás + flecha de señalización que marca enemigos en `8.0` bloques (`elemental_regalia:prey_mark`), detonaciones de fuego en área (`3.0` bloques, ICD `0.8s`) y propagación automática de la marca al morir el objetivo.
- **HUD Adaptativo por Set (`RoninHudOverlay`):**
  - Cambia automáticamente entre los temas visuales del *Ronin del Vendaval* (cian/dorado), *Jarl de la Tormenta* (acero forjado/dorado eléctrico) y *Montaraz de la Brasa* (musgo oscuro/bronce/naranja brasa).
- **Advancements 1.21.4 y Documentación:**
  - Árbol completo de advancements en `data/elemental_regalia/advancement/` (`root`, `wind_ronin_set`, `storm_jarl_set`, `ember_ranger_set`) con traducciones en inglés (`en_us`) y español (`es_es`).
  - Generador de tarjetas visuales de recetas (`scripts/generate_recipe_cards.py`) con las 18 recetas en `docs/recipes/` y opciones YACL completas para los 3 sets.

## [1.0.0] — Lanzamiento Inicial

### Añadido
- **Set 1 — Ronin del Vendaval (Viento / Samurái):**
  - Armadura 3D GeckoLib (`wind_ronin_*`) con funda dinámica (`katana_saya`), `gale_core` y katana 3D `typhoon_whisper` (*Susurro de Tifón*).
  - Estilo *Iaijutsu / Battōjutsu* (combo de 4 cortes + ciclo automático *Nōtō / Battō*), pasiva *Flujo del Vendaval* (Cargas de Ráfaga, doble salto aéreo, *Ukenagashi*, *Paso Ligero*), *Ejecución Aérea* y activa *Tajo de Ciclón* con vórtice 3D (`cyclone_vortex`).
  - Integración con YetAnotherConfigLib (YACL) y Mod Menu.
