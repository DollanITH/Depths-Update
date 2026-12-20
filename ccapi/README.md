# **Caves & Cliffs API** Mod

A library mod that lets other mods control world height and shape world generation,
the way Minecraft 1.18 and later do it.

[![Available on CurseForge](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.3.1/assets/cozy/available/curseforge_vector.svg)](https://www.curseforge.com/minecraft/mc-mods/ccapi) [![Available on Modrinth](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.3.1/assets/cozy/available/modrinth_vector.svg)](https://modrinth.com/project/caves-cliffs-api)

> Not an official Minecraft product! Not approved by or associated with Mojang or Microsoft!

## Installation in Depths Update

This repository includes the CCAPI source module in the Depths Update JAR. Install `depthsupdate-1.12.2-1.0.0.jar` on both the client and the server. Outlands 0.13.2 or newer is required.

### Removing it

Back up the world first. Without Caves & Cliffs API, Minecraft 1.12.2 crashes as soon as it loads a chunk with blocks
below `y = 0` or above `y = 255`, so a world with an extended dimension needs the mod from then on. Remove it only from
worlds where no dimension was ever extended; there it leaves nothing behind but its files in `data/`, which the game
ignores.

Removing a mod that extended a dimension, such as
[Depths Update](https://github.com/sayys-ouro/Depths-Update), while keeping Caves & Cliffs API is safe for the height:
it is locked into the save and stays.

## Official addons/extensions

### [**CCAPI: Sulfur Chaosed** Mod](https://github.com/sayys-ouro/CCAPI-Sulfur-Chaosed)

W.I.P.

### [**CCAPI: Deep Freeze** Mod](https://github.com/sayys-ouro/CCAPI-Deep-Freeze)

W.I.P.

## Also check out my other mods

- [**Depths Update** Mod](https://github.com/sayys-ouro/Depths-Update)
- [**Explosive Enhancement 1.12.2** Mod](https://github.com/sayys-ouro/Explosive-Enhancement-1.12.2)
- [**OURO Tweaker** Mod](https://github.com/sayys-ouro/OURO-Tweaker)
