# Nvidium dla Forge 1.19.2 (Embeddium)

Ta gałąź to port Nvidium z gałęzi `sodium_0.5` (Fabric, Minecraft 1.21, Sodium 0.5) na **Forge 1.19.2** jako dodatek do
**Embeddium 0.3.36+** z [Retried/embeddium](https://github.com/Retried/embeddium), z myślą o paczce Valhelsia 5.
Licencja bez zmian: LGPL-3.0, autor oryginału: Cortex (MCRcortex).

## Wymagania

- Karta NVIDIA GTX 16xx lub RTX (Turing i nowsze) z aktualnym sterownikiem: Nvidium sprawdza przy starcie rozszerzenia
  `GL_NV_mesh_shader`, `GL_NV_uniform_buffer_unified_memory`, `GL_NV_vertex_buffer_unified_memory`,
  `GL_NV_representative_fragment_test`, `GL_ARB_sparse_buffer` i `GL_NV_bindless_multi_draw_indirect`.
- Na innych kartach mod wyłącza się sam (w logu: „Not all requirements met, disabling nvidium”) i teren rysuje zwykły
  renderer Embeddium.
- Nie działa razem z paczkami shaderów (Oculus): wtedy też się wyłącza.

## Instalacja

1. Embeddium 0.3.36 lub nowszy z Retried/embeddium w folderze `mods`.
2. Jar Nvidium (`nvidium-0.3.1-forge.3+mc1.19.2.jar`) obok niego.
3. Ustawienia: zakładka „Nvidium” w ustawieniach wideo Embeddium (tylko na zgodnej karcie).

## Co się zmieniło względem wersji Fabric

| Zmiana | Powód |
|---|---|
| Build ForgeGradle, `mods.toml`, klasa `NvidiumForge`, konfiguracja w `config/nvidium-config.json` przez `FMLPaths` | Forge zamiast Fabric Loader. |
| Nazwy Minecrafta: oficjalne mapowania 1.19.2 zamiast Yarn 1.21 (`LevelRenderer.renderLevel`, `FogRenderer.setupFog`, `GameRenderer.getDepthFar`, `LightTexture.lightTexture` itd.) | Inna wersja gry i mapowania. Miejsca wstrzyknięć sprawdzone w bajtkodzie 1.19.2. |
| Usunięte asynchroniczne BFS Nvidium (`AsyncOcclusionTracker`, opcja „async bfs” i jej mixiny) | Embeddium 0.3.36 ma własną opcję „Async Occlusion Culling” (Wydajność), która działa też z Nvidium. |
| Strona opcji przez API Embeddium (`OptionGUIConstructionEvent`) zamiast mixinu do `SodiumOptionsGUI`; opcje mają własne identyfikatory | Embeddium ma własny ekran ustawień. |
| Opcje, które wymagały przeładowania shaderów, przeładowują teraz cały renderer (`REQUIRES_RENDERER_RELOAD`) | Bez mixinu dopisującego nową wartość do enuma `OptionFlag` Embeddium. |
| Typ wierzchołków Nvidium jest podmieniany w zmiennej lokalnej konstruktora `RenderSectionManager` | Embeddium używa tej zmiennej i dla budowania chunków, i dla własnego renderera. |
| Suwak „Max gpu memory” kończy się na pamięci VRAM wykrytej karty (np. 8192 MB na RTX 2070 Super) zamiast na stałych 32 GB | Limit większy niż pamięć karty nie ma sensu. Większa wartość z dawnego configu jest przycinana. |
| Sprawdzanie Iris zastąpione `ShaderModBridge` z Embeddium | Na Forge 1.19.2 nie ma Iris, jest Oculus. |

## Budowanie

```
# jar Embeddium z https://github.com/Retried/embeddium/releases do katalogu libs/: libs/embeddium-0.3.42+mc1.19.2.jar
./gradlew build
```

Wersję Embeddium ustawia `embeddium_version` w `gradle.properties`. Gotowy jar jest w `build/libs/`.

Wydania robi CI: gdy na `19.2/forge` trafi nowa `mod_version`, `auto-release.yml` buduje jar i tworzy tag
`<wersja>-mc1.19.2` oraz GitHub Release. Wersja Embeddium z `embeddium_version` musi mieć wydanie w Retried/embeddium.

---

# Nvidium

[![Modrinth](https://img.shields.io/modrinth/dt/nvidium?logo=modrinth)](https://modrinth.com/mod/nvidium)

Nvidium is an alternate rendering backing for sodium, it uses cutting edge nvidia features to render huge amounts of
terrain geometry at very playable framerates.

### Requires sodium and an nvidia gtx 1600 series or newer to run (turing+ architecture)